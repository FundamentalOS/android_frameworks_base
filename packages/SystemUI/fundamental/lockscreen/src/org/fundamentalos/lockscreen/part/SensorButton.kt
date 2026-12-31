/*
 * Copyright (C) 2026-2027 FundamentalOS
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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import org.fundamentalos.lockscreen.R
import org.fundamentalos.lockscreen.clock.ClockState
import org.fundamentalos.ui.component.RoundFace
import org.fundamentalos.ui.material.drawMaterial

/**
 * Shows where the fingerprint sensor is, in the middle of its area. On the way to the always-on display the button
 * goes away and leaves its edge, in which gaps open while it gets thinner and grey. It cannot move away from the
 * sensor, so against burn-in the dashes wander along it.
 */
@Composable
fun SensorButton(clock: ClockState, modifier: Modifier = Modifier) = Box(modifier, Alignment.Center) {
    val ring: DrawScope.(Brush) -> Unit = remember(clock) {
        { brush ->
            val doze = clock.doze()
            val line = lerp(3.dp, 1.5.dp, doze).toPx()
            val radius = (size.minDimension - line) / 2
            val period = (2 * PI * radius / DASHES).toFloat()
            // The round ends reach into the gap by half a line each.
            val gap = (.42f * period + line) * doze
            val dashes = if (gap < .5f) null else PathEffect.dashPathEffect(
                floatArrayOf(period - gap, gap), clock.minute().minute % 10 / 10f * period)
            drawCircle(brush, radius, style = Stroke(line, cap = StrokeCap.Round, pathEffect = dashes))
        }
    }
    RoundFace(R.drawable.ic_fundamental_fingerprint, Modifier.requiredSize(SIZE).graphicsLayer { alpha = (1 - 2 * clock.doze()).coerceAtLeast(0f) }, symbolSize = 40.dp)
    Box(Modifier.requiredSize(SIZE).graphicsLayer { alpha = .6f * clock.doze() }.drawMaterial(draw = ring))
}

private val SIZE = 72.dp
private const val DASHES = 24
