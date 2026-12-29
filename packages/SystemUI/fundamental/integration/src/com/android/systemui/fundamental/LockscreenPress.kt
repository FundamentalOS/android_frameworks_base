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

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.deviceentry.domain.interactor.DeviceEntryInteractor
import com.android.systemui.deviceentry.domain.interactor.DeviceUnlockedInteractor
import com.android.systemui.scene.domain.interactor.LegacySceneInteractor
import com.android.systemui.scene.shared.model.Scenes
import javax.inject.Inject

/** Tells [LockscreenHold] about the fingers on the lock screen. */
@SysUISingleton
class LockscreenPress
@Inject
constructor(
    private val hold: LockscreenHold,
    private val deviceEntryInteractor: DeviceEntryInteractor,
    private val deviceUnlockedInteractor: DeviceUnlockedInteractor,
    private val sceneInteractor: LegacySceneInteractor,
) {
    /** Only watches, and takes nothing from the others. */
    val modifier =
        Modifier.pointerInput(this) {
            awaitPointerEventScope {
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        onChange(event.changes.any { it.pressed })
                    }
                } finally {
                    onChange(false)
                }
            }
        }

    private fun onChange(isPressed: Boolean) {
        if (hold.isPressed == isPressed) return
        hold.isPressed = isPressed
        if (isPressed || !hold.takePendingSkip()) return
        // It was no long press. Unless it has already led elsewhere, do now what the face would have done.
        if (deviceUnlockedInteractor.isUnlocked && sceneInteractor.transitionStateFlow.value.isIdle(Scenes.Lockscreen)) {
            deviceEntryInteractor.attemptDeviceEntry("face recognised during a touch")
        }
    }
}
