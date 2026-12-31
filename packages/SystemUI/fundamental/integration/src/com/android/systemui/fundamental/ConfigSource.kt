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

package com.android.systemui.fundamental

import android.content.Context
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.shared.settings.data.repository.SecureSettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.fundamentalos.lockscreen.LockscreenContract
import org.fundamentalos.lockscreen.config.LockscreenConfig

/** What the user has set up in the editor. */
@SysUISingleton
class ConfigSource
@Inject
constructor(
    @Application context: Context,
    @Application scope: CoroutineScope,
    private val settings: SecureSettingsRepository,
) {
    private val resources = context.resources

    val config: StateFlow<LockscreenConfig> =
        settings
            .stringSetting(LockscreenContract.SETTING_CONFIG, null)
            .map { LockscreenConfig.fromJson(it, resources) }
            .stateIn(scope, SharingStarted.Eagerly, LockscreenConfig.default(resources))

    suspend fun save(config: LockscreenConfig) = settings.setString(LockscreenContract.SETTING_CONFIG, config.toJson())
}
