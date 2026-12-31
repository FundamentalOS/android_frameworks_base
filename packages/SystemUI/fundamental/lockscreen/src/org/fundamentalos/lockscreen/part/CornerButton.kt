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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import org.fundamentalos.lockscreen.CornerButton
import org.fundamentalos.lockscreen.R
import org.fundamentalos.lockscreen.clock.ClockState
import org.fundamentalos.lockscreen.layout.LockscreenFrame
import org.fundamentalos.ui.component.RoundFace
import org.fundamentalos.ui.material.Material

/** One of the corner buttons, without what it does: see [cornerButton]. */
@Composable
fun CornerButtonFace(button: CornerButton?, modifier: Modifier = Modifier) {
    val icon = if (button?.symbol == null) button?.icon else null
    val picture = remember(icon) { icon?.takeUnless { it.isSymbol() } }
    if (picture == null) RoundFace(if (button == null) R.drawable.ic_fundamental_plus else button.symbol, modifier, button?.icon, surface = Material.SurfaceDim)
    else Box(modifier, Alignment.Center) {
        RoundFace(null, Modifier.fillMaxSize(), surface = Material.SurfaceDim)
        Canvas(Modifier.size(24.dp)) {
            picture.setTintList(null)
            picture.setBounds(0, 0, size.width.toInt(), size.height.toInt())
            drawIntoCanvas { picture.draw(it.nativeCanvas) }
        }
    }
}

/** Where the button of that corner goes; it is gone halfway to the always-on display. */
fun Modifier.cornerButton(f: LockscreenFrame, start: Boolean, clock: ClockState) =
    offset(x = if (start) f.shortcutInset else f.width - f.shortcutInset - f.shortcut, y = f.shortcutY - f.shortcut / 2).size(f.shortcut)
        .graphicsLayer { alpha = (1 - 2 * clock.doze()).coerceAtLeast(0f) }
