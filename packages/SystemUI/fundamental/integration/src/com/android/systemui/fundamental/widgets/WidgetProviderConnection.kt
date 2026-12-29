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
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.RemoteException
import android.os.UserHandle
import android.util.Log
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fundamentalos.lockscreen.LockscreenContract
import org.fundamentalos.lockscreen.widget.ILockscreenWidgetCallback
import org.fundamentalos.lockscreen.widget.ILockscreenWidgetProvider
import org.fundamentalos.lockscreen.widget.WidgetContent

/**
 * Talks to the app that supplies the widgets. Only oneway methods of version 1 are called, so there is no need to ask
 * for the version, and an app that hangs cannot hold up anything here.
 */
class WidgetProviderConnection
@Inject
constructor(@Application private val context: Context, @Background private val background: CoroutineContext) {
    /**
     * Stays connected for [user] until the connection is lost, and hands every answer for the widgets in [ids] to
     * [onContent], on any thread. False: there is no app that may supply widgets.
     */
    suspend fun connect(
        user: UserHandle,
        ids: Flow<List<String>>,
        onContent: (String, WidgetContent?) -> Unit,
    ): Boolean =
        withContext(background) {
            val intent = find(user) ?: return@withContext false
            // Null: disconnected. It is not worth waiting for the system to start the app again: an update takes the
            // binding away for good, and trying again looks the same in all cases.
            val states = Channel<ILockscreenWidgetProvider?>(Channel.CONFLATED)
            val connection =
                object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName, service: IBinder) {
                        states.trySend(ILockscreenWidgetProvider.Stub.asInterface(service))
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
            val callback =
                object : ILockscreenWidgetCallback.Stub() {
                    override fun onContent(id: String, content: WidgetContent?) = onContent(id, content)

                    override fun onWidgetsChanged() {} // for the editor
                }
            var provider: ILockscreenWidgetProvider? = null
            try {
                if (context.bindServiceAsUser(intent, connection, FLAGS, user)) {
                    provider = states.receive()
                    provider?.let { p ->
                        coroutineScope {
                            val observing = launch { ids.collect { p.setObserved(callback, it.toTypedArray()) } }
                            while (states.receive() != null) {}
                            observing.cancel()
                        }
                    }
                }
            } catch (e: RemoteException) {
                Log.w(TAG, "lost the widget provider", e)
            } catch (e: SecurityException) {
                Log.w(TAG, "may not bind to the widget provider", e)
            } finally {
                try {
                    provider?.setObserved(callback, emptyArray())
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
            true
        }

    /** Only the app that came with the system, or an update of it, and only if it is signed like the system. */
    private fun find(user: UserHandle): Intent? {
        val intent =
            Intent(LockscreenContract.ACTION_WIDGET_PROVIDER).setPackage(LockscreenContract.WIDGET_PROVIDER_PACKAGE)
        val service =
            context.packageManager
                .resolveServiceAsUser(intent, PackageManager.MATCH_SYSTEM_ONLY, user.identifier)
                ?.serviceInfo ?: return null
        if (!service.applicationInfo.isSignedWithPlatformKey) {
            Log.w(TAG, "the widget provider is not signed by the system")
            return null
        }
        return intent.setComponent(service.componentName)
    }

    private companion object {
        const val TAG = "FundamentalWidgets"
        /** What it sends is on the display, but it need not run like the foreground app while the phone dozes. */
        const val FLAGS = Context.BIND_AUTO_CREATE or Context.BIND_FOREGROUND_SERVICE_WHILE_AWAKE
    }
}
