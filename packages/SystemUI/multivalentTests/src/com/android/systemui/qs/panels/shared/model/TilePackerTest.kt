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

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class TilePackerTest : SysuiTestCase() {
    @Test
    fun smallTiles_goAroundTheSliders() {
        val packer = TilePacker(columns = 4)

        // [ L L ] [ | ] [ | ]
        // [ s ] [ s ] [ | ] [ | ]
        // [ s ]
        assertThat(packer.place(2, 1)).isEqualTo(TilePosition(0, 0))
        assertThat(packer.place(1, 2)).isEqualTo(TilePosition(0, 2))
        assertThat(packer.place(1, 2)).isEqualTo(TilePosition(0, 3))
        assertThat(packer.place(1, 1)).isEqualTo(TilePosition(1, 0))
        assertThat(packer.place(1, 1)).isEqualTo(TilePosition(1, 1))
        assertThat(packer.place(1, 1)).isEqualTo(TilePosition(2, 0))
        assertThat(packer.rows).isEqualTo(3)
        assertThat(packer.gaps()).hasSize(3)
    }

    @Test
    fun gap_isLeftBehind_soThatTheOrderStays() {
        val packer = TilePacker(columns = 4)

        // [ s ] [ s ] [ s ] [ X ]
        // [ L L ] [ s ]
        repeat(3) { packer.place(1, 1) }
        assertThat(packer.place(2, 1)).isEqualTo(TilePosition(1, 0))
        assertThat(packer.place(1, 1)).isEqualTo(TilePosition(1, 2))
        assertThat(packer.gaps()).containsExactly(TilePosition(0, 3), TilePosition(1, 3))
    }

    @Test
    fun pages_allTilesOneRowHigh() {
        // [L L] [XL XL XL]
        // [L L] [S] [L L]
        val tiles = listOf(tile(2), tile(3), tile(2), tile(1), tile(2))

        assertThat(splitInPages(tiles, columns = 6, rows = 1))
            .containsExactly(tiles.take(2), tiles.drop(2))
            .inOrder()
        assertThat(splitInPages(tiles, columns = 6, rows = 2)).containsExactly(tiles)
    }

    @Test
    fun pages_fullLastRow_noEmptyPage() {
        val tiles = listOf(tile(2), tile(3), tile(1))

        assertThat(splitInPages(tiles, columns = 6, rows = 1)).containsExactly(tiles)
    }

    @Test
    fun pages_sliderCutOff_startsTheNextOne() {
        val tiles = listOf(tile(4), tile(1, height = 2), tile(1))

        assertThat(splitInPages(tiles, columns = 4, rows = 2))
            .containsExactly(tiles.take(1), tiles.drop(1))
            .inOrder()
    }

    @Test
    fun pages_tileHigherThanThePage_isNotLost() {
        val tiles = listOf(tile(1, height = 2), tile(1))

        assertThat(splitInPages(tiles, columns = 4, rows = 1).flatten()).isEqualTo(tiles)
    }

    private fun tile(width: Int, height: Int = 1): SizedTile<String> =
        SizedTileImpl("tile", width, height)
}
