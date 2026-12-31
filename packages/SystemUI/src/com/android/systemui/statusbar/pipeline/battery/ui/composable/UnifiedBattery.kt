/*
 * Copyright (C) 2025 The Android Open Source Project
 * Copyright (C) 2026 FundamentalOS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.statusbar.pipeline.battery.ui.composable

import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onLayoutRectChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastFirst
import androidx.compose.ui.util.fastFirstOrNull
import com.android.systemui.common.ui.compose.load
import com.android.systemui.compose.modifiers.sysuiResTag
import com.android.systemui.statusbar.phone.domain.interactor.IsAreaDark
import com.android.systemui.statusbar.pipeline.battery.shared.BATTERY_FULL
import com.android.systemui.statusbar.pipeline.battery.shared.ui.BatteryColors
import com.android.systemui.statusbar.pipeline.battery.shared.ui.BatteryFrame
import com.android.systemui.statusbar.pipeline.battery.shared.ui.BatteryGlyph
import com.android.systemui.statusbar.pipeline.battery.shared.ui.PathSpec
import com.android.systemui.statusbar.pipeline.battery.ui.viewmodel.BatteryViewModel
import com.android.systemui.statusbar.pipeline.mobile.ui.compose.textIconTextStyle
import com.android.systemui.statusbar.pipeline.shared.ui.mask
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/** Calculate the right-edge of the clip for the fill-rect, based on a level of [0-BATTERY_FULL] */
private fun Int.scaledLevel(): Float {
    val endSide = BatteryFrame.innerWidth
    return ceil((toFloat() / BATTERY_FULL) * endSide)
}

/**
 * A battery icon that will optionally display the percentage inside. Battery state attributions are
 * layered on top with a cutout path around them for visibility.
 *
 * This icon is designed to be parameterized on the height. The only valid way to use it is by
 * explicitly setting `Modifier.height()`, and using `Modifier.wrapContentWidth()` together.
 *
 * The percentage can also stand after the battery. That text may be higher than the battery, and
 * does not count for the height.
 *
 * @param showProtection If true, the frame of the battery will draw a protection path using the
 *   attribution color. The protection path is [BatteryFrame.protectionPathWidth] wide.
 */
