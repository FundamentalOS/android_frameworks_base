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

package org.fundamentalos.lockscreen.layout

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import org.fundamentalos.lockscreen.clock.ClockState

/**
 * On the always-on display everything but the sensor draws in a little towards the middle of the screen.
 * Against burn-in it then drifts from there, one step a minute in a slow figure of eight; it always
 * starts at zero, so that going to sleep looks the same every time. How far it draws in differs a little
 * from one time to the next: otherwise short looks at the screen would all begin on the same pixels.
 */
@Composable
fun Modifier.drawIn(clock: ClockState): Modifier {
    var since by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(clock) {
        snapshotFlow { clock.doze() > 0 }.collect { if (it) since = SystemClock.elapsedRealtime() }
    }
    return graphicsLayer { drawIn(clock, since) }
}

private fun GraphicsLayerScope.drawIn(clock: ClockState, since: Long) {
    val doze = clock.doze()
    if (doze == 0f) return
    clock.minute() // drawn again when it changes
    val varied = (since / 1000 * .618).rem(1.0).toFloat()
    val scale = 1 - (.015f + .005f * varied) * doze
    scaleX = scale
    scaleY = scale
    val minutes = (SystemClock.elapsedRealtime() - since).coerceAtLeast(0) / 60_000
    // Sideways only as much as a stroke is wide, because the eye notices that first.
    translationX = (sin(minutes * 2 * PI / 83) * 3.dp.toPx() * doze).roundToInt().toFloat()
    translationY = (sin(minutes * 2 * PI / 521) * 12.dp.toPx() * doze).roundToInt().toFloat()
}
