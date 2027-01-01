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

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.fastForEachIndexed
import androidx.compose.ui.util.fastMap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ContentScope
import com.android.compose.animation.scene.content.state.TransitionState
import com.android.systemui.compose.modifiers.sysuiResTag
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.qs.composefragment.ui.GridAnchor
import com.android.systemui.qs.panels.shared.model.SliderTiles
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults
import com.android.systemui.qs.panels.ui.compose.infinitegrid.SliderTile
import com.android.systemui.qs.panels.ui.compose.infinitegrid.Tile
import com.android.systemui.qs.panels.ui.compose.infinitegrid.animateElementTileCorners
import com.android.systemui.qs.panels.ui.compose.infinitegrid.tileCorners
import com.android.systemui.qs.panels.ui.viewmodel.QuickQuickSettingsViewModel
import com.android.systemui.qs.shared.ui.QuickSettings.Elements.toElementKey
import com.android.systemui.res.R

@Composable
fun ContentScope.QuickQuickSettings(
    viewModel: QuickQuickSettingsViewModel,
    modifier: Modifier = Modifier,
    listening: () -> Boolean,
    enableRevealEffect: Boolean = false,
) {
    val columns = viewModel.columns
    val sizedTiles = viewModel.tileViewModels
    val tiles = sizedTiles.fastMap { it.tile }
    val squishiness by viewModel.squishinessViewModel.squishiness.collectAsStateWithLifecycle()

    Box(modifier = modifier) {
        GridAnchor()

        val (slots, rows) = remember(sizedTiles, columns) { tileSlots(sizedTiles, columns) }
        TileGridLayout(
            columns = columns,
            rows = { rows.toFloat() },
            spacing = dimensionResource(R.dimen.qs_tile_margin_horizontal),
            maxCellHeight = CommonTileDefaults.TileHeight,
            modifier =
                Modifier.sysuiResTag("qqs_tile_layout").semantics {
                    collectionInfo = CollectionInfo(sizedTiles.size, 1)
                },
        ) {
            sizedTiles.fastForEachIndexed { index, it ->
                key(it.tile.spec) {
                    Box(
                        slots[index].semantics {
                            collectionItemInfo = CollectionItemInfo(index, 1, 0, 1)
                        }
                    ) {
                        ElementWithValues(it.tile.spec.toElementKey(enableRevealEffect), Modifier) {
                            val slot = slots[index]
                            val corners =
                                animateElementTileCorners(
                                    tileCorners(
                                        it,
                                        row = slot.row().toInt(),
                                        column = slot.column().toInt(),
                                        rows = rows,
                                        columns = columns,
                                    )
                                )
                            content {
                                if (it.tile.spec in SliderTiles) {
                                    val slider =
                                        rememberViewModel(
                                            traceName = "QuickQuickSettings.SliderTile",
                                            key = it.tile.spec,
                                        ) {
                                            viewModel.sliderTileViewModelFactory.create(
                                                it.tile.spec
                                            )
                                        }
                                    SliderTile(
                                        slider,
                                        isSettled = {
                                            layoutState.transitionState is TransitionState.Idle
                                        },
                                    )
                                } else {
                                    Tile(
                                        tile = it.tile,
                                        iconOnly = it.isIcon,
                                        corners = { corners.value },
                                        squishiness = { squishiness },
                                        tileHapticsViewModelFactory =
                                            viewModel.tileHapticsViewModelFactory,
                                        // There should be no QuickQuickSettings when the details
                                        // view
                                        // is enabled.
                                        detailsViewModel = null,
                                        isVisible = listening,
                                        enableRevealEffect = enableRevealEffect,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    TileListener(tiles, listening)
}
