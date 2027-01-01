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

package com.android.systemui.qs.panels.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.fastForEachIndexed
import androidx.compose.ui.util.fastMap
import com.android.systemui.qs.panels.shared.model.SizedTile
import com.android.systemui.qs.panels.shared.model.TilePacker
import com.android.systemui.qs.panels.shared.model.TilePosition
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The cells that a child of [TileGridLayout] lies on. [row] and [column] are read when it is
 * placed.
 */
@Immutable
class TileSlot(val width: Int, val height: Int, val row: () -> Float, val column: () -> Float) :
    ParentDataModifier {
    constructor(
        tile: SizedTile<*>,
        position: TilePosition,
    ) : this(tile.width, tile.height, { position.row.toFloat() }, { position.column.toFloat() })

    override fun Density.modifyParentData(parentData: Any?) = this@TileSlot
}

/** The slots of all [tiles], in their order, and how many rows they take. */
fun tileSlots(tiles: List<SizedTile<*>>, columns: Int): Pair<List<TileSlot>, Int> {
    val packer = TilePacker(columns)
    return tiles.fastMap { TileSlot(it, packer.place(it.width, it.height)) } to packer.rows
}

/** What a position in pixels may be off because of the calculation. */
private const val ROUNDING = .01f

/**
 * A grid of square cells, whose children say with a [TileSlot] where they are. The cells are not
 * higher than [maxCellHeight]; they are wider than high if there is more room than that.
 */
@Composable
fun TileGridLayout(
    columns: Int,
    rows: () -> Float,
    spacing: Dp,
    maxCellHeight: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = spacing.roundToPx()
        // From one cell to the next
        val stepX = (constraints.maxWidth + gap).toFloat() / columns
        val stepY = minOf(stepX, (maxCellHeight.roundToPx() + gap).toFloat())
        val placeables =
            measurables.fastMap {
                val slot = it.parentData as TileSlot
                // Rounded down, and the place up, so that no tile gets over the edge of the grid
                val width = (slot.width * stepX + ROUNDING).toInt() - gap
                val height = (slot.height * stepY + ROUNDING).toInt() - gap
                it.measure(Constraints.fixed(width.coerceAtLeast(0), height.coerceAtLeast(0)))
            }
        val height = ((rows() * stepY).roundToInt() - gap).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            placeables.fastForEachIndexed { i, placeable ->
                val slot = measurables[i].parentData as TileSlot
                placeable.placeRelative(
                    ceil(slot.column() * stepX - ROUNDING).toInt(),
                    ceil(slot.row() * stepY - ROUNDING).toInt(),
                )
            }
        }
    }
}
