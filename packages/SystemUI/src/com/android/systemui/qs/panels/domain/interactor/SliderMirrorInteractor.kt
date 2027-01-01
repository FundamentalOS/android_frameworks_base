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

package com.android.systemui.qs.panels.domain.interactor

import androidx.compose.runtime.mutableStateSetOf
import com.android.systemui.brightness.domain.interactor.BrightnessMirrorShowingInteractor
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject

/**
 * Hides everything but the sliders that are being dragged, to show what is behind them. Two can be
 * dragged at once, so the rest comes back when the last one is let go.
 */
@SysUISingleton
class SliderMirrorInteractor
@Inject
constructor(private val brightnessMirrorShowingInteractor: BrightnessMirrorShowingInteractor) {
    private val dragged = mutableStateSetOf<Any>()

    /** Snapshot state. It changes at once, and not only when a flow has been collected. */
    val isShowing: Boolean
        get() = dragged.isNotEmpty()

    fun setDragged(slider: Any, isDragged: Boolean) {
        val hasChanged = if (isDragged) dragged.add(slider) else dragged.remove(slider)
        if (hasChanged) brightnessMirrorShowingInteractor.setMirrorShowing(isShowing)
    }
}