@Composable
fun UnifiedBattery(
    viewModel: BatteryViewModel,
    isDarkProvider: () -> IsAreaDark,
    modifier: Modifier = Modifier,
    showProtection: Boolean = false,
) {
    var bounds by remember { mutableStateOf(Rect()) }

    val colorProvider = {
        if (isDarkProvider().isDarkTheme(bounds)) {
            viewModel.colorProfile.dark
        } else {
            viewModel.colorProfile.light
        }
    }

    val percentSpacing = with(LocalDensity.current) { PercentSpacing.toDp() }
    Row(
        modifier =
            modifier.sysuiResTag(BatteryViewModel.TEST_TAG).onLayoutRectChanged {
                relativeLayoutBounds ->
                bounds =
                    with(relativeLayoutBounds.boundsInScreen) { Rect(left, top, right, bottom) }
            },
        horizontalArrangement = Arrangement.spacedBy(percentSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BatteryLayout(
            attribution = viewModel.attribution,
            levelProvider = { viewModel.level },
            isFullProvider = { viewModel.isFull },
            glyphsProvider = { viewModel.glyphList },
            colorsProvider = colorProvider,
            modifier = Modifier.fillMaxHeight(),
            contentDescription = viewModel.contentDescription.load() ?: "",
            showProtection = showProtection,
        )
        viewModel.percentAfter?.let {
            BasicText(
                text = it,
                // Read when it is drawn, because the bounds change in every frame of a drag
                color = { colorProvider().attribution },
                style = textIconTextStyle,
                maxLines = 1,
                softWrap = false,
                // The battery already has a content description with the percentage
                modifier = Modifier.wrapContentHeight(unbounded = true).clearAndSetSemantics {},
            )
        }
    }
}

@Composable
fun BatteryLayout(
    attribution: BatteryGlyph?,
    levelProvider: () -> Int?,
    isFullProvider: () -> Boolean,
    glyphsProvider: () -> List<BatteryGlyph>,
    colorsProvider: () -> BatteryColors,
    modifier: Modifier = Modifier,
    contentDescription: String = "",
    showProtection: Boolean = false,
) {
    Layout(
        content = {
            BatteryBody(
                pathSpec =
                    if (attribution == null) BatteryFrame.batteryPathSpec
                    else BatteryFrame.bodyPathSpec,
                levelProvider = levelProvider,
                glyphsProvider = glyphsProvider,
                isFullProvider = isFullProvider,
                colorsProvider = colorsProvider,
                modifier = Modifier.layoutId(BatteryMeasurePolicy.LayoutId.Frame),
                contentDescription = contentDescription,
                showProtection = showProtection,
            )
            if (attribution != null) {
                BatteryAttribution(
                    attr = attribution,
                    colorsProvider = colorsProvider,
                    modifier =
                        Modifier.layoutId(
                            BatteryMeasurePolicy.LayoutId.Attribution(wrapped = attribution)
                        ),
                )
            }
        },
        measurePolicy =
            BatteryMeasurePolicy(hasCap = attribution == null, showProtection = showProtection),
        // [Offscreen] Enables the BlendMode.Clear usage for the battery attribution
        modifier = modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    )
}

class BatteryMeasurePolicy(private val hasCap: Boolean, private val showProtection: Boolean) :
    MeasurePolicy {
    sealed class LayoutId {
        data object Frame : LayoutId()

        // We don't have to depend on the whole [BatteryGlyph] here, we just need to know the
        // size so we can scale and measure appropriately
        data class Attribution(val wrapped: BatteryGlyph) : LayoutId()
    }

    override fun MeasureScope.measure(
        measurables: List<Measurable>,
        constraints: Constraints,
    ): MeasureResult {
        val batteryFrame = measurables.fastFirst { it.layoutId == LayoutId.Frame }

        // We will scale the entire battery icon based on the given height
        val scale =
            constraints.maxHeight /
                (BatteryFrame.innerHeight + (2 * BatteryFrame.protectionPathWidth))
        val protectionPathScaled = (scale * BatteryFrame.protectionPathWidth).roundToInt()

        val pathSpec = if (hasCap) BatteryFrame.batteryPathSpec else BatteryFrame.bodyPathSpec
        val batterySize = pathSpec.scaledSize(scale)
        val batteryFramePlaceable =
            batteryFrame.measure(
                constraints =
                    constraints.copy(
                        minWidth = batterySize.width.roundToInt(),
                        maxWidth = batterySize.width.roundToInt(),
                        minHeight = batterySize.height.roundToInt(),
                        maxHeight = batterySize.height.roundToInt(),
                    )
            )

        val attr = measurables.fastFirstOrNull { it.layoutId is LayoutId.Attribution }
        val attrPlaceable = run {
            attr?.let {
                val ps = (it.layoutId as LayoutId.Attribution).wrapped
                val size = ps.scaledSize(scale)
                val w = size.width.roundToInt()
                val h = size.height.roundToInt()
                it.measure(
                    constraints =
                        constraints.copy(minWidth = w, maxWidth = w, minHeight = h, maxHeight = h)
                )
            }
        }

        var totalWidth: Int = batteryFramePlaceable.width
        if (attrPlaceable != null) {
            totalWidth += (attrPlaceable.width * (1 - attrOverlap)).roundToInt()
        }
        // End attributions can utilize [BatteryFrame.protectionPathWidth] for padding, so that can
        // be subtracted from the total width
        totalWidth -= protectionPathScaled
        // Before the battery it is only needed for the path itself. Otherwise the space before the
        // battery would be wider than the one between the other icons.
        val unusedStart = if (showProtection) 0 else protectionPathScaled
        totalWidth -= unusedStart

        val totalHeight = batterySize.height.roundToInt()
        return layout(totalWidth, totalHeight) {
            if (layoutDirection == LayoutDirection.Rtl) {
                val (offsetX, placeable) =
                    when {
                        // Attr overlaps the battery frame by a part of its own width
                        attrPlaceable != null ->
                            (attrPlaceable.width * (1 - attrOverlap)).roundToInt() to attrPlaceable

                        else -> 0 to null
                    }

                // Place the battery frame first so the layers are in the right order
                batteryFramePlaceable.place(offsetX - protectionPathScaled, 0)

                // Then place the attribution. In RTL, it always is left-aligned
                placeable?.apply {
                    placeCenteredVertically(
                        placeable = this,
                        containerHeight = batteryFramePlaceable.height,
                        xOffset = 0,
                    )
                }
            } else {
                batteryFramePlaceable.place(-unusedStart, 0)

                val (xOffset, placeable) =
                    when {
                        attrPlaceable != null ->
                            (batteryFramePlaceable.width - (attrOverlap * attrPlaceable.width))
                                .roundToInt() to attrPlaceable
                        else -> 0 to null
                    }

                placeable?.apply {
                    placeCenteredVertically(
                        placeable = this,
                        containerHeight = batteryFramePlaceable.height,
                        xOffset = xOffset - protectionPathScaled - unusedStart,
                    )
                }
            }
        }
    }

    private fun Placeable.PlacementScope.placeCenteredVertically(
        placeable: Placeable,
        containerHeight: Int,
        xOffset: Int,
    ) {
        placeable.place(x = xOffset, y = placeable.centerYOffset(containerHeight))
    }

    private fun Placeable.centerYOffset(outerHeight: Int) =
        ((outerHeight - height) / 2f).roundToInt()

    companion object {
        // The space around the attribution already reaches into the body, and must leave "100"
        // whole
        private const val attrOverlap = 0f
    }
}

/**
 * Draws just the round-rect piece of the battery frame. If [glyphsProvider] is non-empty, then this
 * composable also renders the glyphs centered in the frame.
 *
 * Always shows the fill amount, clipped to the given [levelProvider]
 */
@Composable
fun BatteryBody(
    pathSpec: PathSpec,
    levelProvider: () -> Int?,
    glyphsProvider: () -> List<BatteryGlyph>,
    isFullProvider: () -> Boolean,
    colorsProvider: () -> BatteryColors,
    modifier: Modifier = Modifier,
    contentDescription: String = "",
    showProtection: Boolean = false,
) {
    Spacer(
        modifier
            .semantics { this.contentDescription = contentDescription }
            .drawWithCache {
                val s = pathSpec.scaleTo(size.width, size.height)
                val path = pathSpec.createPath(s)
                val mask = mask(path)
                onDrawBehind {
                    val rtl = layoutDirection == LayoutDirection.Rtl

                    val level = levelProvider()
                    val colors = colorsProvider()
                    val glyphs = glyphsProvider()
                    val isFull = isFullProvider()
                    val frameColor =
                        getBatteryFrameColor(
                            isFull = isFull,
                            hasGlyphs = glyphs.isNotEmpty(),
                            colors = colors,
                        )

                    val totalGlyphWidth =
                        if (glyphs.isEmpty()) {
                            0f
                        } else {
                            glyphs.map { it.width }.sum() +
                                glyphs.zipWithNext { a, b -> a.spaceTo(b) }.sum()
                        }

                    // Where the fill ends. On a whole pixel, or a gap shows before the background.
                    val end =
                        if (isFull) {
                            size.width
                        } else {
                            val filled = level?.scaledLevel() ?: 0f
                            ((BatteryFrame.protectionPathWidth + filled) * s).roundToInt().toFloat()
                        }

                    scale(scaleX = if (rtl) -1f else 1f, scaleY = 1f) {
                        // 1. If we need the protection path, draw that first as a stroke
                        if (showProtection && colors.needsProtection()) {
                            drawPath(
                                path = path,
                                color = colors.attribution,
                                style = Stroke(width = BatteryFrame.protectionPathWidth * 2 * s),
                            )
                            drawPath(path, Color.Black, blendMode = BlendMode.Clear)
                        }
                        // 2. Draw the fill up to the level and the background after it. One over
                        // the other would draw the edge twice, and the corners at the start would
                        // look sharper.
                        clipRect(right = end) {
                            drawImage(mask, colorFilter = ColorFilter.tint(colors.fill))
                        }
                        clipRect(left = end) {
                            drawImage(
                                mask,
                                colorFilter =
                                    ColorFilter.tint(
                                        if (glyphs.isNotEmpty())
                                            colors.attribution.copy(alpha = .3f)
                                        else frameColor
                                    ),
                            )
                        }
                    }

                    // Next: draw the glyphs, in the middle of the body. "100" has to be smaller.
                    val glyphScale =
                        s * min(1f, (BatteryFrame.innerWidth - 2 * GLYPH_MARGIN) / totalGlyphWidth)
                    val body = BatteryFrame.bodyPathSpec.scaledSize(s)
                    // In RTL the cap is on the left
                    val bodyStart = if (rtl) size.width - body.width else 0f
                    fun DrawScope.drawGlyphs(color: Color, blendMode: BlendMode) {
                        translate(
                            left = bodyStart + (body.width - totalGlyphWidth * glyphScale) / 2,
                            top = body.height / 2,
                        ) {
                            scale(glyphScale, pivot = Offset.Zero) {
                                var horizontalOffset = 0f
                                glyphs.forEachIndexed { i, glyph ->
                                    translate(left = horizontalOffset, top = -glyph.height / 2) {
                                        drawPath(glyph.path, color, blendMode = blendMode)
                                    }
                                    val space =
                                        glyphs.getOrNull(i + 1)?.let { glyph.spaceTo(it) } ?: 0f
                                    horizontalOffset += glyph.width + space
                                }
                            }
                        }
                    }
                    // Cut out of the fill, and in the colour of the other icons on the background
                    val fillStart = if (rtl) size.width - end else 0f
                    val fillEnd = if (rtl) size.width else end
                    clipRect(left = fillStart, right = fillEnd) {
                        drawGlyphs(Color.Black, BlendMode.Clear)
                    }
                    clipRect(
                        left = if (rtl) 0f else fillEnd,
                        right = if (rtl) fillStart else size.width,
                    ) {
                        drawGlyphs(colors.attribution, BlendMode.Src)
                    }
                }
            }
    )
}

/** The space between the battery and the percentage after it */
private val PercentSpacing = 3.sp

/** The least space between the glyphs and the ends of the body */
private const val GLYPH_MARGIN = 1.4f

@Composable
fun BatteryAttribution(
    attr: BatteryGlyph,
    colorsProvider: () -> BatteryColors,
    modifier: Modifier = Modifier,
) {
    val stroke = remember { Stroke(width = 2f) }
    // Do not RTL the attribution, because they are text-like. '?' shouldn't be flipped, for example
    Canvas(modifier = modifier) {
        val s = attr.scaleTo(size.width, size.height)
        val colors = colorsProvider()
        scale(s, pivot = Offset.Zero) {
            drawPath(
                path = attr.path,
                color = Color.Black,
                style = stroke,
                blendMode = BlendMode.Clear,
            )
            drawPath(attr.path, color = colors.attribution)
        }
    }
}

/** Determines the correct color for the battery frame (body and cap) based on its state. */
private fun getBatteryFrameColor(
    isFull: Boolean,
    hasGlyphs: Boolean,
    colors: BatteryColors,
): Color {
    return when {
        isFull -> colors.fill
        hasGlyphs -> colors.backgroundWithGlyph
        else -> colors.backgroundOnly
    }
}

private fun BatteryColors.needsProtection(): Boolean {
    return when (this) {
        // Only the default color doesn't need protection, all other colors need it.
        is BatteryColors.DarkTheme.Default,
        BatteryColors.LightTheme.Default -> false
        else -> true
    }
}
