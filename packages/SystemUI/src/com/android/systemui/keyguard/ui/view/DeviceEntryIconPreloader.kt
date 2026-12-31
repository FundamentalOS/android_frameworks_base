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

package com.android.systemui.keyguard.ui.view

import android.content.Context
import android.graphics.drawable.Drawable
import com.android.app.tracing.coroutines.launchTraced as launch
import com.android.systemui.CoreStartable
import com.android.systemui.common.ui.domain.interactor.ConfigurationInteractor
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.res.R
import com.android.systemui.shade.ShadeDisplayAware
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope

/**
 * Keeps the drawables of [DeviceEntryIconView] parsed.
 *
 * The view is created each time the device locks, and needs all of its animations at once. Parsing
 * their XML files takes about 20 ms on the main thread, in the frame that starts the animation to
 * the lock screen. Resources reuse a drawable that was parsed before, but only as long as somebody
 * holds on to its state, which nobody does while the device is unlocked.
 */
@SysUISingleton
class DeviceEntryIconPreloader
@Inject
constructor(
    @ShadeDisplayAware private val context: Context,
    @ShadeDisplayAware private val configurationInteractor: ConfigurationInteractor,
    @Background private val backgroundScope: CoroutineScope,
) : CoreStartable {

    /** Never read, it only has to be referenced. */
    private var states: List<Drawable.ConstantState> = emptyList()

    override fun start() {
        backgroundScope.launch("DeviceEntryIconPreloader") {
            // Resources drop what a new configuration makes outdated. The first value is the
            // current configuration.
            configurationInteractor.configurationValues.collect {
                states = DRAWABLES.mapNotNull { id -> context.getDrawable(id)?.constantState }
            }
        }
    }

    private companion object {
        val DRAWABLES =
            listOf(
                R.drawable.ic_lock,
                R.drawable.ic_unlocked,
                R.drawable.ic_fingerprint,
                R.drawable.ic_lock_aod,
                R.drawable.ic_unlocked_aod,
                R.drawable.fp_to_unlock,
                R.drawable.unlock_to_fp,
                R.drawable.lock_aod_to_ls,
                R.drawable.lock_ls_to_aod,
                R.drawable.unlocked_aod_to_ls,
                R.drawable.unlocked_ls_to_aod,
                R.drawable.lock_to_unlock,
                R.drawable.unlocked_to_locked,
                R.drawable.fp_to_locked,
                R.drawable.unlocked_to_aod_lock,
                R.drawable.fingerprint_bg,
            )
    }
}
