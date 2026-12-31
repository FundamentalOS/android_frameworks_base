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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.fundamentalos.ui.component.Rolling
import org.fundamentalos.ui.foundation.PillShape
import org.fundamentalos.ui.foundation.textStyle
import org.fundamentalos.ui.material.LocalBackdrop
import org.fundamentalos.ui.material.Material
import org.fundamentalos.ui.material.material
import org.fundamentalos.ui.material.surface

/** What the line between the corner buttons says. */
@Immutable
data class StatusText(
    val text: String,
    /** Only where the colour means something, such as a warning; null: the material. */
    val color: Color? = null,
    /** Drawn as something to tap on. What a tap does is up to the caller. */
    val button: Boolean = false,
)

val STATUS_HEIGHT = 56.dp
private const val SIZE = 15.5f
/** With larger text than this, two lines would be higher than the space there is. */
private const val MAX_FONT_SCALE = 1.35f

/** One message at a time, in the middle and on two lines at most; a longer one gets smaller first. */
@Composable
fun StatusLine(status: StatusText?, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val limited = remember(density) { Density(density.density, density.fontScale.coerceAtMost(MAX_FONT_SCALE)) }
    val backdrop = LocalBackdrop.current
    CompositionLocalProvider(LocalDensity provides limited) {
        Box(modifier, Alignment.Center) {
            Rolling(status) {
                val look = when {
                    it.button -> Modifier.surface(PillShape, Material.SurfaceDim).padding(horizontal = 16.dp, vertical = 8.dp)
                    it.color != null -> Modifier.graphicsLayer { alpha = 1 - .3f * backdrop.doze() }
                    else -> Modifier.material()
                }
                val color = if (it.button) Material.SurfaceDim.ink else it.color ?: Color.White
                // While it fades it is cut off at its bounds, and a letter may reach a little out of them.
                BasicText(it.text, Modifier.padding(horizontal = 4.dp, vertical = 2.dp).then(look),
                    textStyle(SIZE, color = color).copy(textAlign = TextAlign.Center, lineBreak = LineBreak.Heading),
                    overflow = TextOverflow.Ellipsis, maxLines = 2,
                    autoSize = TextAutoSize.StepBased(12.sp, SIZE.sp, .5.sp))
            }
        }
    }
}
