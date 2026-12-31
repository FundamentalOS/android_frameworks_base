/*
 * Copyright (C) 2026-2027 FundamentalOS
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

import android.os.UserHandle
import com.android.systemui.common.domain.interactor.PackageChangeInteractor
import com.android.systemui.common.shared.model.PackageChangeModel
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.user.domain.interactor.UserLockedInteractor
import com.android.systemui.util.time.SystemClock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch
import org.fundamentalos.widget.WidgetContent

/** Keeps the connections to all the apps whose widgets are on display. */
@SysUISingleton
class WidgetFeed
@Inject
constructor(
    @Background private val background: CoroutineContext,
    private val directory: WidgetDirectory,
    private val connection: WidgetConnection,
    private val packages: PackageChangeInteractor,
    private val userLocked: UserLockedInteractor,
    private val clock: SystemClock,
) {
    /** On any thread. */
    interface Listener {
        fun onContent(app: WidgetApp, id: String, timeline: List<WidgetContent>)

        /** It has been uninstalled or disabled, or supplies no widgets any more. */
        fun onGone(packageName: String)
    }

    private data class Found(val app: WidgetApp?, val isUnlocked: Boolean, val installs: Int) {
        fun isSameAs(other: Found) =
            isUnlocked == other.isUnlocked && installs == other.installs &&
                app?.component == other.app?.component && app?.uid == other.app?.uid &&
                app?.widgets?.map { it.id to it.asksPublic } == other.app?.widgets?.map { it.id to it.asksPublic }
    }

    private class Retry(val wait: Long, val notBefore: Long)

    /** Kept while the display is off, or else an app that hangs would be started at every wake. */
    private val retries = ConcurrentHashMap<Pair<Int, String>, Retry>()

    /**
     * Asks for the widgets with these [ids] until it is cancelled. Apps of the system are connected while the display
     * [isOn], also as an always-on display; the others only while it [isLit].
     */
    suspend fun observe(
        user: Int,
        ids: Flow<List<String>>,
        isLit: Flow<Boolean>,
        isOn: Flow<Boolean>,
        listener: Listener,
    ): Unit =
        coroutineScope {
            val apps = HashMap<String, Job>()
            ids.map { all -> all.map(::packageOf).toSet() }
                .distinctUntilChanged()
                .collect { wanted ->
                    (apps.keys - wanted).forEach { apps.remove(it)?.cancel() }
                    for (name in wanted - apps.keys) {
                        val own = ids.map { all -> all.filter { packageOf(it) == name } }.distinctUntilChanged()
                        apps[name] = launch { stayConnected(user, name, own, isLit, isOn, listener) }
                    }
                }
        }

    private suspend fun stayConnected(
        user: Int,
        name: String,
        ids: Flow<List<String>>,
        isLit: Flow<Boolean>,
        isOn: Flow<Boolean>,
        listener: Listener,
    ) {
        val handle = UserHandle.of(user)
        // Counts what may have ended the reason for waiting. Other changes are frequent: apps turn parts of themselves
        // on and off, and that must neither break the connection nor let one that fails try again at once.
        var installs = 0
        val changes =
            packages
                .packageChanged(handle, name)
                .filter { it !is PackageChangeModel.UpdateStarted }
                .onEach {
                    if (it is PackageChangeModel.Installed || it is PackageChangeModel.UpdateFinished) {
                        installs++
                        retries.remove(user to name)
                    }
                }
                .map {}
                .onStart { emit(Unit) }
        // Before that most apps cannot be found.
        val unlocked = userLocked.isUserUnlocked(handle).distinctUntilChanged()
        combine(changes, unlocked) { _, isUnlocked -> isUnlocked }
            .conflate()
            .transform { isUnlocked ->
                emit(Found(directory.app(handle, name), isUnlocked, installs))
                delay(SETTLE)
            }
            .flowOn(background)
            .distinctUntilChanged { old, new -> old.isSameAs(new) }
            .collectLatest { (app, isUnlocked) ->
                if (app == null) {
                    // In the middle of an update it is missing, too. When it is there again, this starts anew.
                    delay(GONE)
                    if (isUnlocked) listener.onGone(name)
                    awaitCancellation()
                }
                (if (app.isTrusted) isOn else isLit).distinctUntilChanged().collectLatest { mayConnect ->
                    if (mayConnect) keepTrying(user, app, ids, listener)
                }
            }
    }

    private suspend fun keepTrying(user: Int, app: WidgetApp, ids: Flow<List<String>>, listener: Listener): Nothing {
        val key = user to app.packageName
        while (true) {
            retries[key]?.let { delay(it.notBefore - clock.elapsedRealtime()) }
            val start = clock.elapsedRealtime()
            var hasAnswered = false
            try {
                connection.connect(app, UserHandle.of(user), ids, { hasAnswered = true }) { id, timeline ->
                    listener.onContent(app, id, timeline)
                }
            } catch (e: CancellationException) {
                // It was us who ended it.
                if (hasAnswered) retries.remove(key)
                throw e
            }
            val now = clock.elapsedRealtime()
            val wait =
                if (hasAnswered && now - start > STABLE) FIRST_RETRY
                else retries[key]?.let { (it.wait * 2).coerceAtMost(LAST_RETRY) } ?: FIRST_RETRY
            retries[key] = Retry(wait, now + wait)
        }
    }

    private fun packageOf(id: String) = id.substringBefore('/')

    /** In milliseconds. */
    private companion object {
        /** How long an app may be missing before what it has sent goes, too. */
        const val GONE = 30_000L
        /** At most one look at the app in this time. */
        const val SETTLE = 1_000L
        const val FIRST_RETRY = 1_000L
        const val LAST_RETRY = 5 * 60_000L
        /** A connection that has lasted this long starts over with the short wait. */
        const val STABLE = 60_000L
    }
}
