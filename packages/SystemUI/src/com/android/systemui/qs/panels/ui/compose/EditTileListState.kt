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

package com.android.systemui.qs.panels.ui.compose

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.geometry.Offset
import com.android.systemui.qs.panels.shared.model.SizedTile
import com.android.systemui.qs.panels.shared.model.SliderTiles
import com.android.systemui.qs.panels.shared.model.TilePacker
import com.android.systemui.qs.panels.shared.model.sizedTile
import com.android.systemui.qs.panels.ui.compose.selection.PlacementEvent
import com.android.systemui.qs.panels.ui.model.GridCell
import com.android.systemui.qs.panels.ui.model.TileGridCell
import com.android.systemui.qs.panels.ui.model.toGridCells
import com.android.systemui.qs.panels.ui.viewmodel.EditModeHapticsViewModel
import com.android.systemui.qs.panels.ui.viewmodel.EditTileViewModel
import com.android.systemui.qs.pipeline.shared.TileSpec

/**
 * Holds the state for the tiles to display and builds a grid using their sizes and the available
 * columns.
 */
class EditTileListState(
    initialTiles: List<EditTileViewModel>,
    initialLargeTiles: Set<TileSpec>,
    val columns: Int,
    val largeTilesSpan: Int,
    private val hapticsViewModel: EditModeHapticsViewModel?,
) : DragAndDropState {
    override var draggedCell by mutableStateOf<SizedTile<EditTileViewModel>?>(null)
        private set

    override var draggedPosition by mutableStateOf(Offset.Unspecified)
        private set

    override var dragType by mutableStateOf<DragType?>(null)
        private set

    // A dragged cell can be removed if it was added in the drag movement OR if it's marked as
    // removable
    override val isDraggedCellRemovable: Boolean
        get() = dragType == DragType.Add || draggedCell?.tile?.isRemovable ?: false

    override val dragInProgress: Boolean
        get() = draggedCell != null

    private val _tiles: SnapshotStateList<GridCell> =
        initialTiles.toGridCells(initialLargeTiles).toMutableStateList()
    val tiles: List<GridCell> = _tiles

    var largeTilesSpecs: Set<TileSpec> = initialLargeTiles
        private set

    val tilesCount: Int by derivedStateOf { tiles.count { it is TileGridCell } }

    /** Update the grid with this new list of tiles and new set of large tileSpecs. */
    fun updateTiles(tiles: List<EditTileViewModel>, largeTiles: Set<TileSpec>) {
        largeTilesSpecs = largeTiles
        tiles.toGridCells(largeTiles).let {
            _tiles.apply {
                clear()
                addAll(it)
            }
        }
    }

    fun tileSpecs(): List<TileSpec> {
        return _tiles.filterIsInstance<TileGridCell>().map { it.tile.tileSpec }
    }

    /**
     * Finds the closest tile to the given tileSpec.
     *
     * If the given tileSpec is found in the list of tileSpecs, this function returns the next tile
     * in the list. If the given tileSpec is the last tile in the list, this function returns the
     * previous tile in the list. If the given tileSpec is not found in the list of tileSpecs, this
     * function returns null.
     *
     * @param tileSpec The tileSpec to find the closest tile to.
     * @return The closest tile to the given tileSpec, or null if the given tileSpec is not found.
     */
    fun findNeighboringTile(tileSpec: TileSpec): TileSpec? {
        val specs = tileSpecs()
        return when (val index = specs.indexOf(tileSpec)) {
            -1 -> null
            specs.size - 1 -> { // Last element
                if (specs.size > 1) {
                    specs[index - 1]
                } else {
                    null
                }
            }
            else -> specs[index + 1] // Return next element
        }
    }

    private fun indexOf(tileSpec: TileSpec): Int {
        return _tiles.indexOfFirst { it is TileGridCell && it.tile.tileSpec == tileSpec }
    }

    /** Resize the tile corresponding to the [TileSpec] to [toIcon] */
    fun resizeTile(tileSpec: TileSpec, toIcon: Boolean) {
        val fromIndex = indexOf(tileSpec)
        if (fromIndex != INVALID_INDEX) {
            val cell = _tiles[fromIndex] as TileGridCell

            if (cell.isIcon == toIcon || tileSpec in SliderTiles) return

            hapticsViewModel?.onResize()
            _tiles[fromIndex] = cell.copy(width = if (toIcon) 1 else largeTilesSpan)
            regenerateGrid()
        }
    }

    override fun isMoving(tileSpec: TileSpec): Boolean {
        return draggedCell?.let { it.tile.tileSpec == tileSpec } ?: false
    }

    override fun onStarted(cell: SizedTile<EditTileViewModel>, dragType: DragType) {
        hapticsViewModel?.onLongPress()
        draggedCell = cell
        this.dragType = dragType
    }

    /**
     * Of all the places in the order of the other tiles, take the one that brings the dragged tile
     * nearest to the finger. This depends on nothing but the finger and the other tiles, so that
     * the tiles cannot jump back and forth while it rests.
     */
    override fun onTargeting(column: Float, row: Float) {
        val dragged = draggedCell ?: return
        val spec = dragged.tile.tileSpec
        val all = _tiles.filterIsInstance<TileGridCell>()
        val others = all.filter { it.tile.tileSpec != spec }

        val packer = TilePacker(columns)
        var target = 0
        var nearest = Float.MAX_VALUE
        for (index in 0..others.size) {
            val position = packer.find(dragged.width, dragged.height)
            val x = position.column + dragged.width / 2f - column
            val y = position.row + dragged.height / 2f - row
            val distance = x * x + y * y
            if (distance < nearest) {
                nearest = distance
                target = index
            }
            others.getOrNull(index)?.let { packer.place(it.width, it.height) }
        }
        if (all.getOrNull(target)?.tile?.tileSpec == spec) return

        hapticsViewModel?.onReorder()
        // The place of the dragged tile is assigned with those of all others
        val tiles = others.toMutableList<SizedTile<EditTileViewModel>>()
        tiles.add(target, dragged)
        setTiles(tiles)
    }

    override fun onMoved(offset: Offset) {
        draggedPosition = offset
    }

    override fun movedOutOfBounds() {
        val draggedTile = draggedCell ?: return

        _tiles.removeIf { cell ->
            cell is TileGridCell && cell.tile.tileSpec == draggedTile.tile.tileSpec
        }
        draggedPosition = Offset.Unspecified

        // Regenerate spacers without the dragged tile
        regenerateGrid()
    }

    override fun onDrop() {
        draggedCell = null
        draggedPosition = Offset.Unspecified
        dragType = null

        // Remove the spacers
        regenerateGrid()
    }

    /**
     * Return the appropriate index to move the tile to for the placement [event]
     *
     * The grid includes spacers. As a result, indexes from the grid need to be translated to the
     * corresponding index from [currentTileSpecs].
     */
    fun targetIndexForPlacement(event: PlacementEvent): Int {
        val currentTileSpecs = tileSpecs()
        return when (event) {
            is PlacementEvent.PlaceToTileSpec -> {
                currentTileSpecs.indexOf(event.targetSpec)
            }
            is PlacementEvent.PlaceToIndex -> {
                if (event.targetIndex >= _tiles.size) {
                    currentTileSpecs.size
                } else if (event.targetIndex <= 0) {
                    0
                } else {
                    // The index may point to a spacer, so first find the first tile located
                    // after index, then use its position as a target
                    val targetTile =
                        _tiles.subList(event.targetIndex, _tiles.size).firstOrNull {
                            it is TileGridCell
                        } as? TileGridCell

                    if (targetTile == null) {
                        currentTileSpecs.size
                    } else {
                        val targetIndex = currentTileSpecs.indexOf(targetTile.tile.tileSpec)
                        val fromIndex = currentTileSpecs.indexOf(event.movingSpec)
                        if (fromIndex < targetIndex) targetIndex - 1 else targetIndex
                    }
                }
            }
        }
    }

    private fun List<EditTileViewModel>.toGridCells(largeTiles: Set<TileSpec>): List<GridCell> {
        return map { sizedTile(it, it.tileSpec, largeTiles, largeTilesSpan) }.toGridCells(columns)
    }

    /** Regenerate the list of [GridCell] with their new potential rows */
    private fun regenerateGrid() = setTiles(_tiles.filterIsInstance<TileGridCell>())

    private fun setTiles(tiles: List<SizedTile<EditTileViewModel>>) {
        tiles.toGridCells(columns).let {
            _tiles.clear()
            _tiles.addAll(it)
        }
    }

    companion object {
        const val INVALID_INDEX = -1
    }
}
