/*
 * Copyright (C) 2027 FundamentalOS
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

package com.android.systemui.qs.panels.ui.compose.infinitegrid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.android.compose.animation.TransitionShape
import com.android.compose.animation.scene.ElementScope
import com.android.compose.animation.scene.SharedValueType
import com.android.compose.animation.scene.ValueKey
import com.android.systemui.qs.panels.shared.model.SizedTile
import com.android.systemui.res.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.fundamentalos.ui.foundation.continuous

object TileStyle {
    val SmallRadius: Dp
        @Composable
        @ReadOnlyComposable
        get() = dimensionResource(R.dimen.qs_small_tile_corner_radius)

    val LargeRadius: Dp
        @Composable
        @ReadOnlyComposable
        get() = dimensionResource(R.dimen.qs_large_tile_corner_radius)
}

/** The radii of the corners of a tile. */
@Immutable
data class TileCorners(val topStart: Dp, val topEnd: Dp, val bottomEnd: Dp, val bottomStart: Dp) {
    constructor(radius: Dp) : this(radius, radius, radius, radius)

    inline fun map(change: (Dp) -> Dp) =
        TileCorners(change(topStart), change(topEnd), change(bottomEnd), change(bottomStart))

    inline fun with(other: TileCorners, combine: (Dp, Dp) -> Dp) =
        TileCorners(
            combine(topStart, other.topStart),
            combine(topEnd, other.topEnd),
            combine(bottomEnd, other.bottomEnd),
            combine(bottomStart, other.bottomStart),
        )

    fun toShape(): Shape = continuous(topStart, topEnd, bottomEnd, bottomStart)
}

fun lerp(start: TileCorners, stop: TileCorners, fraction: Float): TileCorners =
    start.with(stop) { a, b -> lerp(a, b, fraction) }

/**
 * The corners of a tile with this place in a grid. All tiles together have large corners, like a
 * large tile. So a small tile has one as well where it is in a corner of the grid.
 */
@Composable
@ReadOnlyComposable
fun tileCorners(tile: SizedTile<*>, row: Int, column: Int, rows: Int, columns: Int): TileCorners {
    val large = TileStyle.LargeRadius
    if (tile.width > 1 || tile.height > 1) return TileCorners(large)
    val small = TileStyle.SmallRadius
    val isTop = row == 0
    val isBottom = row == rows - 1
    val isStart = column == 0
    val isEnd = column == columns - 1
    return TileCorners(
        topStart = if (isTop && isStart) large else small,
        topEnd = if (isTop && isEnd) large else small,
        bottomEnd = if (isBottom && isEnd) large else small,
        bottomStart = if (isBottom && isStart) large else small,
    )
}

/** Changes the corners of a tile along with a transition to a scene where its place is another. */
@Composable
fun ElementScope<*>.animateElementTileCorners(corners: TileCorners): State<TileCorners> =
    animateElementValueAsState(corners, TileCornersKey, SharedTileCorners, canOverflow = false)

private val TileCornersKey = ValueKey("TileCorners")

private object SharedTileCorners : SharedValueType<TileCorners, TileCorners> {
    override val unspecifiedValue = TileCorners(Dp.Unspecified)
    override val zeroDeltaValue = TileCorners(0.dp)

    override fun lerp(a: TileCorners, b: TileCorners, progress: Float) =
        com.android.systemui.qs.panels.ui.compose.infinitegrid.lerp(a, b, progress)

    override fun diff(a: TileCorners, b: TileCorners) = a.with(b) { x, y -> x - y }

    override fun addWeighted(a: TileCorners, b: TileCorners, bWeight: Float) =
        a.with(b) { x, y -> x + y * bWeight }
}

/** Changes the corners of a tile when it is moved. */
@Composable
fun animateTileCornersAsState(corners: TileCorners): State<TileCorners> =
    animateValueAsState(corners, TileCornersToVector, label = "QSTileCorners")

private val TileCornersToVector =
    TwoWayConverter<TileCorners, AnimationVector4D>(
        {
            AnimationVector4D(
                it.topStart.value,
                it.topEnd.value,
                it.bottomEnd.value,
                it.bottomStart.value,
            )
        },
        { TileCorners(it.v1.dp, it.v2.dp, it.v3.dp, it.v4.dp) },
    )

/** From these [corners] to a circle, as far as [roundness] says. */
class TileShape(private val corners: () -> TileCorners, private val roundness: () -> Float) :
    TransitionShape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        if (roundness() >= 1f) return CircleShape.createOutline(size, layoutDirection, density)
        return currentCorners(size, density).toShape().createOutline(size, layoutDirection, density)
    }

    override fun createTransitionOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        with(currentCorners(size, density)) {
            RoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart)
                .createOutline(size, layoutDirection, density)
        }

    private fun currentCorners(size: Size, density: Density): TileCorners {
        val half = with(density) { (size.minDimension / 2).toDp() }
        return lerp(corners(), TileCorners(half), roundness().coerceIn(0f, 1f))
    }
}

/**
 * Fills the [shape] but for the circle at the start, as large as [inset] leaves it. The shape is
 * drawn and not clipped with: the GPU needs a mask to clip with anything but ordinary round
 * corners.
 */
fun Modifier.backgroundAroundCircle(shape: Shape, inset: Dp, color: () -> Color): Modifier =
    drawWithCache {
        val edge = inset.toPx()
        val diameter = size.height - 2 * edge
        val left =
            if (layoutDirection == LayoutDirection.Ltr) edge else size.width - edge - diameter
        val path =
            Path().apply {
                fillType = PathFillType.EvenOdd
                addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
                addOval(Rect(left, edge, left + diameter, edge + diameter))
            }
        onDrawBehind { drawPath(path, color()) }
    }

/** Grows a little under the finger. A short tap gets to the full size as well. */
@Composable
fun Modifier.growOnPress(source: InteractionSource): Modifier {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(source) {
        var change: Job? = null
        source.interactions.collect {
            when (it) {
                is PressInteraction.Press -> {
                    change?.cancel()
                    change = launch {
                        scale.animateTo(PRESSED, tween(110, easing = FastOutSlowInEasing))
                    }
                }
                is PressInteraction.Release,
                is PressInteraction.Cancel -> {
                    val grow = change
                    change = launch {
                        grow?.join()
                        scale.animateTo(1f, spring(.45f, 420f))
                    }
                }
            }
        }
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

private const val PRESSED = 1.05f
