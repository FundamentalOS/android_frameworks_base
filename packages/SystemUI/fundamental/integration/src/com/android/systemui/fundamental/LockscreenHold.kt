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

import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject

/**
 * Keeps the lock screen on the display while the user is busy with it, also if they want to skip it as soon as their
 * face has unlocked the phone. The phone is unlocked then, but going on takes a swipe.
 */
@SysUISingleton
class LockscreenHold @Inject constructor() {
    /** A finger is on the lock screen. It may become a long press, or it is in the middle of something else. */
    @Volatile var isPressed = false

    /** There was a long press. This also covers the way back from the editor. */
    @Volatile var isHeld = false
        private set

    /** The face was recognised during the press, so the lock screen would be gone without it. */
    @Volatile var isSkipPending = false
        private set

    val isActive: Boolean
        get() = isPressed || isHeld

    fun hold() {
        isHeld = true
        isSkipPending = false
    }

    fun onSkipPrevented() {
        isSkipPending = !isHeld
    }

    fun takePendingSkip(): Boolean = isSkipPending.also { isSkipPending = false }

    /** The next time the display is on, all of this is over. */
    fun onStartedGoingToSleep() {
        isHeld = false
        isSkipPending = false
    }
}
