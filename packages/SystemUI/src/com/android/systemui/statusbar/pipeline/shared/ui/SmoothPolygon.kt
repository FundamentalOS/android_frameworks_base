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

package com.android.systemui.statusbar.pipeline.shared.ui

import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.IntSize
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath

/** How much of a corner goes gradually from the edge to the arc. */
private const val Smoothing = 0.6f

class Corner(val at: Offset, val radius: Float)

/** A polygon with continuous corners. The [corners] go clockwise. */
fun smoothPolygon(vararg corners: Corner): Path =
    RoundedPolygon(
            vertices = corners.flatMap { listOf(it.at.x, it.at.y) }.toFloatArray(),
            perVertexRounding = corners.map { CornerRounding(it.radius, Smoothing) },
        )
        .toPath()
        .asComposePath()

/**
 * The [path], drawn once in software, to be tinted. The GPU takes only a few samples of each pixel,
 * and not the same ones at the left and at the right, which shows in corners of 2 or 3 pixels. So
 * this starts at 8 times the size and takes the average of 2 x 2 pixels 3 times.
 */
fun CacheDrawScope.mask(path: Path): ImageBitmap {
    val width = size.width.toInt().coerceAtLeast(1)
    val height = size.height.toInt().coerceAtLeast(1)
    val paint = Paint().apply { filterQuality = FilterQuality.Low }
    var scale = 8
    var mask = ImageBitmap(width * scale, height * scale, ImageBitmapConfig.Alpha8)
    Canvas(mask).apply {
        scale(scale.toFloat(), scale.toFloat())
        drawPath(path, paint)
    }
    while (scale > 1) {
        scale /= 2
        val half = ImageBitmap(width * scale, height * scale, ImageBitmapConfig.Alpha8)
        Canvas(half).drawImageRect(mask, dstSize = IntSize(half.width, half.height), paint = paint)
        mask = half
    }
    return mask
}
