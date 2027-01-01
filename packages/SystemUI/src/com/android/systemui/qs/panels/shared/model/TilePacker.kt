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

package com.android.systemui.qs.panels.shared.model

import com.android.systemui.qs.pipeline.shared.TileSpec

/** The tiles that are sliders. They are as wide as a small tile, higher, and have no other size. */
object SliderTiles {
    val Brightness = TileSpec.create("brightness")
    val Volume = TileSpec.create("volume")
    const val ROWS = 2

    operator fun contains(spec: TileSpec) = spec == Brightness || spec == Volume
}

/** The [tile] in the size that its [spec] has. */
fun <T> sizedTile(
    tile: T,
    spec: TileSpec,
    largeTiles: Set<TileSpec>,
    largeSpan: Int,
): SizedTile<T> =
    when (spec) {
        in SliderTiles -> SizedTileImpl(tile, width = 1, height = SliderTiles.ROWS)
        in largeTiles -> SizedTileImpl(tile, width = largeSpan)
        else -> SizedTileImpl(tile, width = 1)
    }

/** The first cell of a tile. */
data class TilePosition(val row: Int, val column: Int)

/**
 * Puts tiles into a grid, each in the first place after the one before it that has room. If all of
 * them are one row high, these are the rows of [splitInRowsSequence].
 */
class TilePacker(private val columns: Int) {
    private val taken = ArrayList<BooleanArray>()
    private var next = TilePosition(0, 0)

    val rows: Int
        get() = taken.size

    /** Where a tile of this size would go now. */
    fun find(width: Int, height: Int): TilePosition {
        check(width in 1..columns)
        var (row, column) = next
        while (true) {
            if (column + width > columns) {
                row++
                column = 0
            } else if (isFree(row, column, width, height)) {
                return TilePosition(row, column)
            } else {
                column++
            }
        }
    }

    fun place(width: Int, height: Int): TilePosition =
        find(width, height).also {
            while (taken.size < it.row + height) taken += BooleanArray(columns)
            for (row in it.row until it.row + height) {
                taken[row].fill(true, it.column, it.column + width)
            }
            next = TilePosition(it.row, it.column + width)
        }

    /** The cells that no tile lies on. */
    fun gaps(): List<TilePosition> = buildList {
        taken.forEachIndexed { row, cells ->
            cells.forEachIndexed { column, isTaken -> if (!isTaken) add(TilePosition(row, column)) }
        }
    }

    private fun isFree(row: Int, column: Int, width: Int, height: Int): Boolean {
        for (r in row until minOf(row + height, taken.size)) {
            for (c in column until column + width) if (taken[r][c]) return false
        }
        return true
    }
}

/**
 * Splits the tiles into pages of so many [rows]. A tile that is cut off by the end starts the next
 * page.
 */
fun <T> splitInPages(tiles: List<SizedTile<T>>, columns: Int, rows: Int): List<List<SizedTile<T>>> {
    val pages = ArrayList<MutableList<SizedTile<T>>>()
    var packer = TilePacker(columns)
    for (tile in tiles) {
        val isFull = packer.find(tile.width, tile.height).row + tile.height > rows
        if (pages.isEmpty() || (isFull && pages.last().isNotEmpty())) {
            pages += ArrayList<SizedTile<T>>()
            packer = TilePacker(columns)
        }
        packer.place(tile.width, tile.height)
        pages.last() += tile
    }
    return pages
}
