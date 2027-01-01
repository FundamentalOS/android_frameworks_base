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

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import com.android.systemui.qs.panels.domain.interactor.SliderMirrorInteractor
import com.android.systemui.window.domain.interactor.WindowRootViewBlurInteractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * What the sliders have in common. There is one of each for all places that show it. It may be
 * activated by several of them at once: all set the same state.
 */
abstract class BaseSliderTileViewModel(
    final override val hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    private val mirrorInteractor: SliderMirrorInteractor,
    private val blurInteractor: WindowRootViewBlurInteractor,
) : SliderTileViewModel {

    final override var level by mutableFloatStateOf(0f)
        private set

    final override var isLevelCurrent by mutableStateOf(false)
        private set

    final override var isTransparencyEnabled by mutableStateOf(isBlurSupported())
        private set

    private var lastSet = 0L
    private var activations = 0

    /** The level as the system has it, also if something else changes it. */
    protected abstract val systemLevel: Flow<Float>

    /** Called on every step of a drag. It must not wait for anything. */
    protected abstract fun setLevel(level: Float, isFinal: Boolean)

    /** Keeps up to date what else the slider depends on. */
    protected open suspend fun CoroutineScope.onActivated() {}

    final override suspend fun activate(): Nothing =
        try {
            activations++
            keepUpToDate()
        } finally {
            // Nobody notices any more if the level changes
            if (--activations == 0) isLevelCurrent = false
        }

    private suspend fun keepUpToDate(): Nothing = coroutineScope {
        launch {
            systemLevel.collectLatest {
                // Shortly after a drag, this may still be about one of its earlier steps
                delay(lastSet + SETTLE_MILLIS - SystemClock.uptimeMillis())
                level = it
                isLevelCurrent = true
            }
        }
        launch {
            blurInteractor.isBlurCurrentlySupported.collect {
                isTransparencyEnabled = isBlurSupported()
            }
        }
        onActivated()
        awaitCancellation()
    }

    final override fun onDrag(level: Float) = set(level, isFinal = false)

    final override fun onDragStopped(level: Float) = set(level, isFinal = true)

    private fun set(level: Float, isFinal: Boolean) {
        lastSet = SystemClock.uptimeMillis()
        this.level = level
        setLevel(level, isFinal)
    }

    final override val isMirrorShowing: Boolean
        get() = mirrorInteractor.isShowing

    final override fun setMirrorShowing(showing: Boolean) =
        mirrorInteractor.setDragged(this, showing)

    private fun isBlurSupported() =
        blurInteractor.isBlurCurrentlySupported.value &&
            blurInteractor.isBlurredWallpaperOnShadeSupported

    private companion object {
        const val SETTLE_MILLIS = 300L
    }
}
