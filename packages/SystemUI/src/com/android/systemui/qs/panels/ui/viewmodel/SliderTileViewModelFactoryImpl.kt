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

package com.android.systemui.qs.panels.ui.viewmodel

import com.android.systemui.qs.panels.shared.model.SliderTiles
import com.android.systemui.qs.pipeline.shared.TileSpec
import dagger.Lazy
import javax.inject.Inject

class SliderTileViewModelFactoryImpl
@Inject
constructor(
    private val brightness: Lazy<BrightnessTileViewModel>,
    private val volume: Lazy<VolumeTileViewModel>,
) : SliderTileViewModel.Factory {
    override fun create(spec: TileSpec): SliderTileViewModel =
        when (spec) {
            SliderTiles.Brightness -> brightness.get()
            SliderTiles.Volume -> volume.get()
            else -> error("$spec is not a slider")
        }
}
