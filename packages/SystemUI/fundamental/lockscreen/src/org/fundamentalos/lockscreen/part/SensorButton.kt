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
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import org.fundamentalos.lockscreen.R
import org.fundamentalos.lockscreen.clock.ClockState
import org.fundamentalos.ui.component.RoundFace
import org.fundamentalos.ui.material.drawMaterial

/**
 * Shows where the fingerprint sensor is, in the middle of its area. On the way to the always-on display the button
 * goes away and leaves the lines of the fingerprint, in which gaps open while they get thinner and darker. They cannot
 * move away from the sensor, so against burn-in the dashes wander along them.
 */
@Composable
fun SensorButton(clock: ClockState, modifier: Modifier = Modifier) = Box(modifier, Alignment.Center) {
    val symbol = ImageVector.vectorResource(R.drawable.ic_fundamental_fingerprint)
    val density = LocalDensity.current
    val lines = remember(symbol, density) { symbol.lines(with(density) { SIZE.toPx() }, density.density) }
    val fingerprint: DrawScope.(Brush) -> Unit = remember(clock, lines) {
        { brush ->
            val doze = clock.doze()
            val gap = GAP.toPx() * doze
            val dashes = if (gap <= 0) null else {
                val period = DASH.toPx() + GAP.toPx()
                PathEffect.dashPathEffect(floatArrayOf(period - gap, gap), clock.minute().minute % 10 / 10f * period)
            }
            drawPath(lines, brush, style = Stroke(lerp(2.dp, 1.3.dp, doze).toPx(), cap = StrokeCap.Round, pathEffect = dashes))
        }
    }
    RoundFace(null, Modifier.requiredSize(SIZE).graphicsLayer { alpha = (1 - 2 * clock.doze()).coerceAtLeast(0f) })
    // On the button in the colour of its symbols, on the always-on display in the one the user has chosen for the rest.
    Box(Modifier.requiredSize(SIZE).graphicsLayer { alpha = 1 - clock.doze() }.drawMaterial(tinted = false, draw = fingerprint))
    Box(Modifier.requiredSize(SIZE).graphicsLayer { alpha = .6f * clock.doze() }.drawMaterial(draw = fingerprint))
}

/** All paths of this symbol as one, in the middle of a square of [size] pixels. */
private fun ImageVector.lines(size: Float, density: Float) = Path().also { all ->
    for (node in root) if (node is VectorPath) all.addPath(node.pathData.toPath())
    all.transform(Matrix().apply {
        translate(size / 2, size / 2)
        scale(density, density)
        translate(-viewportWidth / 2, -viewportHeight / 2)
    })
}

private val SIZE = 72.dp
private val DASH = 3.dp
private val GAP = 3.dp
