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

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.TaskInfo
import android.view.SurfaceControl
import com.android.app.animation.Interpolators
import org.fundamentalos.lockscreen.LockscreenContract

/** Whether this is the editor, which lies on top of the lock screen while that stays where it is. */
fun TaskInfo?.isLockscreenEditor(): Boolean =
    this != null && (baseIntent.component ?: topActivity)?.packageName == LockscreenContract.EDITOR_PACKAGE

/** Its first and its last picture look like the lock screen. So nothing moves, it only covers and uncovers that. */
object EditorTransition {
    private const val OPEN_MILLIS = 100L
    const val CLOSE_MILLIS = 150L
    /** The lock screen is put together again behind it first. */
    const val CLOSE_DELAY_MILLIS = 200L

    /** Fades in [leash], which has to be invisible before. On a thread with a looper. */
    fun open(leash: SurfaceControl, onEnd: () -> Unit) {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = OPEN_MILLIS
            interpolator = Interpolators.LINEAR
            addUpdateListener { leash.fade(it.animatedValue as Float) }
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) = onEnd()
                }
            )
            start()
        }
    }

    private fun SurfaceControl.fade(alpha: Float) {
        if (isValid) SurfaceControl.Transaction().use { it.setAlpha(this, alpha).apply() }
    }
}
