/*
 * Copyright (C) 2026 FundamentalOS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.systemui.fundamental.widgets

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.RemoteException
import android.os.UserHandle
import android.util.Log
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.util.time.SystemClock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.fundamentalos.widget.IWidgetCallback
import org.fundamentalos.widget.IWidgetProvider
import org.fundamentalos.widget.WidgetContent
import org.fundamentalos.widget.WidgetContract
import org.fundamentalos.widget.WidgetLayout

/**
 * Talks to one app that supplies widgets. Only oneway methods of version 1 are called, so there is no need to ask for
 * the version, and an app that hangs cannot hold up anything here.
 */
class WidgetConnection
@Inject
constructor(
    @Application private val context: Context,
    @Background private val background: CoroutineContext,
    private val clock: SystemClock,
) {
    /**
     * Stays connected until the connection is lost, or until the app breaks the rules. Hands every answer for the
     * widgets in [ids], which are full ones, to [onContent] in the background, after checking it. [onAnswer] is called
     * at the first of them.
     */
    suspend fun connect(
        app: WidgetApp,
        user: UserHandle,
        ids: Flow<List<String>>,
        onAnswer: () -> Unit,
        onContent: (String, List<WidgetContent>) -> Unit,
    ) =
        withContext(background) {
            // Null: disconnected. It is not worth waiting for the system to start the app again: an update takes the
            // binding away for good, and trying again looks the same in all cases.
            val states = Channel<IWidgetProvider?>(Channel.CONFLATED)
            val connection =
                object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName, service: IBinder) {
                        states.trySend(IWidgetProvider.Stub.asInterface(service))
                    }

                    override fun onServiceDisconnected(name: ComponentName) {
                        states.trySend(null)
                    }

                    override fun onBindingDied(name: ComponentName) {
                        states.trySend(null)
                    }

                    override fun onNullBinding(name: ComponentName) {
                        states.trySend(null)
                    }
                }
            val inbox = Inbox(app) { states.trySend(null) }
            var provider: IWidgetProvider? = null
            try {
                val intent = Intent(WidgetContract.ACTION_PROVIDE).setComponent(app.component)
                if (context.bindServiceAsUser(intent, connection, FLAGS, user)) {
                    provider = withTimeoutOrNull(PATIENCE) { states.receive() }
                    provider?.let { p ->
                        coroutineScope {
                            val work = launch {
                                launch {
                                    ids.collect { all ->
                                        inbox.wanted = all.toSet()
                                        p.setObserved(inbox, all.map { it.substringAfter('/') }.toTypedArray())
                                    }
                                }
                                launch { inbox.deliver(onContent) }
                                launch {
                                    // Our own may have to wait until the phone has been unlocked for the first time.
                                    if (app.isTrusted) inbox.answered.await()
                                    else if (withTimeoutOrNull(PATIENCE) { inbox.answered.await() } == null) {
                                        Log.w(TAG, "${app.packageName} does not answer")
                                        states.trySend(null)
                                        return@launch
                                    }
                                    onAnswer()
                                }
                            }
                            while (states.receive() != null) {}
                            work.cancel()
                        }
                    }
                }
            } catch (e: RemoteException) {
                Log.w(TAG, "lost ${app.packageName}", e)
            } catch (e: SecurityException) {
                Log.w(TAG, "may not bind to ${app.packageName}", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: RuntimeException) {
                // Whatever it was, it must not take SystemUI with it.
                Log.e(TAG, "trouble with ${app.packageName}", e)
            } finally {
                inbox.wanted = emptySet()
                try {
                    provider?.setObserved(inbox, emptyArray())
                } catch (_: RemoteException) {
                    // Gone, and what it knew about us as well.
                }
                try {
                    // Also needed if binding has failed.
                    context.unbindService(connection)
                } catch (_: IllegalArgumentException) {
                    // It was never registered.
                }
            }
        }

    /** Takes what the app sends. That is only kept here at first, so sending a lot does not cost us much. */
    private inner class Inbox(private val app: WidgetApp, private val onFlood: () -> Unit) : IWidgetCallback.Stub() {
        @Volatile var wanted: Set<String> = emptySet()
        val answered = CompletableDeferred<Unit>()

        private val waiting = ConcurrentHashMap<String, List<WidgetContent>>()
        private val signal = Channel<Unit>(Channel.CONFLATED)
        private val calls = AtomicInteger()

        override fun onContent(id: String?, timeline: Array<WidgetContent?>?) {
            if (!app.isTrusted && calls.incrementAndGet() > MAX_CALLS) return onFlood()
            val full = "${app.packageName}/$id"
            if (full !in wanted) return
            waiting[full] = timeline.orEmpty().filterNotNull()
            signal.trySend(Unit)
        }

        /** The latest of each widget, but not more often than [INTERVAL]. */
        suspend fun deliver(onContent: (String, List<WidgetContent>) -> Unit): Unit = coroutineScope {
            launch {
                while (true) {
                    delay(MAX_CALLS_TIME)
                    calls.set(0)
                }
            }
            val last = HashMap<String, Long>()
            for (unused in signal) {
                val now = clock.elapsedRealtime()
                var next = Long.MAX_VALUE
                for (id in waiting.keys.toList()) {
                    val due = if (app.isTrusted) now else (last[id] ?: -INTERVAL) + INTERVAL
                    if (due > now) {
                        next = minOf(next, due)
                        continue
                    }
                    val timeline = waiting.remove(id) ?: continue
                    last[id] = now
                    onContent(id, check(app, id, timeline))
                    answered.complete(Unit)
                }
                if (next != Long.MAX_VALUE) {
                    delay(next - now)
                    signal.trySend(Unit)
                }
            }
        }
    }

    /** Leaves out what an app may not do. Whether the layout can be drawn is seen when it is. */
    private fun check(app: WidgetApp, id: String, timeline: List<WidgetContent>): List<WidgetContent> {
        if (timeline.size > WidgetContract.MAX_TIMELINE) Log.w(TAG, "$id: too many contents")
        return timeline
            .take(WidgetContract.MAX_TIMELINE)
            .filter { content ->
                (content.layout.orEmpty().length <= WidgetLayout.MAX_LENGTH).also {
                    if (!it) Log.w(TAG, "$id: too large a layout")
                }
            }
            .sortedBy { it.validFrom }
            .onEach { content ->
                content.layout = content.layout.orEmpty()
                content.description = content.description.orEmpty().take(MAX_DESCRIPTION)
                content.isPublic = content.isPublic && id in app.public
                // It is started with the rights of the one who created it, so it must not be somebody else's.
                val open = content.open
                if (open != null && !(open.creatorUid == app.uid && open.isImmutable && open.isActivity)) {
                    Log.w(TAG, "$id: only an immutable PendingIntent for an activity of its own can be opened")
                    content.open = null
                }
            }
    }

    private companion object {
        const val TAG = "FundamentalWidgets"
        /** What it sends is on the display, but it need not run like the foreground app while the phone dozes. */
        const val FLAGS = Context.BIND_AUTO_CREATE or Context.BIND_FOREGROUND_SERVICE_WHILE_AWAKE
        /** In milliseconds: how long an app may take to start, and then to answer. */
        const val PATIENCE = 10_000L
        /** At most one update of a widget in this time, in milliseconds. */
        const val INTERVAL = 1_000L
        /** An app that calls more often than this within [MAX_CALLS_TIME] is disconnected. */
        const val MAX_CALLS = 200
        const val MAX_CALLS_TIME = 10_000L
        const val MAX_DESCRIPTION = 300
    }
}
