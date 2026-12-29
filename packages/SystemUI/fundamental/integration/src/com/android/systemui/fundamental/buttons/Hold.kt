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

package com.android.systemui.fundamental.buttons

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUp
import com.android.systemui.keyguard.ui.binder.KeyguardBottomAreaVibrations.ShakeAnimationCycles
import com.android.systemui.keyguard.ui.binder.KeyguardBottomAreaVibrations.ShakeAnimationDuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How a button moves under the finger: the numbers are those of `pressable` in the UI library. */
internal class Press(private val scope: CoroutineScope, private val view: View) {
    val scale = Animatable(1f)
    /** To the side, in dp. */
    val shift = Animatable(0f)
    private var growing: Job? = null

    fun grow(millis: Int = 0) {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        growing = scope.launch { scale.animateTo(1.25f, tween(maxOf(110, millis), easing = FastOutSlowInEasing)) }
    }

    /** With [finish] a very short click is seen, too. */
    fun shrink(finish: Boolean) {
        val before = growing
        scope.launch {
            if (finish) before?.join()
            scale.animateTo(1f, spring(.45f, 420f))
        }
    }

    fun shake() {
        val swings = ShakeAnimationCycles.toInt() * 2
        val step = tween<Float>(ShakeAnimationDuration.inWholeMilliseconds.toInt() / (swings + 1))
        scope.launch {
            repeat(swings) { shift.animateTo(if (it % 2 == 0) SHAKE else -SHAKE, step) }
            shift.animateTo(0f, step)
        }
    }

    private companion object {
        const val SHAKE = 4f
    }
}

/**
 * A finger has to hold for [holdMillis], so that nothing happens in a pocket. A mouse or a pen can not touch by
 * accident, so it only has to click. Moving away ends it, without a word: that was a swipe.
 */
internal suspend fun PointerInputScope.detectHold(
    press: Press,
    holdMillis: () -> Int,
    onHold: () -> Unit,
    onTooShort: () -> Unit,
    onClick: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown()
    down.consume() // or the lock screen takes it for a tap or a long press of its own
    val isFinger = down.type == PointerType.Touch
    val hold = holdMillis()
    press.grow(if (isFinger) hold else 0)
    try {
        // Null: still down when the time is over.
        val isTap = if (isFinger) withTimeoutOrNull(hold.toLong()) { awaitTap(down) } else awaitTap(down)
        when {
            isTap == null -> {
                onHold()
                do {
                    val event = awaitPointerEvent()
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
            !isTap -> {}
            isFinger -> onTooShort()
            else -> onClick()
        }
    } finally {
        press.shrink(finish = !isFinger)
    }
}

/** Whether the pointer goes up again where it came down. */
private suspend fun AwaitPointerEventScope.awaitTap(down: PointerInputChange): Boolean {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return false
        val way = (change.position - down.position).getDistance()
        if (change.isConsumed || way > viewConfiguration.touchSlop) return false
        if (change.changedToUp()) {
            change.consume()
            return true
        }
        // Somebody else, such as the shade, has taken over.
        if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.isConsumed }) return false
    }
}
