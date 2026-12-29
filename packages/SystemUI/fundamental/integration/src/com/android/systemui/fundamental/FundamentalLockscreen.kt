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

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.fundamental.buttons.CornerButtonElementProvider
import com.android.systemui.fundamental.entry.SensorElementProvider
import com.android.systemui.fundamental.indication.IndicationElementProvider
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementProvider
import dagger.Lazy
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/**
 * Our lock screen as SystemUI sees it: elements with the same keys as those of AOSP and a higher priority. While it
 * is switched off, none of them exists.
 */
@SysUISingleton
class FundamentalLockscreen
@Inject
constructor(
    switch: LockscreenSwitch,
    private val root: Lazy<FundamentalRootElementProvider>,
    private val buttons: Lazy<CornerButtonElementProvider>,
    private val sensor: Lazy<SensorElementProvider>,
    private val indication: Lazy<IndicationElementProvider>,
) {
    val isEnabled: StateFlow<Boolean> = switch.isEnabled

    val providers: List<LockscreenElementProvider> by lazy {
        listOf(root.get(), buttons.get(), sensor.get(), indication.get())
    }
}
