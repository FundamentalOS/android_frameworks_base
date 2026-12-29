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

import android.content.Context
import android.os.UserHandle
import android.provider.Settings
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.shared.settings.data.repository.SecureSettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import org.fundamentalos.lockscreen.LockscreenContract

/** Whether our lock screen is shown instead of the one of AOSP. */
@SysUISingleton
class LockscreenSwitch
@Inject
constructor(
    @Application context: Context,
    @Application scope: CoroutineScope,
    @Background background: CoroutineDispatcher,
    settings: SecureSettingsRepository,
) {
    val isEnabled: StateFlow<Boolean> =
        settings
            .boolSetting(LockscreenContract.SETTING_ENABLED, true)
            .flowOn(background)
            // Known from the start, or else the lock screen of AOSP would be there first.
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                Settings.Secure.getIntForUser(
                    context.contentResolver,
                    LockscreenContract.SETTING_ENABLED,
                    1,
                    UserHandle.USER_CURRENT,
                ) != 0,
            )
}
