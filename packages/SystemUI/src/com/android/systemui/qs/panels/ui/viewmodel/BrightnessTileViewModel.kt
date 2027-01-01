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

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.server.display.feature.flags.Flags
import com.android.systemui.brightness.domain.interactor.BrightnessPolicyEnforcementInteractor
import com.android.systemui.brightness.domain.interactor.ScreenBrightnessInteractor
import com.android.systemui.brightness.domain.model.GammaBrightness
import com.android.systemui.brightness.ui.viewmodel.BrightnessSliderViewModel
import com.android.systemui.classifier.Classifier
import com.android.systemui.classifier.domain.interactor.FalsingInteractor
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import com.android.systemui.qs.panels.domain.interactor.SliderMirrorInteractor
import com.android.systemui.res.R
import com.android.systemui.settings.brightness.ui.BrightnessWarningToast
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.util.policy.PolicyRestriction
import com.android.systemui.window.domain.interactor.WindowRootViewBlurInteractor
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Sets the brightness of the screen. */
@SysUISingleton
class BrightnessTileViewModel
@Inject
constructor(
    hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    mirrorInteractor: SliderMirrorInteractor,
    blurInteractor: WindowRootViewBlurInteractor,
    private val brightnessInteractor: ScreenBrightnessInteractor,
    private val policyInteractor: BrightnessPolicyEnforcementInteractor,
    private val falsingInteractor: FalsingInteractor,
    private val toast: BrightnessWarningToast,
    @ShadeDisplayAware private val context: Context,
    @Application scope: CoroutineScope,
) : BaseSliderTileViewModel(hapticsViewModelFactory, mirrorInteractor, blurInteractor) {

    override val labelRes = R.string.quick_settings_brightness_dialog_title

    private val min = brightnessInteractor.minGammaBrightness.value
    private val range = brightnessInteractor.maxGammaBrightness.value - min

    private var restriction by mutableStateOf<PolicyRestriction>(PolicyRestriction.NoRestriction)
    private var isOverridden by mutableStateOf(false)
    private var isDisplayUnsupported by mutableStateOf(false)

    override val systemLevel: Flow<Float> =
        brightnessInteractor.gammaBrightness.map {
            ((it.value - min) / range.toFloat()).coerceIn(0f, 1f)
        }

    /** The last one wins: what comes in while the one before is being set replaces it. */
    private val requests = Channel<Request>(Channel.CONFLATED)

    private class Request(val brightness: GammaBrightness, val isFinal: Boolean)

    init {
        scope.launch {
            for (request in requests) {
                if (request.isFinal) brightnessInteractor.setBrightness(request.brightness)
                else brightnessInteractor.setTemporaryBrightness(request.brightness)
            }
        }
    }

    override suspend fun CoroutineScope.onActivated() {
        launch { policyInteractor.brightnessPolicyRestriction.collect { restriction = it } }
        launch { brightnessInteractor.brightnessOverriddenByWindow.collect { isOverridden = it } }
        launch {
            brightnessInteractor.connectedDisplayUnsupported.collect { isDisplayUnsupported = it }
        }
    }

    override fun iconRes(level: Float) = BrightnessSliderViewModel.getIconForPercentage(level * 100)

    override val isAdjustable: Boolean
        get() =
            restriction !is PolicyRestriction.Restricted &&
                !isDisplayUnsupported &&
                (!isOverridden || Flags.brightnessSliderConstraintBypass())

    override fun onBlocked() {
        val restriction = restriction
        if (restriction is PolicyRestriction.Restricted) {
            policyInteractor.startAdminSupportDetailsDialog(restriction)
            return
        }
        toast.show(
            context,
            if (isDisplayUnsupported) {
                com.android.internal.R.string.brightness_unsupported_for_connected_display
            } else {
                com.android.internal.R.string.brightness_unable_adjust_msg
            },
        )
    }

    override fun setLevel(level: Float, isFinal: Boolean) {
        if (isFinal) falsingInteractor.isFalseTouch(Classifier.BRIGHTNESS_SLIDER)
        requests.trySend(Request(GammaBrightness(min + (level * range).roundToInt()), isFinal))
    }
}
