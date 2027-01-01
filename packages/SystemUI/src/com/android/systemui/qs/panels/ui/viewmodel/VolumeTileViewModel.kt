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

import android.media.AudioManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.settingslib.volume.domain.interactor.AudioVolumeInteractor
import com.android.settingslib.volume.shared.model.AudioStream
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import com.android.systemui.qs.panels.domain.interactor.SliderMirrorInteractor
import com.android.systemui.res.R
import com.android.systemui.window.domain.interactor.WindowRootViewBlurInteractor
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sets the volume of media. */
@SysUISingleton
class VolumeTileViewModel
@Inject
constructor(
    hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    mirrorInteractor: SliderMirrorInteractor,
    blurInteractor: WindowRootViewBlurInteractor,
    private val volumeInteractor: AudioVolumeInteractor,
    private val audioManager: AudioManager,
    @Background private val backgroundDispatcher: CoroutineDispatcher,
    @Background scope: CoroutineScope,
) : BaseSliderTileViewModel(hapticsViewModelFactory, mirrorInteractor, blurInteractor) {

    override val labelRes = R.string.media_output_dialog_accessibility_seekbar

    /** The steps that the stream has, null until they are known. Written in the background. */
    @Volatile private var steps: IntRange? = null
    private var requested = -1

    override val systemLevel: Flow<Float> =
        volumeInteractor.getAudioStream(STREAM).map {
            val steps = it.minVolume..maxOf(it.maxVolume, it.minVolume + 1)
            this.steps = steps
            (it.volume - steps.first).toFloat() / (steps.last - steps.first)
        }

    /** The last one wins: what comes in while the one before is being set replaces it. */
    private val requests = Channel<Int>(Channel.CONFLATED)

    init {
        scope.launch { for (volume in requests) volumeInteractor.setVolume(STREAM, volume) }
    }

    override suspend fun CoroutineScope.onActivated() {
        launch { isAdjustable = withContext(backgroundDispatcher) { !audioManager.isVolumeFixed } }
    }

    override fun iconRes(level: Float) =
        if (level == 0f) R.drawable.ic_volume_off else R.drawable.ic_volume_on

    final override var isAdjustable by mutableStateOf(true)
        private set

    override fun onBlocked() {}

    override fun setLevel(level: Float, isFinal: Boolean) {
        val steps = steps ?: return
        val volume = steps.first + (level * (steps.last - steps.first)).roundToInt()
        // A drag reports many levels for each step
        if (isFinal || volume != requested) requests.trySend(volume)
        requested = if (isFinal) -1 else volume
    }

    private companion object {
        val STREAM = AudioStream(AudioManager.STREAM_MUSIC)
    }
}
