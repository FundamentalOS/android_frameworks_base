/*
 * Copyright (C) 2026 FundamentalOS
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

package com.android.systemui.doze

import android.content.res.Resources
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.keyguard.data.repository.LightRevealScrimRepository
import com.android.systemui.res.R
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hides the wallpaper of the always-on display while the display changes to its low power mode, for
 * panels that show one wrong frame during that change. [DozeScreenState] decides when, the light
 * reveal scrim does the fading.
 */
@SysUISingleton
class DozeWallpaperCover
@Inject
constructor(@Main resources: Resources, private val scrimRepository: LightRevealScrimRepository) {
    private val isEnabled =
        resources.getBoolean(R.bool.config_dozeHideWallpaperForLowPowerSwitch)

    private val _isCovering = MutableStateFlow(false)
    val isCovering: StateFlow<Boolean> = _isCovering.asStateFlow()

    private val _isExpected = MutableStateFlow(false)

    /** The display is about to change. If the wallpaper is not to be seen yet, it can wait. */
    val isExpected: StateFlow<Boolean> = _isExpected.asStateFlow()

    /**
     * The wallpaper is black already, because the device was locked from an app. So there is nothing
     * to fade before the display changes.
     */
    @Volatile
    var isHidden = false

    /** False if the scrim is opaque on the always-on display anyway. */
    val isNeeded: Boolean
        get() = isEnabled && scrimRepository.wallpaperSupportsAmbientMode.value

    fun setCovering(isCovering: Boolean) {
        _isCovering.value = isCovering
    }

    fun setExpected(isExpected: Boolean) {
        _isExpected.value = isExpected
    }

    companion object {
        /** When to look at [isHidden]: the display changes [FADE_DURATION_MS] after that. */
        const val HIDDEN_CHECK_DELAY_MS = 800L

        /**
         * How long the scrim takes to fade, see LightRevealScrimViewBinder (it waits for 333 ms and
         * fades for 733 ms), and some frames more for the last one to reach the panel.
         */
        const val FADE_DURATION_MS = 1200L

        /**
         * Black in the end, but not opaque for LightRevealScrim: that would take the wallpaper off
         * the screen altogether, and it would have to be drawn again afterwards.
         */
        const val COVERING_ALPHA = 0.999f
    }
}
