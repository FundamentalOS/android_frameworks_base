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

package org.fundamentalos.lockscreen.clock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import org.fundamentalos.clock.ClockFrame
import org.fundamentalos.clock.ClockSettings
import org.fundamentalos.lockscreen.LockscreenState
import org.fundamentalos.lockscreen.layout.LockscreenFrame
import org.fundamentalos.ui.material.Material
import org.fundamentalos.ui.material.material

/** [clock] fills the space it is given. */
@Composable
fun ClockView(clock: Clock, state: ClockState, settings: ClockSettings, modifier: Modifier = Modifier) {
    fun DrawScope.frame(): ClockFrame {
        // Whatever is read here draws it again, so not more than it needs.
        val time = if (clock.showsSeconds) state.time() else state.minute()
        return ClockFrame(size.width, size.height, density, time, state.is24Hour, state.doze(), settings)
    }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize().material()) { drawIntoCanvas { clock.draw(it.nativeCanvas, frame()) } }
        if (clock.hasHands) Canvas(Modifier.fillMaxSize().material(Material.Bright)) {
            drawIntoCanvas { clock.drawHands(it.nativeCanvas, frame()) }
        }
        if (clock.hasSecondary) Canvas(Modifier.fillMaxSize().material(Material.Secondary)) {
            drawIntoCanvas { clock.drawSecondary(it.nativeCanvas, frame()) }
        }
    }
}

@Composable
fun BoxScope.ClockPart(f: LockscreenFrame, state: LockscreenState, height: Dp = f.clockHeight) =
    ClockView(state.clocks.byId(state.config.clock), state.clock, state.config.clockSettings,
        Modifier.align(Alignment.TopCenter).offset(y = f.clockTop).padding(horizontal = f.side).fillMaxWidth().height(height))
