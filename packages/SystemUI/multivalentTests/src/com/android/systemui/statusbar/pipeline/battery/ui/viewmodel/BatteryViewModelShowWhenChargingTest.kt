/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.systemui.statusbar.pipeline.battery.ui.viewmodel

import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.android.systemui.kosmos.Kosmos
import com.android.systemui.kosmos.runTest
import com.android.systemui.kosmos.testScope
import com.android.systemui.kosmos.useUnconfinedTestDispatcher
import com.android.systemui.lifecycle.activateIn
import com.android.systemui.shared.settings.data.repository.fakeSystemSettingsRepository
import com.android.systemui.statusbar.pipeline.battery.shared.ui.BatteryGlyph
import com.android.systemui.statusbar.policy.batteryController
import com.android.systemui.statusbar.policy.fake
import com.android.systemui.testKosmos
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class BatteryViewModelShowWhenChargingTest : SysuiTestCase() {
    val kosmos = testKosmos()
    val Kosmos.underTest by
        Kosmos.Fixture { batteryViewModelShowWhenChargingOrSettingFactory.create() }

    @Before
    fun setUp() {
        kosmos.useUnconfinedTestDispatcher()
        // The percentage is inside the battery, for the tests of glyphList
        runBlocking {
            kosmos.fakeSystemSettingsRepository.setInt(
                Settings.System.STATUS_BAR_BATTERY_PERCENT_STYLE,
                1,
            )
        }
        kosmos.underTest.activateIn(kosmos.testScope)
    }

    @Test
    fun glyphList_default_charging_isEmpty() =
        kosmos.runTest {
            batteryController.fake._isPluggedIn = true
            batteryController.fake._level = 42

            assertThat(underTest.glyphList).isEmpty()
        }

    @Test
    fun glyphList_whileCharging_charging_isNotEmpty() =
        kosmos.runTest {
            fakeSystemSettingsRepository.setInt(Settings.System.LOCK_SCREEN_BATTERY_PERCENT, 1)
            batteryController.fake._isPluggedIn = true
            batteryController.fake._level = 42

            assertThat(underTest.glyphList).isEqualTo(listOf(BatteryGlyph.Four, BatteryGlyph.Two))
        }

    @Test
    fun glyphList_whileCharging_notCharging_isEmpty() =
        kosmos.runTest {
            fakeSystemSettingsRepository.setInt(Settings.System.LOCK_SCREEN_BATTERY_PERCENT, 1)
            batteryController.fake._isPluggedIn = false
            batteryController.fake._level = 42

            assertThat(underTest.glyphList).isEmpty()
        }

    @Test
    fun glyphList_never_charging_isEmpty() =
        kosmos.runTest {
            fakeSystemSettingsRepository.setInt(Settings.System.LOCK_SCREEN_BATTERY_PERCENT, 0)
            batteryController.fake._isPluggedIn = true
            batteryController.fake._level = 42

            assertThat(underTest.glyphList).isEmpty()
        }

    @Test
    fun glyphList_always_notCharging_isNotEmpty() =
        kosmos.runTest {
            fakeSystemSettingsRepository.setInt(Settings.System.LOCK_SCREEN_BATTERY_PERCENT, 2)
            batteryController.fake._isPluggedIn = false
            batteryController.fake._level = 42

            assertThat(underTest.glyphList).isEqualTo(listOf(BatteryGlyph.Four, BatteryGlyph.Two))
        }

    @Test
    fun glyphList_settingOfStatusBar_isIgnored() =
        kosmos.runTest {
            fakeSystemSettingsRepository.setInt(Settings.System.SHOW_BATTERY_PERCENT, 1)
            batteryController.fake._isPluggedIn = false
            batteryController.fake._level = 42

            assertThat(underTest.glyphList).isEmpty()
        }
}
