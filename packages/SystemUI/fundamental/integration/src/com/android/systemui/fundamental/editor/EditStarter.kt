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
package com.android.systemui.fundamental.editor

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.deviceentry.domain.interactor.DeviceUnlockedInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardDismissActionInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardTransitionInteractor
import com.android.systemui.keyguard.shared.model.KeyguardState
import com.android.systemui.keyguard.shared.model.TransitionState
import com.android.systemui.keyguard.shared.model.TransitionStep
import com.android.systemui.power.domain.interactor.PowerInteractor
import com.android.systemui.user.domain.interactor.SelectedUserInteractor
import com.google.android.msdl.data.model.MSDLToken
import com.google.android.msdl.domain.MSDLPlayer
import javax.inject.Inject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Decides when the lock screen turns into its editor, and when that has to end. */
@SysUISingleton
class EditStarter
@Inject
constructor(
    private val session: EditSession,
    private val deviceUnlockedInteractor: DeviceUnlockedInteractor,
    private val transitionInteractor: KeyguardTransitionInteractor,
    private val dismissActionInteractor: KeyguardDismissActionInteractor,
    private val powerInteractor: PowerInteractor,
    private val users: SelectedUserInteractor,
    private val haptics: MSDLPlayer,
) {
    enum class Result {
        Started,
        /** The phone has to be unlocked first. */
        Locked,
        /** It is being edited already, or the lock screen is just coming or going. */
        Unavailable,
    }

    /** Until cancelled. */
    suspend fun run(): Unit = coroutineScope {
        launch { startOnRequest() }
        // Nothing of it is left when the display goes on again.
        launch { powerInteractor.isAsleep.filter { it }.collect { session.end() } }
        // The next user has another lock screen.
        launch { users.selectedUser.drop(1).collect { session.end() } }
        launch {
            combine(
                    deviceUnlockedInteractor.deviceUnlockStatus.map { it.isUnlocked },
                    // Another app on top, such as a call, ends it as well.
                    transitionInteractor.transitionState.map { it.to == KeyguardState.LOCKSCREEN },
                    Boolean::and,
                )
                .distinctUntilChanged()
                .collect { canEdit ->
                    if (!canEdit && session.state.value == EditSession.State.Editing) session.end()
                }
        }
    }

    /** After the user has asked for it on the locked phone and has unlocked that. */
    private suspend fun startOnRequest() {
        session.state.collectLatest { state ->
            if (state != EditSession.State.Unlocked) return@collectLatest
            // From the bouncer it takes a moment.
            withTimeoutOrNull(RETURN_MILLIS) { transitionInteractor.transitionState.first { it.isOnLockscreen } }
            session.end()
            start()
        }
    }

    fun start(): Result {
        if (session.state.value == EditSession.State.Editing) return Result.Unavailable
        if (!transitionInteractor.transitionState.value.isOnLockscreen) return Result.Unavailable
        haptics.playToken(MSDLToken.LONG_PRESS)
        // A face or a trusted device count as well: the phone is unlocked then, although it still shows this.
        if (!deviceUnlockedInteractor.deviceUnlockStatus.value.isUnlocked) {
            // What was tapped before, such as a widget, would otherwise still open now, even after the display was off.
            dismissActionInteractor.clearDismissAction()
            session.request()
            return Result.Locked
        }
        session.edit()
        return Result.Started
    }

    private val TransitionStep.isOnLockscreen
        get() = to == KeyguardState.LOCKSCREEN && transitionState == TransitionState.FINISHED

    private companion object {
        const val RETURN_MILLIS = 2_000L
    }
}
