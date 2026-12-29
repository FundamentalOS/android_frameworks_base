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

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import com.android.systemui.ActivityIntentHelper
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.deviceentry.domain.interactor.DeviceUnlockedInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardTransitionInteractor
import com.android.systemui.keyguard.shared.model.KeyguardState
import com.android.systemui.keyguard.shared.model.TransitionState
import com.android.systemui.settings.UserTracker
import com.google.android.msdl.data.model.MSDLToken
import com.google.android.msdl.domain.MSDLPlayer
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.fundamentalos.lockscreen.LockscreenContract

/**
 * Opens the editor, which is an app of its own and may be missing. It lies on top of the lock screen, which is there
 * again when the editor closes.
 */
@SysUISingleton
class EditorStarter
@Inject
constructor(
    @Application private val context: Context,
    private val hold: LockscreenHold,
    private val opening: EditorOpening,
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
        if (!isShown || opening.isActive) return Result.Unavailable
        hold.hold()
        if (editor?.exported != true) return Result.Unavailable

        haptics.playToken(MSDLToken.LONG_PRESS)
        // A face or a trusted device count as well: the phone is unlocked then, although it still shows this.
        if (!deviceUnlockedInteractor.deviceUnlockStatus.value.isUnlocked) return Result.Locked
        // Not with ActivityStarter: that leaves the lock screen whenever the phone is unlocked. Always a new one, because
        // an old one may have given up its place on top of the lock screen.
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        intent.putExtra(LockscreenContract.EXTRA_COVERED, opening.start())
        return withContext(background) {
            try {
                context.startActivityAsUser(intent, userTracker.userHandle)
                Result.Started
            } catch (e: ActivityNotFoundException) {
                Log.e(TAG, "no editor", e)
                opening.cancel()
                Result.Unavailable
            }
        }
    }

    private companion object {
        const val TAG = "LockscreenEditorStarter"
    }
}
