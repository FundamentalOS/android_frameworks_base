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

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.fundamentalos.lockscreen.widget.IWidgetHost
import org.fundamentalos.lockscreen.widget.WidgetInfo
import org.fundamentalos.widget.IWidgetCallback
import org.fundamentalos.widget.WidgetContent

/** Lets the lock screen editor show the widgets, for the user it runs as. The manifest says who may bind to it. */
class WidgetHostService
@Inject
constructor(
    @Application private val scope: CoroutineScope,
    @Background private val background: CoroutineContext,
    private val directory: WidgetDirectory,
    private val feed: WidgetFeed,
) : Service() {
    private class Session(val ids: MutableStateFlow<List<String>>, val job: Job, val death: IBinder.DeathRecipient)

    private val sessions = HashMap<IBinder, Session>()

    override fun onBind(intent: Intent): IBinder = host

    override fun onDestroy() {
        synchronized(sessions) { sessions.keys.toList().forEach(::end) }
        super.onDestroy()
    }

    private val host =
        object : IWidgetHost.Stub() {
            override fun getWidgets(): List<WidgetInfo> {
                val user = Binder.getCallingUserHandle()
                val token = Binder.clearCallingIdentity()
                try {
                    // One answer may not be larger than a binder transaction.
                    var room = MAX_PREVIEWS
                    return directory.apps(user).flatMap { it.widgets }.onEach {
                        val length = it.preview?.length ?: 0
                        if (length > room) it.preview = null else room -= length
                    }
                } finally {
                    Binder.restoreCallingIdentity(token)
                }
            }

            override fun setObserved(callback: IWidgetCallback?, ids: Array<String>?) {
                if (callback == null) return
                observe(Binder.getCallingUserHandle().identifier, callback, ids.orEmpty().toList())
            }
        }

    private fun observe(user: Int, callback: IWidgetCallback, wanted: List<String>) {
        val key = callback.asBinder()
        synchronized(sessions) {
            if (wanted.isEmpty()) return end(key)
            sessions[key]?.let {
                it.ids.value = wanted
                return
            }
            val death = IBinder.DeathRecipient { synchronized(sessions) { end(key) } }
            try {
                key.linkToDeath(death, 0)
            } catch (_: RemoteException) {
                return // gone already
            }
            val ids = MutableStateFlow(wanted)
            val job = scope.launch(background) {
                feed.observe(user, ids, isLit = flowOf(true), isOn = flowOf(true), Forwarder(callback, ids))
            }
            sessions[key] = Session(ids, job, death)
        }
    }

    private fun end(key: IBinder) {
        val session = sessions.remove(key) ?: return
        session.job.cancel()
        key.unlinkToDeath(session.death, 0)
    }

    private companion object {
        /** In characters, for all apps. */
        const val MAX_PREVIEWS = 131_072
    }

    private class Forwarder(private val callback: IWidgetCallback, private val ids: MutableStateFlow<List<String>>) :
        WidgetFeed.Listener {
        override fun onContent(app: WidgetApp, id: String, timeline: List<WidgetContent>) = send(id, timeline)

        override fun onGone(packageName: String) =
            ids.value.filter { it.startsWith("$packageName/") }.forEach { send(it, emptyList()) }

        private fun send(id: String, timeline: List<WidgetContent>) {
            try {
                callback.onContent(id, timeline.toTypedArray())
            } catch (e: RemoteException) {
                Log.w("FundamentalWidgets", "cannot send $id to the editor", e)
            }
        }
    }
}
