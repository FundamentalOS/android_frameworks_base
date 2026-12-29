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
import android.content.pm.PackageManager
import android.os.UserHandle
import com.android.systemui.ActivityIntentHelper
import com.android.systemui.common.domain.interactor.PackageChangeInteractor
import com.android.systemui.common.shared.model.PackageChangeModel
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.deviceentry.domain.interactor.DeviceUnlockedInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.statusbar.NotificationLockscreenUserManager
import com.android.systemui.statusbar.NotificationLockscreenUserManager.NotificationStateChangedListener
import com.android.systemui.statusbar.pipeline.battery.domain.interactor.BatteryInteractor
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
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fundamentalos.lockscreen.BatteryInfo
import org.fundamentalos.lockscreen.LockscreenContract
import org.fundamentalos.lockscreen.config.Widget
import org.fundamentalos.lockscreen.widget.WidgetContent
import org.fundamentalos.lockscreen.widget.hiddenContent

/** What the widgets show, and what a tap on one of them does. */
@SysUISingleton
class WidgetSource
@Inject
constructor(
    @Application private val context: Context,
    @Application private val scope: CoroutineScope,
    @Background private val background: CoroutineContext,
    private val provider: WidgetProviderConnection,
    private val packages: PackageChangeInteractor,
    private val selectedUser: SelectedUserInteractor,
    private val activityStarter: ActivityStarter,
    private val activityIntents: ActivityIntentHelper,
    private val keyguardInteractor: KeyguardInteractor,
    private val clock: SystemClock,
    deviceUnlockedInteractor: DeviceUnlockedInteractor,
    notificationSettings: NotificationLockscreenUserManager,
    batteryInteractor: BatteryInteractor,
) {
    private class Received(val user: Int, val contents: Map<String, WidgetContent>)

    private val received = MutableStateFlow<Received?>(null)
    private val provided = MutableStateFlow<List<Widget.Provided>>(emptyList())
    private val now = MutableStateFlow(0L)

    /** How many lock screens are composed; for a moment there may be two. Main thread. */
    private var running = 0
    private var forgetting: Job? = null

    /** As for notifications: the user or the administrator may keep it off a locked phone, and lockdown always does. */
    private val maySeeSensitive: Flow<Boolean> =
        combine(
                deviceUnlockedInteractor.deviceUnlockStatus.map { it.isUnlocked },
                deviceUnlockedInteractor.isInLockdown.onStart { emit(true) },
                selectedUser.selectedUser.flatMapLatest { user ->
                    notificationSettings.changes().map {
                        notificationSettings.userAllowsPrivateNotificationsInPublic(user)
                    }
                },
            ) { unlocked, lockdown, allowed ->
                unlocked || allowed && !lockdown
            }
            .distinctUntilChanged()

    /**
     * By id, only what may be shown at the moment. It is kept up to date even while there is no lock screen: the next
     * one starts with this value, and it must not show what is sensitive or another user's for even one frame. That
     * only costs anything when the phone is locked or unlocked.
     */
    val contents: StateFlow<Map<String, WidgetContent>> =
        combine(received, provided, selectedUser.selectedUser, maySeeSensitive, now) { all, shown, user, maySee, time ->
                buildMap {
                    if (all?.user == user) {
                        for (w in shown) {
                            val content = all.contents[w.id] ?: continue
                            if (content.validUntil in 1..time) continue
                            put(w.id, if (content.sensitive && !maySee) hiddenContent(context, w, content) else content)
                        }
                    }
                }
            }
            .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** [BatteryInfo.status] stays null: the indication area has that line. */
    val battery: StateFlow<BatteryInfo> =
        combine(batteryInteractor.level.filterNotNull(), batteryInteractor.isCharging) { level, charging ->
                BatteryInfo(level, charging)
            }
            .stateIn(scope, SharingStarted.WhileSubscribed(), BatteryInfo(0, false))

    /** Stays connected to the provider and asks for the widgets in [shown] while the lock screen is composed. */
    suspend fun run(shown: Flow<List<Widget>>): Nothing {
        running++
        forgetting?.cancel()
        try {
            coroutineScope {
                launch { shown.collect { provided.value = it.filterIsInstance<Widget.Provided>() } }
                launch { watchTime() }
                launch {
                    combine(selectedUser.selectedUser, provided.map { it.isNotEmpty() }.distinctUntilChanged(), ::Pair)
                        .collectLatest { (user, needed) -> if (needed) stayConnected(user) }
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

    private suspend fun stayConnected(user: Int) {
        val handle = UserHandle.of(user)
        val ids = provided.map { widgets -> widgets.map { it.id } }.distinctUntilChanged()
        packages
            .packageChanged(handle, LockscreenContract.WIDGET_PROVIDER_PACKAGE)
            .filter { it !is PackageChangeModel.UpdateStarted }
            .map {}
            .onStart { emit(Unit) }
            .collectLatest {
                var wait = FIRST_RETRY
                while (true) {
                    val start = clock.elapsedRealtime()
                    if (!provider.connect(handle, ids) { id, content -> receive(user, id, content) }) {
                        // In the middle of an update it is missing, too. When it is there again, this starts anew.
                        delay(GONE)
                        received.value = null
                        awaitCancellation()
                    }
                    if (clock.elapsedRealtime() - start > STABLE) wait = FIRST_RETRY
                    delay(wait)
                    wait = (wait * 2).coerceAtMost(LAST_RETRY)
                }
            }
    }

    private fun receive(user: Int, id: String, content: WidgetContent?) {
        // A late answer for the user before must not push out what is there for the new one.
        if (user != selectedUser.getSelectedUserId()) return
        received.update { old ->
            val contents = if (old?.user == user) old.contents else emptyMap()
            Received(user, if (content != null) contents + (id to content) else contents - id)
        }
    }

    /** Takes away what goes out of date. While the phone dozes only the tick of each minute is sure to come. */
    private suspend fun watchTime() {
        combine(received, keyguardInteractor.dozeTimeTick.onStart { emit(0) }) { all, _ -> all }
            .collectLatest { all ->
                val time = clock.currentTimeMillis()
                now.value = time
                val next = all?.contents?.values?.map { it.validUntil }?.filter { it > time }?.minOrNull()
                if (next != null) {
                    delay(next - time)
                    now.value = maxOf(next, clock.currentTimeMillis())
                }
            }
    }

    /** The caller has made sure that it was not an accidental touch. */
    fun open(widget: Widget) {
        when (widget) {
            Widget.Battery ->
                activityStarter.postStartActivityDismissingKeyguard(Intent(Intent.ACTION_POWER_USAGE_SUMMARY), 0)
            is Widget.App -> open(widget)
            // Also when it is out of date: the app can still be opened then.
            is Widget.Provided ->
                received.value
                    ?.takeIf { it.user == selectedUser.getSelectedUserId() }
                    ?.contents?.get(widget.id)?.open
                    ?.let { activityStarter.startPendingIntentMaybeDismissingKeyguard(it, null, null) }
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

    /** In milliseconds. */
    private companion object {
        /** How long the last content is kept without a lock screen. */
        const val KEEP = 10 * 60_000L
        /** How long the provider may be missing before what it has sent goes, too. */
        const val GONE = 30_000L
        const val FIRST_RETRY = 1_000L
        const val LAST_RETRY = 5 * 60_000L
        /** A connection that has lasted this long starts over with the short wait. */
        const val STABLE = 60_000L
    }
}
