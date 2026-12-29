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

package org.fundamentalos.lockscreen.part

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** [Failed] is shown once and then looks like [Locked]. */
enum class LockState { Locked, Scanning, Unlocked, Failed }

/** A match is often there sooner than this, and then the lock opens without showing the face at all. */
const val SCAN_DELAY = 120L

/**
 * The padlock at the top. While the camera looks for a face its body turns into one, which looks around;
 * it smiles and becomes an open lock, or shakes its head and becomes a closed one again.
 */
@Composable
fun LockIcon(state: LockState, modifier: Modifier = Modifier) {
    val now by rememberUpdatedState(state)
    val face = remember { Animatable(0f) }
    val open = remember { Animatable(if (state == LockState.Unlocked) 1f else 0f) }
    val mood = remember { Animatable(0f) } // -1 the mouth is flat, 1 a wide smile
    val look = remember { Animatable(0f) }
    val eyes = remember { Animatable(1f) } // 0 closed
    val shake = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // One after the other: a result is shown to its end, also when the next state follows at once.
        snapshotFlow { now }.collect {
            when (it) {
                LockState.Locked -> coroutineScope {
                    launch { open.animateTo(0f, spring(.7f, 500f)) }
                    launch { face.animateTo(0f, spring(.8f, 380f)) }
                }
                LockState.Scanning -> {
                    delay(SCAN_DELAY)
                    if (now == LockState.Scanning) coroutineScope {
                        launch { mood.snapTo(0f) }
                        launch { open.animateTo(0f, tween(150)) }
                        launch { face.animateTo(1f, spring(.72f, 380f)) }
                    }
                }
                LockState.Unlocked -> {
                    if (face.value > 0) {
                        face.animateTo(1f, tween(100))
                        mood.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
                        delay(260)
                    }
                    coroutineScope {
                        launch { face.animateTo(0f, spring(.8f, 380f)) }
                        launch { open.animateTo(1f, spring(.5f, 380f)) }
                    }
                }
                LockState.Failed -> {
                    if (face.value > 0) face.animateTo(1f, tween(100))
                    coroutineScope {
                        launch { mood.animateTo(-1f, tween(120)) }
                        shake.animateTo(0f, keyframes {
                            durationMillis = 460
                            -1.9f at 70
                            1.9f at 170
                            -1.5f at 270
                            .9f at 370
                        })
                    }
                    delay(120)
                    face.animateTo(0f, spring(.8f, 380f))
                }
            }
        }
    }
    LaunchedEffect(state == LockState.Scanning) {
        if (now == LockState.Scanning) {
            delay(SCAN_DELAY + 260)
            while (true) for (to in floatArrayOf(-1f, 1f, 0f)) {
                look.animateTo(to, tween(240, easing = FastOutSlowInEasing))
                delay(260)
                if (to == 0f) for (e in floatArrayOf(.1f, 1f)) eyes.animateTo(e, tween(90))
            }
        } else coroutineScope {
            launch { look.animateTo(0f, tween(120)) }
            launch { eyes.animateTo(1f, tween(90)) }
        }
    }

    val shackle = remember { Path() }
    val mouth = remember { Path() }
    // The eyes and the mouth are holes, which needs a layer of its own.
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val f = face.value
        val o = open.value
        val s = size.minDimension / 24
        scale(s, s, Offset.Zero) {
            translate(shake.value, 0f) {
                // Open, it is pulled out and only its left leg is still inside of the body.
                val up = 2.7f * o - 4.5f * f
                shackle.rewind()
                shackle.moveTo(8.5f, 11f)
                shackle.lineTo(8.5f, 7.7f - up)
                shackle.cubicTo(8.5f, 5.77f - up, 10.07f, 4.2f - up, 12f, 4.2f - up)
                shackle.cubicTo(13.93f, 4.2f - up, 15.5f, 5.77f - up, 15.5f, 7.7f - up)
                shackle.lineTo(15.5f, 10.5f - 2.7f * o.coerceAtLeast(0f) * (1 - f))
                if (f < .9f) drawPath(shackle, Color.White, style = Stroke(1.5f, cap = StrokeCap.Round))

                val left = lerp(5.8f, 3.4f, f)
                val top = lerp(10.5f, 3.9f, f)
                val bottom = lerp(20f, 21.1f, f)
                drawRoundRect(Color.White, Offset(left, top), Size(24 - 2 * left, bottom - top), CornerRadius(lerp(1.2f, 8.6f, f)))

                val shown = ((f - .45f) / .55f).coerceIn(0f, 1f)
                if (shown > 0) translate(look.value * 1.5f + shake.value * .5f, 0f) {
                    val w = 1.8f * shown
                    val h = 3f * shown * eyes.value
                    for (x in floatArrayOf(9.2f, 14.8f)) drawRoundRect(Color.Black, Offset(x - w / 2, 10.6f - h / 2), Size(w, h),
                        CornerRadius(w / 2, minOf(w, h) / 2), blendMode = BlendMode.Clear)
                    val m = mood.value
                    val half = (2.6f + .7f * m.coerceAtLeast(0f)) * shown
                    val deep = 1.5f + if (m < 0) 1.5f * m else 2.4f * m
                    mouth.rewind()
                    mouth.moveTo(12 - half, 15.2f)
                    mouth.quadraticTo(12f, 15.2f + deep * 1.3f * shown, 12 + half, 15.2f)
                    drawPath(mouth, Color.Black, style = Stroke(1.5f * shown, cap = StrokeCap.Round), blendMode = BlendMode.Clear)
                }
            }
        }
    }
}
