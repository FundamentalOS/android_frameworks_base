/*
 * Copyright (C) 2026-2027 FundamentalOS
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

package com.android.systemui.fundamental.indication

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.viewinterop.AndroidView
import com.android.compose.animation.scene.ElementContentScope
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.fundamental.LocalLockscreenHost
import com.android.systemui.keyguard.ui.binder.KeyguardIndicationAreaBinder
import com.android.systemui.keyguard.ui.viewmodel.KeyguardIndicationAreaViewModel
import com.android.systemui.plugins.keyguard.ui.composable.elements.BaseLockscreenElement.ElementSource
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementKeys
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementProvider
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenScope
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.statusbar.KeyguardIndicationController
import javax.inject.Inject
import kotlinx.coroutines.DisposableHandle
import org.fundamentalos.lockscreen.part.StatusLine

/**
 * The line between the corner buttons. Which message is shown, and for how long, is up to
 * [KeyguardIndicationController] alone. It can only write into views, so it gets views that draw nothing, see
 * [IndicationView], and what they say is drawn here.
 */
@SysUISingleton
class IndicationElementProvider
@Inject
constructor(
    @ShadeDisplayAware private val context: Context,
    private val viewModel: KeyguardIndicationAreaViewModel,
    private val controller: KeyguardIndicationController,
) : LockscreenElementProvider {
    override val elements: List<LockscreenElement> by lazy { listOf(Indication()) }

    private inner class Indication : LockscreenElement {
        override val key = LockscreenElementKeys.IndicationArea
        override val context = this@IndicationElementProvider.context
        override val source = ElementSource.VENDOR

        @Composable
        override fun LockscreenScope<ElementContentScope>.LockscreenElement() {
            val model = LocalLockscreenHost.current.model
            var message by remember { mutableStateOf<IndicationView.Message?>(null) }
            val resources = this@IndicationElementProvider.context.resources
            val hasBattery = remember(model.config, resources) { model.config.hasBattery(resources) }
            val binding = remember { arrayOfNulls<DisposableHandle>(1) }
            Box(Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { context ->
                        IndicationView(context) { message = it }
                            .also { binding[0] = KeyguardIndicationAreaBinder.bind(it, viewModel, controller) }
                    },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { binding[0]?.dispose() },
                )
                // The views are what accessibility services see.
                StatusLine(
                    message?.takeUnless { it.isBatteryLevel && hasBattery }?.status,
                    Modifier.fillMaxSize().clearAndSetSemantics {},
                )
            }
        }
    }
}
