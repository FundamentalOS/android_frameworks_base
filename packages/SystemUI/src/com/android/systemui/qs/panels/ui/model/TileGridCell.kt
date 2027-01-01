/*
 * Copyright (C) 2024 The Android Open Source Project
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

package com.android.systemui.qs.panels.ui.model

import androidx.compose.runtime.Immutable
import com.android.systemui.qs.panels.shared.model.SizedTile
import com.android.systemui.qs.panels.shared.model.TilePacker
import com.android.systemui.qs.panels.ui.viewmodel.EditTileViewModel
import com.android.systemui.qs.shared.model.CategoryAndName

/** Represents an item from a grid associated with its first cell */
sealed interface GridCell {
    val row: Int
    val column: Int
}

/**
 * Represents a [EditTileViewModel] from a grid associated with a tile format and the row and column
 * it's positioned at
 */
@Immutable
data class TileGridCell(
    override val tile: EditTileViewModel,
    override val row: Int,
    override val width: Int,
    override val column: Int,
    override val height: Int = 1,
) : GridCell, SizedTile<EditTileViewModel>, CategoryAndName by tile {
    constructor(
        sizedTile: SizedTile<EditTileViewModel>,
        row: Int,
        column: Int,
    ) : this(
        tile = sizedTile.tile,
        row = row,
        column = column,
        width = sizedTile.width,
        height = sizedTile.height,
    )
}

/** Represents an empty space used to fill incomplete rows. Will always display as a 1x1 tile */
@Immutable data class SpacerGridCell(override val row: Int, override val column: Int) : GridCell

/**
 * Generates a list of [GridCell] from a list of [SizedTile]
 *
 * Places the tiles in their order, as [TilePacker] does, and fills each hole with a
 * [SpacerGridCell]. The cells are in the order of reading.
 */
fun List<SizedTile<EditTileViewModel>>.toGridCells(columns: Int): List<GridCell> {
    val packer = TilePacker(columns)
    val tiles = map {
        val position = packer.place(it.width, it.height)
        TileGridCell(it, position.row, position.column)
    }
    return (tiles + packer.gaps().map { SpacerGridCell(it.row, it.column) }).sortedWith(
        compareBy({ it.row }, { it.column })
    )
}
