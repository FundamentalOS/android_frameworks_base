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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import com.android.systemui.haptics.slider.sliderHapticsViewModelFactory
import com.android.systemui.kosmos.Kosmos
import com.android.systemui.qs.pipeline.shared.TileSpec
import com.android.systemui.res.R
import kotlinx.coroutines.awaitCancellation

/** A slider that changes nothing. */
class FakeSliderTileViewModel(
    override val hapticsViewModelFactory: SliderHapticsViewModel.Factory
) : SliderTileViewModel {
    override val labelRes = R.string.quick_settings_brightness_dialog_title

    override var level by mutableFloatStateOf(0f)
    override val isLevelCurrent = true

    override fun iconRes(level: Float) = R.drawable.ic_fundamental_edit

    override val isAdjustable = true

    override fun onBlocked() {}

    override fun onDrag(level: Float) {
        this.level = level
    }

    override fun onDragStopped(level: Float) {
        this.level = level
    }

    override var isMirrorShowing = false
        private set

    override fun setMirrorShowing(showing: Boolean) {
        isMirrorShowing = showing
    }

    override val isTransparencyEnabled = true

    override suspend fun activate(): Nothing = awaitCancellation()
}

val Kosmos.sliderTileViewModelFactory: SliderTileViewModel.Factory by
    Kosmos.Fixture {
        object : SliderTileViewModel.Factory {
            override fun create(spec: TileSpec): SliderTileViewModel =
                FakeSliderTileViewModel(sliderHapticsViewModelFactory)
        }
    }
