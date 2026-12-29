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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import org.fundamentalos.lockscreen.clock.ClockState
import org.fundamentalos.ui.material.Material
import org.fundamentalos.ui.material.drawMaterial

/**
 * Shows where the fingerprint sensor is. On the way to the always-on display gaps open in the ring, and it
 * gets thinner and grey. It cannot move away from the sensor, so against burn-in the dashes wander along it.
 */
@Composable
fun SensorRing(clock: ClockState, modifier: Modifier = Modifier) = Box(modifier) {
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
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1 - clock.doze() }.drawMaterial(Material.Control, ring))
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = .6f * clock.doze() }.drawMaterial(draw = ring))
}

private const val DASHES = 24
