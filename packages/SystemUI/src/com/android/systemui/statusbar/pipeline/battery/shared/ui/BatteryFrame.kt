/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.systemui.statusbar.pipeline.battery.shared.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.systemui.statusbar.pipeline.shared.ui.Corner
import com.android.systemui.statusbar.pipeline.shared.ui.smoothPolygon
import kotlin.math.min
import kotlin.math.roundToInt

/** Instead of reading from xml, we can define the battery here with a single Path */
object BatteryFrame {
    /** The body alone, for when an attribution stands where the cap would be */
    val bodyPathSpec: PathSpec = pathSpec(end = innerWidth) { it.body() }

    /** The body and the cap, in one piece */
    val batteryPathSpec: PathSpec = pathSpec(end = innerWidth + capWidth) { it.bodyAndCap() }

    private fun pathSpec(end: Float, path: (Grid) -> Path) =
        PathSpec(
            viewportWidth = (end + 2 * protectionPathWidth).dp,
            viewportHeight = (innerHeight + 2 * protectionPathWidth).dp,
            createPath = { scale -> path(Grid(scale)) },
        )

    /**
     * The edges in pixels, and on whole ones. A small corner looks rounder where the edges next to
     * it cover only a part of their pixels, so otherwise the corners at the two ends would look
     * different.
     */
    private class Grid(private val scale: Float) {
        val left = snap(protectionPathWidth)
        val right = snap(protectionPathWidth + innerWidth)
        val capRight = snap(protectionPathWidth + innerWidth + capWidth)
        val top = snap(protectionPathWidth)
        val bottom = snap(protectionPathWidth + innerHeight)
        private val capInset = snap((innerHeight - capHeight) / 2)
        val capTop = top + capInset
        val capBottom = bottom - capInset

        private fun snap(value: Float) = (value * scale).roundToInt().toFloat()

        fun body() =
            smoothPolygon(
                corner(left, top),
                corner(right, top),
                corner(right, bottom),
                corner(left, bottom),
            )

        /**
         * The cap is a piece of its own that reaches into the body. In one polygon with it, it
         * would leave the corners next to it less room than the other two have.
         */
        fun bodyAndCap() =
            body().apply {
                addPath(
                    smoothPolygon(
                        corner((left + right) / 2, capTop, 0f),
                        corner(capRight, capTop, capCornerRadius),
                        corner(capRight, capBottom, capCornerRadius),
                        corner((left + right) / 2, capBottom, 0f),
                    )
                )
            }

        private fun corner(x: Float, y: Float, radius: Float = cornerRadius) =
            Corner(Offset(x, y), radius * scale)
    }

    /** The width of the drawable that is usable for inside elements */
    const val innerWidth = 19.8f

    /** The height of the drawable that is usable for inside elements */
    const val innerHeight = 13f

    /**
     * How much space is reserved on the top and bottom of the drawable for the protection path. If
     * the path is enabled, it will draw at 2x this width, since the line will be centered on the
     * body path
     */
    const val protectionPathWidth = 1f

    /** Corner radius for the battery body */
    const val cornerRadius = 3f

    const val capWidth = 2.8f
    private const val capHeight = 4.9f
    private const val capCornerRadius = 1f
}

/**
 * Encapsulates both the [Path] and its dimensions. Use [scaleTo] to determine the appropriate scale
 * factor (x and y) to fit the frame into its container
 *
 * @param createPath makes the path, in pixels, for the scale that it is drawn at
 */
class PathSpec(
    val viewportWidth: Dp,
    val viewportHeight: Dp,
    val createPath: (scale: Float) -> Path,
) {
    /** Return the appropriate scale to achieve FIT_CENTER-type scaling */
    fun scaleTo(w: Float, h: Float): Float {
        // FIT_CENTER for the path, this determines how much we need to scale up to fit the bounds
        // without skewing
        val xScale = w / viewportWidth.value
        val yScale = h / viewportHeight.value

        return min(xScale, yScale)
    }

    fun scaledSize(scale: Float): Size =
        Size(width = viewportWidth.value * scale, height = viewportHeight.value * scale)
}
