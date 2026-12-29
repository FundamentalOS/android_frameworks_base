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

package com.android.systemui.fundamental.entry

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ElementContentScope
import com.android.keyguard.logging.DeviceEntryIconLogger
import com.android.systemui.accessibility.domain.interactor.AccessibilityInteractor
import com.android.systemui.auth.biometrics.fingerprint.udfps.interactor.DeviceEntryUdfpsInteractor
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.deviceentry.ui.binder.UdfpsAccessibilityOverlayBinder
import com.android.systemui.deviceentry.ui.view.UdfpsAccessibilityOverlay
import com.android.systemui.deviceentry.ui.viewmodel.DeviceEntryUdfpsAccessibilityOverlayViewModel
import com.android.systemui.fundamental.LocalLockscreenHost
import com.android.systemui.keyguard.ui.binder.DeviceEntryIconViewBinder
import com.android.systemui.keyguard.ui.view.DeviceEntryIconView
import com.android.systemui.keyguard.ui.viewmodel.DeviceEntryBackgroundViewModel
import com.android.systemui.keyguard.ui.viewmodel.DeviceEntryForegroundViewModel
import com.android.systemui.keyguard.ui.viewmodel.DeviceEntryIconViewModel
import com.android.systemui.log.LogBuffer
import com.android.systemui.log.TouchHandlingViewLogger
import com.android.systemui.log.dagger.LongPressTouchLog
import com.android.systemui.plugins.FalsingManager
import com.android.systemui.plugins.keyguard.ui.composable.elements.BaseLockscreenElement.ElementSource
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementKeys
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementProvider
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenScope
import com.android.systemui.res.R
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.statusbar.VibratorHelper
import com.android.systemui.window.domain.interactor.WindowRootViewBlurInteractor
import com.google.android.msdl.domain.MSDLPlayer
import dagger.Lazy
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import org.fundamentalos.lockscreen.layout.LockscreenFrame
import org.fundamentalos.lockscreen.part.SensorRing

/**
 * The ring around the fingerprint sensor. AOSP's icon is there as well, for touch, haptics and accessibility, but it
 * draws nothing. Whether the phone is locked is shown by the lock at the top.
 */
@SysUISingleton
class SensorElementProvider
@Inject
constructor(
    @ShadeDisplayAware private val context: Context,
    @Application private val scope: CoroutineScope,
    @Main private val mainDispatcher: CoroutineDispatcher,
    private val blurInteractor: WindowRootViewBlurInteractor,
    private val icon: DeviceEntryIconViewModel,
    private val foregroundViewModel: Lazy<DeviceEntryForegroundViewModel>,
    private val backgroundViewModel: Lazy<DeviceEntryBackgroundViewModel>,
    private val falsingManager: Lazy<FalsingManager>,
    private val vibratorHelper: Lazy<VibratorHelper>,
    private val msdlPlayer: Lazy<MSDLPlayer>,
    @LongPressTouchLog private val logBuffer: LogBuffer,
    private val logger: DeviceEntryIconLogger,
    private val guidance: Lazy<DeviceEntryUdfpsAccessibilityOverlayViewModel>,
    private val accessibility: AccessibilityInteractor,
    udfps: DeviceEntryUdfpsInteractor,
) : LockscreenElementProvider {
    override val elements: List<LockscreenElement> by lazy { listOf(Sensor()) }

    /**
     * Whether a finger does something: either the sensor waits for it, or the phone is unlocked and holding it goes
     * on to the home screen. In both cases AOSP's icon is anything but a closed lock, which would only ask for the PIN.
     */
    private val isUsable: Flow<Boolean> =
        combine(
            udfps.isUdfpsEnrolledAndEnabled,
            // Nothing comes from it until it changes if it is asked on the way to the home screen.
            icon.iconType.map { it != DeviceEntryIconView.IconType.LOCK }.onStart { emit(true) },
            icon.deviceEntryViewAlpha,
        ) { enrolled, waits, alpha ->
            enrolled && waits && alpha > 0
        }

    private inner class Sensor : LockscreenElement {
        override val key = LockscreenElementKeys.LockIcon
        override val context = this@SensorElementProvider.context
        override val source = ElementSource.VENDOR

        @Composable
        override fun LockscreenScope<ElementContentScope>.LockscreenElement() {
            val host = LocalLockscreenHost.current
            // Without a sensor under the display the lock at the top does all of it.
            if (host.model.sensor == null) return
            with(contentScope) {
                LaunchedEffect(Unit) {
                    combine(
                            snapshotFlow { LockscreenElementKeys.LockIcon.currentAlpha() }.filterNotNull(),
                            snapshotFlow { LockscreenElementKeys.Root.currentAlpha() }.filterNotNull(),
                        ) { own, root ->
                            own * root
                        }
                        .collect { icon.currentAlpha.value = it }
                }
            }
            val usable by isUsable.collectAsStateWithLifecycle(false)
            val shown by animateFloatAsState(if (usable) 1f else 0f)
            val explores by accessibility.isTouchExplorationEnabled.collectAsStateWithLifecycle(false)
            Box(Modifier.size(host.frame.sensor.width, host.frame.sensor.height)) {
                SensorRing(host.model.clock, Modifier.fillMaxSize().padding(INSET).graphicsLayer { alpha = shown })
                SystemIcon(Modifier.fillMaxSize())
                if (explores) Guidance(Modifier.guidance(host.frame))
            }
        }
    }

    @Composable
    private fun SystemIcon(modifier: Modifier) {
        val binding = remember { arrayOfNulls<DisposableHandle>(1) }
        AndroidView(
            factory = { context ->
                DeviceEntryIconView(context, null, logger = TouchHandlingViewLogger(logBuffer, tag = TAG)).apply {
                    id = R.id.device_entry_icon_view
                    // What it says to TalkBack stays. The background would also keep a blur of the whole window alive.
                    iconView.setImageDrawable(null)
                    removeView(bgView)
                    binding[0] =
                        DeviceEntryIconViewBinder.bind(
                            scope,
                            mainDispatcher,
                            blurInteractor,
                            this,
                            icon,
                            foregroundViewModel.get(),
                            backgroundViewModel.get(),
                            falsingManager.get(),
                            vibratorHelper.get(),
                            msdlPlayer.get(),
                            logger,
                        )
                }
            },
            modifier = modifier,
            onRelease = { binding[0]?.dispose() },
        )
    }

    /** Tells a TalkBack user who feels for the sensor which way it is. AOSP has this only on its older lock screen. */
    @Composable
    private fun Guidance(modifier: Modifier) =
        AndroidView(
            factory = { context ->
                UdfpsAccessibilityOverlay(context).apply {
                    id = R.id.udfps_accessibility_overlay
                    UdfpsAccessibilityOverlayBinder.bind(this, guidance.get())
                }
            },
            modifier = modifier,
        )

    /** From the middle of the screen down to the corner buttons, as wide as the screen. */
    private fun Modifier.guidance(f: LockscreenFrame) = layout { measurable, _ ->
        val top = f.height / 2
        val bottom = f.shortcutY - f.shortcut / 2
        val height = (bottom - top).roundToPx().coerceAtLeast(0)
        val placeable = measurable.measure(Constraints.fixed(f.width.roundToPx(), height))
        layout(0, 0) { placeable.place(-f.sensor.left.roundToPx(), (top - f.sensor.top).roundToPx()) }
    }

    private companion object {
        const val TAG = "FundamentalSensor"
        /** The ring is a little smaller than the area that reacts. */
        val INSET = 6.dp
    }
}
