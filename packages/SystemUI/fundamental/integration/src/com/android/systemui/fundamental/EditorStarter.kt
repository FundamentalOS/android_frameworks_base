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

package com.android.systemui.fundamental

import android.content.Intent
import com.android.systemui.ActivityIntentHelper
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.deviceentry.domain.interactor.DeviceUnlockedInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardTransitionInteractor
import com.android.systemui.keyguard.shared.model.KeyguardState
import com.android.systemui.keyguard.shared.model.TransitionState
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.settings.UserTracker
import com.google.android.msdl.data.model.MSDLToken
import com.google.android.msdl.domain.MSDLPlayer
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.fundamentalos.lockscreen.LockscreenContract

/** Goes from the lock screen to its editor, which is an app of its own and may be missing. */
@SysUISingleton
class EditorStarter
@Inject
constructor(
    private val activityStarter: ActivityStarter,
    private val intentHelper: ActivityIntentHelper,
    private val deviceUnlockedInteractor: DeviceUnlockedInteractor,
    private val transitionInteractor: KeyguardTransitionInteractor,
    private val userTracker: UserTracker,
    private val haptics: MSDLPlayer,
    @Background private val background: CoroutineDispatcher,
) {
    enum class Result {
        Started,
        /** The phone has to be unlocked first. */
        Locked,
        /** There is no editor, or the lock screen is just coming or going. */
        Unavailable,
    }

    suspend fun start(): Result {
        val intent = Intent(LockscreenContract.ACTION_EDIT).setPackage(LockscreenContract.EDITOR_PACKAGE)
        val editor = withContext(background) { intentHelper.getTargetActivityInfo(intent, userTracker.userId, false) }
        val step = transitionInteractor.transitionState.value
        val isShown = step.to == KeyguardState.LOCKSCREEN && step.transitionState == TransitionState.FINISHED
        if (editor?.exported != true || !isShown) return Result.Unavailable

        haptics.playToken(MSDLToken.LONG_PRESS)
        // A face or a trusted device count as well: the phone is unlocked then, although it still shows this.
        if (!deviceUnlockedInteractor.deviceUnlockStatus.value.isUnlocked) return Result.Locked
        activityStarter.postStartActivityDismissingKeyguard(intent, 0)
        return Result.Started
    }
}
