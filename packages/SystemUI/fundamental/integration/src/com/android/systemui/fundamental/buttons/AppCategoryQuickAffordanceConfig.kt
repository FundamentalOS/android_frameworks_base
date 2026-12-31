/*
 * Copyright (C) 2027 FundamentalOS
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

package com.android.systemui.fundamental.buttons

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.MATCH_DIRECT_BOOT_AWARE
import android.content.pm.PackageManager.MATCH_DIRECT_BOOT_UNAWARE
import android.content.pm.PackageManager.ResolveInfoFlags
import android.os.UserHandle
import com.android.systemui.animation.Expandable
import com.android.systemui.common.domain.interactor.PackageChangeInteractor
import com.android.systemui.common.shared.model.ContentDescription
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.common.shared.model.PackageChangeModel
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.keyguard.data.quickaffordance.KeyguardQuickAffordanceConfig
import com.android.systemui.keyguard.data.quickaffordance.KeyguardQuickAffordanceConfig.LockScreenState
import com.android.systemui.keyguard.data.quickaffordance.KeyguardQuickAffordanceConfig.OnTriggeredResult
import com.android.systemui.keyguard.data.quickaffordance.KeyguardQuickAffordanceConfig.PickerScreenState
import com.android.systemui.res.R
import com.android.systemui.settings.UserTracker
import com.android.systemui.shade.ShadeDisplayAware
import dagger.Binds
import dagger.Module
import dagger.multibindings.IntoSet
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import org.fundamentalos.lockscreen.R as LockscreenR
import org.fundamentalos.lockscreen.part.AFFORDANCE_CALCULATOR
import org.fundamentalos.lockscreen.part.AFFORDANCE_CALENDAR

/** Opens the user's app of one [category], whichever that is. */
abstract class AppCategoryQuickAffordanceConfig(
    final override val key: String,
    private val category: String,
    private val name: Int,
    final override val pickerIconResourceId: Int,
    private val context: Context,
    private val userTracker: UserTracker,
    private val packages: PackageChangeInteractor,
    private val backgroundDispatcher: CoroutineDispatcher,
) : KeyguardQuickAffordanceConfig {
    private val intent: Intent
        get() =
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    override fun pickerName(): String = context.getString(name)

    override val lockScreenState: Flow<LockScreenState> =
        packages
            .packageChanged(UserHandle.CURRENT)
            .filter { it !is PackageChangeModel.UpdateStarted }
            .map {}
            .onStart { emit(Unit) }
            .map { hasApp() }
            .distinctUntilChanged()
            .map {
                if (it)
                    LockScreenState.Visible(
                        Icon.Resource(pickerIconResourceId, ContentDescription.Resource(name))
                    )
                else LockScreenState.Hidden
            }

    override suspend fun getPickerScreenState(): PickerScreenState =
        if (hasApp()) super.getPickerScreenState() else PickerScreenState.UnavailableOnDevice

    override fun onTriggered(expandable: Expandable?): OnTriggeredResult =
        OnTriggeredResult.StartActivity(intent, canShowWhileLocked = false)

    private suspend fun hasApp() =
        withContext(backgroundDispatcher) {
            // Also those that cannot run before the first unlock: the phone is unlocked before one opens.
            val flags = ResolveInfoFlags.of((MATCH_DIRECT_BOOT_AWARE or MATCH_DIRECT_BOOT_UNAWARE).toLong())
            context.packageManager
                .queryIntentActivitiesAsUser(intent, flags, userTracker.userId)
                .isNotEmpty()
        }
}

@SysUISingleton
class CalculatorQuickAffordanceConfig
@Inject
constructor(
    @ShadeDisplayAware context: Context,
    userTracker: UserTracker,
    packages: PackageChangeInteractor,
    @Background backgroundDispatcher: CoroutineDispatcher,
) :
    AppCategoryQuickAffordanceConfig(
        AFFORDANCE_CALCULATOR,
        Intent.CATEGORY_APP_CALCULATOR,
        R.string.keyboard_shortcut_group_applications_calculator,
        LockscreenR.drawable.ic_fundamental_calculator,
        context,
        userTracker,
        packages,
        backgroundDispatcher,
    )

@SysUISingleton
class CalendarQuickAffordanceConfig
@Inject
constructor(
    @ShadeDisplayAware context: Context,
    userTracker: UserTracker,
    packages: PackageChangeInteractor,
    @Background backgroundDispatcher: CoroutineDispatcher,
) :
    AppCategoryQuickAffordanceConfig(
        AFFORDANCE_CALENDAR,
        Intent.CATEGORY_APP_CALENDAR,
        R.string.keyboard_shortcut_group_applications_calendar,
        LockscreenR.drawable.ic_fundamental_calendar,
        context,
        userTracker,
        packages,
        backgroundDispatcher,
    )

@Module
interface AppCategoryQuickAffordanceModule {
    @Binds @IntoSet fun calculator(impl: CalculatorQuickAffordanceConfig): KeyguardQuickAffordanceConfig

    @Binds @IntoSet fun calendar(impl: CalendarQuickAffordanceConfig): KeyguardQuickAffordanceConfig
}
