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

package com.android.systemui.fundamental

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.android.internal.policy.SystemBarUtils
import com.android.systemui.shared.customization.data.SensorLocation
import kotlin.math.roundToInt
import org.fundamentalos.lockscreen.clockHeights
import org.fundamentalos.lockscreen.layout.LockscreenFrame
import org.fundamentalos.lockscreen.layout.drawIn

/** What the root of our lock screen hands down to its elements. */
@Immutable
class LockscreenHost(
    val model: FundamentalLockscreenViewModel,
    /** Relative to the root, which fills the window. */
    val frame: LockscreenFrame,
    /** Where the fingerprint sensor is, in pixels. */
    val sensor: IntRect,
    /** For a layer that fills the root: how it moves on the always-on display. One for all, so they stay together. */
    val drawIn: Modifier,
)

val LocalLockscreenHost = compositionLocalOf<LockscreenHost> { error("outside of the lock screen") }

/** Works out where everything goes. */
@Composable
fun rememberLockscreenHost(model: FundamentalLockscreenViewModel): LockscreenHost {
    // The root fills the window. Measuring it instead would put off everything in it to the layout phase.
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val context = LocalContext.current
    // Not from the insets: this window gets none for the status bar.
    val statusBar =
        remember(context, LocalConfiguration.current, density) {
            with(density) { SystemBarUtils.getStatusBarHeight(context).toDp() }
        }
    val config = model.config
    val clock = model.clockHeights()
    val sensor = sensorBounds(model.sensor, window)
    val drawIn = Modifier.drawIn(model.clock)
    return remember(model, window, density, sensor, statusBar, config, clock, drawIn) {
        val frame =
            with(density) {
                val bounds = with(sensor) { DpRect(left.toDp(), top.toDp(), right.toDp(), bottom.toDp()) }
                LockscreenFrame(window.width.toDp(), window.height.toDp(), bounds, statusBar, config, clock)
            }
        LockscreenHost(model, frame, sensor, drawIn)
    }
}

/** In pixels of the window. Without a sensor under the display the notifications end where it would be. */
private fun sensorBounds(location: SensorLocation?, window: IntSize): IntRect =
    if (location == null) IntRect(IntOffset(window.width / 2, (window.height * .78f).roundToInt()), 0)
    else
        IntRect(
            IntOffset(location.centerX.roundToInt(), location.centerY.roundToInt()),
            location.radius.roundToInt(),
        )
