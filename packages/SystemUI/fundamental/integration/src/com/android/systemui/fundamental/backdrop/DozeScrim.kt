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

package com.android.systemui.fundamental.backdrop

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.fundamental.LockscreenSwitch
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

/**
 * How dark the wallpaper gets on the always-on display. AOSP only knows two values, of which the darker one still
 * leaves a bright wallpaper too bright. It is here on its own because the scrim belongs to a part of SystemUI that
 * [BackdropSource] itself depends on.
 */
@SysUISingleton
class DozeScrim @Inject constructor(switch: LockscreenSwitch) {
    private val measured = MutableStateFlow<Float?>(null)

    /** Null: whatever AOSP takes. The last value stays while there is no lock screen, for the next time. */
    val alpha: Flow<Float?> = combine(switch.isEnabled, measured) { isEnabled, alpha -> alpha.takeIf { isEnabled } }

    fun set(alpha: Float) {
        measured.value = alpha
    }
}
