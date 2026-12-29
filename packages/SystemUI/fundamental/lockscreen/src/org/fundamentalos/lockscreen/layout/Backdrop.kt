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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import org.fundamentalos.lockscreen.LockscreenState
import org.fundamentalos.ui.material.Backdrop
import org.fundamentalos.ui.material.BackdropState

/** What the material needs to know. The caller sets [BackdropState.coordinates] to the element the wallpaper fills. */
@Composable
fun rememberBackdropState(backdrop: Backdrop?, state: LockscreenState, dozeWallpaper: Boolean): BackdropState {
    val color = state.config.color
    return remember(backdrop) { BackdropState(backdrop) }.also {
        it.doze = state.clock.doze
        it.dozeWallpaper = dozeWallpaper
        it.dozeTint = color?.let(::Color)
        it.tint = remember(color, backdrop) {
            val readable = derivedStateOf { color?.let { c -> backdrop?.readable(Color(c)) ?: Color(c) } }
            readable::value
        }
    }
}

/** The black over the top of the wallpaper, on which the clock is easier to read. */
fun Modifier.topShade(backdrop: Backdrop, alpha: () -> Float) = drawBehind {
    drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = backdrop.dim), Backdrop.DIM_END to Color.Transparent), alpha = alpha())
}
