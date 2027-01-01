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

import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import com.android.systemui.lifecycle.Activatable
import com.android.systemui.qs.pipeline.shared.TileSpec

/**
 * What a tile that is a slider shows and sets. Levels go from 0 to 1. More than one place may
 * activate the same one at once.
 */
interface SliderTileViewModel : Activatable {
    val labelRes: Int
    val hapticsViewModelFactory: SliderHapticsViewModel.Factory

    /**
     * Backed by snapshot state. Has what [onDrag] and [onDragStopped] set at once, not only when
     * the system says so, or the slider would go back for a moment.
     */
    val level: Float

    /** Whether [level] is that of the system, and not one from when the slider was last shown. */
    val isLevelCurrent: Boolean

    fun iconRes(level: Float): Int

    /** Whether the level can be changed now. If not, [onBlocked] says why when somebody tries. */
    val isAdjustable: Boolean

    fun onBlocked()

    fun onDrag(level: Float)

    fun onDragStopped(level: Float)

    /** Whether everything but the dragged slider is hidden, to show what is behind it. */
    val isMirrorShowing: Boolean

    /**
     * Whether this slider needs the others to be hidden. Two can be dragged at once, so this counts
     * for each of them: [isMirrorShowing] is for all, and stays until the last one is let go.
     */
    fun setMirrorShowing(showing: Boolean)

    /** Whether the panel is translucent, with a blur behind it. */
    val isTransparencyEnabled: Boolean

    interface Factory {
        fun create(spec: TileSpec): SliderTileViewModel
    }
}
