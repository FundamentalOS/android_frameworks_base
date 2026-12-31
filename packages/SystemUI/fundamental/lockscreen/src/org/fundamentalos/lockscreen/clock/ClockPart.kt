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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import java.util.Locale
import org.fundamentalos.clock.ClockFrame
import org.fundamentalos.clock.ClockSettings
import org.fundamentalos.lockscreen.LockscreenState
import org.fundamentalos.lockscreen.layout.LockscreenFrame
import org.fundamentalos.lockscreen.part.dateText
import org.fundamentalos.lockscreen.part.lunarDate
import org.fundamentalos.ui.material.Material
import org.fundamentalos.ui.material.material

/** [clock] fills the space it is given. Round digits reach a little below it, so it has to fade with [alpha]: a layer
 * around it would cut them off. */
@Composable
fun ClockView(
    clock: Clock, state: ClockState, settings: ClockSettings, isLunar: Boolean, modifier: Modifier = Modifier, alpha: () -> Float = { 1f },
) {
    fun DrawScope.frame(): ClockFrame {
        // Whatever is read here draws it again, so not more than it needs.
        val time = if (clock.showsSeconds) state.time() else state.minute()
        val lunar = if (isLunar && clock.showsDate) lunarDate(time.toLocalDate(), Locale.getDefault()) else null
        return ClockFrame(size.width, size.height, density, time, state.is24Hour, state.doze(),
            listOfNotNull(lunar?.month, lunar?.day), settings)
    }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize().material(alpha = alpha)) { drawIntoCanvas { clock.draw(it.nativeCanvas, frame()) } }
        if (clock.hasHands) Canvas(Modifier.fillMaxSize().material(Material.Bright, alpha = alpha)) {
            drawIntoCanvas { clock.drawHands(it.nativeCanvas, frame()) }
        }
        if (clock.hasSecondary) Canvas(Modifier.fillMaxSize().material(Material.Secondary, alpha = alpha)) {
            drawIntoCanvas { clock.drawSecondary(it.nativeCanvas, frame()) }
        }
    }
}

@Composable
fun BoxScope.ClockPart(f: LockscreenFrame, state: LockscreenState) {
    val date = if (f.hasDate) null else dateText(state) // for TalkBack
    val settings = remember(state.config.clockOptions) { state.config.clockSettings }
    ClockView(state.clocks.byId(state.config.clock), state.clock, settings, state.config.lunar,
        Modifier.align(Alignment.TopCenter).offset(y = f.clockTop).padding(horizontal = f.side).fillMaxWidth().height(f.clockHeight)
            .semantics { if (date != null) contentDescription = date })
}
