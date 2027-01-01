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

package com.android.systemui.qs.panels.dagger

import com.android.systemui.qs.QsEventLogger
import com.android.systemui.qs.panels.ui.viewmodel.SliderTileViewModel
import com.android.systemui.qs.panels.ui.viewmodel.SliderTileViewModelFactoryImpl
import com.android.systemui.qs.pipeline.domain.autoaddable.SliderTilesAutoAddable
import com.android.systemui.qs.pipeline.domain.model.AutoAddable
import com.android.systemui.qs.pipeline.shared.TileSpec
import com.android.systemui.qs.shared.model.TileCategory
import com.android.systemui.qs.tileimpl.QSTileImpl
import com.android.systemui.qs.tiles.BrightnessTile
import com.android.systemui.qs.tiles.VolumeTile
import com.android.systemui.qs.tiles.base.shared.model.QSTileConfig
import com.android.systemui.qs.tiles.base.shared.model.QSTileUIConfig
import com.android.systemui.res.R
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import dagger.multibindings.IntoSet
import dagger.multibindings.StringKey

/** The tiles that are sliders. */
@Module
interface SliderTilesModule {
    @Binds
    @IntoMap
    @StringKey(BrightnessTile.TILE_SPEC)
    fun bindBrightnessTile(impl: BrightnessTile): QSTileImpl<*>

    @Binds
    @IntoMap
    @StringKey(VolumeTile.TILE_SPEC)
    fun bindVolumeTile(impl: VolumeTile): QSTileImpl<*>

    @Binds
    fun bindSliderTileViewModelFactory(
        impl: SliderTileViewModelFactoryImpl
    ): SliderTileViewModel.Factory

    @Binds @IntoSet fun bindSliderTilesAutoAddable(impl: SliderTilesAutoAddable): AutoAddable

    companion object {
        @Provides
        @IntoMap
        @StringKey(BrightnessTile.TILE_SPEC)
        fun provideBrightnessTileConfig(uiEventLogger: QsEventLogger): QSTileConfig =
            QSTileConfig(
                tileSpec = TileSpec.create(BrightnessTile.TILE_SPEC),
                uiConfig =
                    QSTileUIConfig.Resource(
                        iconRes = R.drawable.ic_brightness_medium,
                        labelRes = R.string.quick_settings_brightness_dialog_title,
                    ),
                instanceId = uiEventLogger.getNewInstanceId(),
                category = TileCategory.DISPLAY,
            )

        @Provides
        @IntoMap
        @StringKey(VolumeTile.TILE_SPEC)
        fun provideVolumeTileConfig(uiEventLogger: QsEventLogger): QSTileConfig =
            QSTileConfig(
                tileSpec = TileSpec.create(VolumeTile.TILE_SPEC),
                uiConfig =
                    QSTileUIConfig.Resource(
                        iconRes = R.drawable.ic_volume_on,
                        labelRes = R.string.media_output_dialog_accessibility_seekbar,
                    ),
                instanceId = uiEventLogger.getNewInstanceId(),
                category = TileCategory.UTILITIES,
            )
    }
}
