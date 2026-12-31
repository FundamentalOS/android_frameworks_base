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

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.UserHandle
import com.android.systemui.ActivityIntentHelper
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.deviceentry.domain.interactor.DeviceUnlockedInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.power.domain.interactor.PowerInteractor
import com.android.systemui.power.shared.model.ScreenPowerState
import com.android.systemui.statusbar.NotificationLockscreenUserManager
import com.android.systemui.statusbar.NotificationLockscreenUserManager.NotificationStateChangedListener
import com.android.systemui.user.domain.interactor.SelectedUserInteractor
import com.android.systemui.util.time.SystemClock
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fundamentalos.lockscreen.config.LockscreenConfig
import org.fundamentalos.lockscreen.config.Widget
import org.fundamentalos.lockscreen.widget.hiddenContent
import org.fundamentalos.widget.WidgetContent
import org.fundamentalos.widget.at
import org.fundamentalos.widget.nextChange

/** What the widgets show, and what a tap on one of them does. */
@SysUISingleton
class WidgetSource
@Inject
constructor(
    @Application private val context: Context,
    @Application private val scope: CoroutineScope,
    @Background private val background: CoroutineContext,
    private val feed: WidgetFeed,
    private val power: PowerInteractor,
    private val selectedUser: SelectedUserInteractor,
    private val activityStarter: ActivityStarter,
    private val activityIntents: ActivityIntentHelper,
    private val keyguardInteractor: KeyguardInteractor,
    private val clock: SystemClock,
    deviceUnlockedInteractor: DeviceUnlockedInteractor,
    notificationSettings: NotificationLockscreenUserManager,
) {
    /** What an app has sent for a widget. */
    private class Sent(val name: String, val timeline: List<WidgetContent>, val isTrusted: Boolean)

    private class Received(val user: Int, val contents: Map<String, Sent>)

    /** The widgets on the lock screen, and the apps that may show something while it is locked. */
    private data class Shown(val widgets: List<Widget.Provided> = emptyList(), val publicApps: Set<String> = emptySet())

    private data class Privacy(val isUnlocked: Boolean, val isInLockdown: Boolean, val allowsPrivate: Boolean)

    private val received = MutableStateFlow<Received?>(null)
    private val shown = MutableStateFlow(Shown())
    private val now = MutableStateFlow(0L)

    /** How many lock screens are composed; for a moment there may be two. Main thread. */
    private var running = 0
    private var forgetting: Job? = null

    private val isOn: Flow<Boolean> =
        combine(power.isAwake, power.screenPowerState) { isAwake, screen ->
            isAwake || screen != ScreenPowerState.SCREEN_OFF
        }

    private val privacy: Flow<Privacy> =
        combine(
                deviceUnlockedInteractor.deviceUnlockStatus.map { it.isUnlocked },
                deviceUnlockedInteractor.isInLockdown.onStart { emit(true) },
                selectedUser.selectedUser.flatMapLatest { user ->
                    notificationSettings.changes().map {
                        notificationSettings.userAllowsPrivateNotificationsInPublic(user)
                    }
                },
                ::Privacy,
            )
            .distinctUntilChanged()

    /**
     * On a locked phone our own widgets follow the setting for notifications, unless what they show is public anyway.
     * Other apps need the user's consent, and then only show what is public; lockdown takes them away as well.
     */
    private fun Privacy.maySee(widget: Widget.Provided, content: WidgetContent, sent: Sent, publicApps: Set<String>) =
        isUnlocked ||
            if (sent.isTrusted) content.isPublic || allowsPrivate && !isInLockdown
            else content.isPublic && !isInLockdown && widget.packageName in publicApps

    /**
     * By id, only what may be shown at the moment. It is kept up to date even while there is no lock screen: the next
     * one starts with this value, and it must not show what is sensitive or another user's for even one frame. That
     * only costs anything when the phone is locked or unlocked.
     */
    val contents: StateFlow<Map<String, WidgetContent>> =
        combine(received, shown, selectedUser.selectedUser, privacy, now) { all, shown, user, privacy, time ->
                buildMap {
                    if (all?.user == user) {
                        for (w in shown.widgets) {
                            val sent = all.contents[w.id] ?: continue
                            val content = sent.timeline.at(time) ?: continue
                            val maySee = privacy.maySee(w, content, sent, shown.publicApps)
                            put(w.id, if (maySee) content else hiddenContent(context, w, sent.name, content))
                        }
                    }
                }
            }
            .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** Stays connected to the apps whose widgets are in [config] while the lock screen is composed. */
    suspend fun run(config: Flow<LockscreenConfig>): Nothing {
        running++
        forgetting?.cancel()
        try {
            coroutineScope {
                launch {
                    config.collect {
                        shown.value = Shown(it.widgets.filterIsInstance<Widget.Provided>(), it.publicApps)
                    }
                }
                launch { watchTime() }
                launch {
                    val ids = shown.map { all -> all.widgets.map { it.id } }.distinctUntilChanged()
                    selectedUser.selectedUser.collectLatest { user ->
                        feed.observe(user, ids, isLit = power.isAwake, isOn, listenerFor(user))
                    }
                }
                awaitCancellation()
            }
        } finally {
            // The display is often lit again soon, and then everything should be there at once.
            if (--running == 0)
                forgetting =
                    scope.launch {
                        delay(KEEP)
                        received.value = null
                    }
        }
    }

    private fun listenerFor(user: Int) =
        object : WidgetFeed.Listener {
            override fun onContent(app: WidgetApp, id: String, timeline: List<WidgetContent>) {
                val name = app.widgets.find { it.id == id }?.name ?: return
                change(user) { it + (id to Sent(name, timeline, app.isTrusted)) }
            }

            override fun onGone(packageName: String) =
                change(user) { all -> all.filterKeys { !it.startsWith("$packageName/") } }
        }

    private fun change(user: Int, to: (Map<String, Sent>) -> Map<String, Sent>) {
        // A late answer for the user before must not push out what is there for the new one.
        if (user != selectedUser.getSelectedUserId()) return
        received.update { old -> Received(user, to(if (old?.user == user) old.contents else emptyMap())) }
    }

    /** Goes on to what is next, and takes away what goes out of date. While the phone dozes only the tick of each minute is sure to come. */
    private suspend fun watchTime() {
        combine(received, keyguardInteractor.dozeTimeTick.onStart { emit(0) }) { all, _ -> all }
            .collectLatest { all ->
                var time = clock.currentTimeMillis()
                now.value = time
                while (true) {
                    val next = all?.contents?.values?.mapNotNull { it.timeline.nextChange(time) }?.minOrNull() ?: break
                    delay(next - time)
                    time = maxOf(next, clock.currentTimeMillis())
                    now.value = time
                }
            }
    }

    /** The caller has made sure that it was not an accidental touch. */
    fun open(widget: Widget) {
        when (widget) {
            is Widget.App -> open(widget)
            // Also when it is out of date: the app can still be opened then.
            // Always unlocks first: no app may put a window of its own over the lock screen this way.
            is Widget.Provided ->
                received.value
                    ?.takeIf { it.user == selectedUser.getSelectedUserId() }
                    ?.contents?.get(widget.id)?.timeline
                    ?.let { all -> all.at(clock.currentTimeMillis()) ?: all.lastOrNull() }
                    ?.open
                    ?.let { activityStarter.startPendingIntentDismissingKeyguard(it) }
        }
    }

    private fun open(app: Widget.App) {
        val component = ComponentName.unflattenFromString(app.component) ?: return
        val user = selectedUser.getSelectedUserId()
        val intent =
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(component)
                // With the second one ActivityStarter does not close what is open in the app.
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        scope.launch {
            // Null: uninstalled, or not for us to start, which would throw after unlocking.
            val overLockscreen =
                withContext(background) {
                    activityIntents
                        .getTargetActivityInfo(intent, user, false)
                        ?.takeIf { it.exported && (it.permission == null || isGranted(it.permission)) }
                        ?.let { activityIntents.wouldShowOverLockscreen(intent, user) }
                } ?: return@launch
            activityStarter.startActivity(intent, true, null, overLockscreen, UserHandle.of(user))
        }
    }

    private fun isGranted(permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun NotificationLockscreenUserManager.changes(): Flow<Unit> =
        callbackFlow {
                val listener = NotificationStateChangedListener { trySend(Unit) }
                addNotificationStateChangedListener(listener)
                send(Unit)
                awaitClose { removeNotificationStateChangedListener(listener) }
            }
            .conflate()

    private companion object {
        /** How long the last content is kept without a lock screen, in milliseconds. */
        const val KEEP = 10 * 60_000L
    }
}
