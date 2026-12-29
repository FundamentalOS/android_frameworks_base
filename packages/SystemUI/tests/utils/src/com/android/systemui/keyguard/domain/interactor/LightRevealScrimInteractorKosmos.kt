/*
 * Copyright (C) 2024 The Android Open Source Project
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

package com.android.systemui.keyguard.domain.interactor

import com.android.keyguard.logging.scrimLogger
import com.android.systemui.doze.dozeWallpaperCover
import com.android.systemui.fundamental.LockscreenSwitch
import com.android.systemui.fundamental.backdrop.DozeScrim
import com.android.systemui.keyguard.data.lightRevealScrimRepository
import com.android.systemui.kosmos.Kosmos
import com.android.systemui.kosmos.applicationCoroutineScope
import com.android.systemui.minmode.fakeMinModeManager
import com.android.systemui.kosmos.testDispatcher
import com.android.systemui.power.domain.interactor.powerInteractor
import java.util.Optional
import kotlinx.coroutines.flow.MutableStateFlow
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

val Kosmos.lightRevealScrimInteractor by
    Kosmos.Fixture {
        LightRevealScrimInteractor(
            keyguardTransitionInteractor,
            lightRevealScrimRepository,
            applicationCoroutineScope,
            scrimLogger,
            { powerInteractor },
            backgroundDispatcher = testDispatcher,
            Optional.of(fakeMinModeManager),
            DozeScrim(mock<LockscreenSwitch> { on { isEnabled } doReturn MutableStateFlow(false) }),
            dozeWallpaperCover,
        )
    }
