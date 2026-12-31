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

package com.android.systemui.statusbar.pipeline.shared.ui.composable

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.android.systemui.statusbar.pipeline.mobile.domain.model.SignalIconModel
import com.android.systemui.statusbar.pipeline.shared.ui.Corner
import com.android.systemui.statusbar.pipeline.shared.ui.mask
import com.android.systemui.statusbar.pipeline.shared.ui.smoothPolygon
import kotlin.math.hypot
import kotlin.math.roundToInt

// One SIM: only the wedge. Two SIMs: the wedge is the active one, the line below it is the other
// one.
// Both have the same size, or the other icons would move when a SIM comes or goes.
private val Width = 15.5.sp
private val Height = 13.3.sp
private val LineHeight = 2.sp
private val LineGap = 1.9.sp

// The start of the wedge is low and narrow, so after another icon the space looks wider than it is.
// With something in the corner on one of its sides it does not, or the wedge looks out of place.
private val StartOverlap = 1.6.sp
private val CrowdedStartOverlap = 0.8.sp

// From the signal to the R of roaming, and how far the R reaches into the space after the icon. So
// the R does not stick to the signal with all the space on its other side.
internal val RoamingSpacing = 3.sp
internal val RoamingEndOverlap = 1.sp

private val WedgeCorner = 1.sp
private const val InactiveAlpha = .3f

private val MarkWidth = 1.5.sp
private val MarkBarHeight = 3.5.sp
private val MarkSpacing = 0.9.sp
private val MarkGap = 0.9.sp

/**
 * The mobile signal as a wedge that fills from the start, over a line for the [secondary] SIM.
 *
 * @param isFirst true if nothing of the same icon stands before it, such as the network type. Then
 *   it reaches a little into the space before the icon.
 * @param isCrowded true if the R of roaming follows, or if the icon before it has something in its
 *   lower corner, such as the version of Wi-Fi. Then it reaches less into that space.
 */
@Composable
fun SignalShape(
    primary: SignalIconModel.CellularTypeIconModel,
    secondary: SignalIconModel.CellularTypeIconModel?,
    color: Color,
    isFirst: Boolean,
    isCrowded: Boolean,
    modifier: Modifier = Modifier,
) {
    val dual = secondary != null
    val size = with(LocalDensity.current) { DpSize(Width.toDp(), Height.toDp()) }
    Spacer(
        modifier
            .overlapStart(
                when {
                    !isFirst -> 0.sp
                    isCrowded -> CrowdedStartOverlap
                    else -> StartOverlap
                }
            )
            .size(size)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                // On whole pixels, or the edges look blurred
                val line = LineHeight.toPx().roundToInt().toFloat()
                val gap = LineGap.toPx().roundToInt().toFloat()
                val height = this.size.height - if (dual) line + gap else 0f
                val wedge =
                    mask(
                        wedge(Rect(Offset.Zero, Size(this.size.width, height)), WedgeCorner.toPx())
                    )
                onDrawBehind {
                    scale(if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, 1f) {
                        filled(primary, color) {
                            drawImage(wedge, colorFilter = ColorFilter.tint(it))
                        }
                        secondary?.let {
                            filled(it, color) { c ->
                                drawRoundRect(
                                    c,
                                    Offset(0f, this.size.height - line),
                                    Size(this.size.width, line),
                                    CornerRadius(line / 2),
                                )
                            }
                        }
                        if (primary.showExclamationMark) exclamationMark(color)
                    }
                }
            }
    )
}

private fun Modifier.overlapStart(overlap: TextUnit) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val px = overlap.roundToPx()
    layout((placeable.width - px).coerceAtLeast(0), placeable.height) {
        placeable.placeRelative(-px, 0)
    }
}

internal fun Modifier.overlapEnd(overlap: TextUnit) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout((placeable.width - overlap.roundToPx()).coerceAtLeast(0), placeable.height) {
        placeable.placeRelative(0, 0)
    }
}

/** Draws in the active colour up to where the level reaches, the rest in the inactive one. */
private fun DrawScope.filled(
    model: SignalIconModel.CellularTypeIconModel,
    color: Color,
    draw: DrawScope.(Color) -> Unit,
) {
    val levels = model.numberOfLevels - 1
    // On a whole pixel, or a gap shows between the two
    val end = (size.width * model.level.coerceIn(0, levels) / levels).roundToInt().toFloat()
    clipRect(left = end) { draw(color.copy(alpha = color.alpha * InactiveAlpha)) }
    clipRect(right = end) { draw(color) }
}

/**
 * At the bottom end, as in the Wi-Fi icon, and of the same size. Only a narrow edge around the mark
 * is cut out, the wedge goes on above it.
 */
private fun DrawScope.exclamationMark(color: Color) {
    val bottom = size.height
    val width = MarkWidth.toPx()
    val bar = MarkBarHeight.toPx()
    val left = size.width - width
    val top = bottom - width - MarkSpacing.toPx() - bar
    val gap = MarkGap.toPx()
    drawRoundRect(
        Color.Black,
        Offset(left - gap, top - gap),
        Size(width + 2 * gap, size.height),
        CornerRadius(width / 2 + gap),
        blendMode = BlendMode.Clear,
    )
    drawRoundRect(color, Offset(left, top), Size(width, bar), CornerRadius(width / 2))
    drawCircle(color, width / 2, Offset(left + width / 2, bottom - width / 2))
}

/** A right triangle, high at the end, that fills [bounds] with its rounded corners. */
private fun wedge(bounds: Rect, r: Float): Path {
    // The point of the triangle is cut off by its corner, so the triangle itself is longer
    val b = bounds.deflate(r)
    val length = hypot(b.width, b.height)
    val out =
        Offset(-b.height, -b.width) / length * r // from the centres of the corners to the slope
    val slope = b.height / b.width
    val x = b.left + out.x
    val y = b.bottom + out.y
    return smoothPolygon(
        Corner(Offset(x - (bounds.bottom - y) / slope, bounds.bottom), r),
        Corner(Offset(bounds.right, y - (bounds.right - x) * slope), r),
        Corner(Offset(bounds.right, bounds.bottom), r),
    )
}
