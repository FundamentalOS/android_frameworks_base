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

package com.android.systemui.qs.tiles

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.android.internal.logging.MetricsLogger
import com.android.systemui.animation.Expandable
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.plugins.FalsingManager
import com.android.systemui.plugins.qs.QSTile
import com.android.systemui.plugins.statusbar.StatusBarStateController
import com.android.systemui.qs.QSHost
import com.android.systemui.qs.QsEventLogger
import com.android.systemui.qs.logging.QSLogger
import com.android.systemui.qs.tileimpl.QSTileImpl
import com.android.systemui.res.R
import javax.inject.Inject

/**
 * Stands for a slider in the list of tiles, so that it can be moved, removed and added like any
 * other. What is shown and what a drag does is up to
 * [com.android.systemui.qs.panels.ui.viewmodel.SliderTileViewModel].
 */
abstract class SliderQSTile(
    host: QSHost,
    uiEventLogger: QsEventLogger,
    backgroundLooper: Looper,
    mainHandler: Handler,
    falsingManager: FalsingManager,
    metricsLogger: MetricsLogger,
    statusBarStateController: StatusBarStateController,
    activityStarter: ActivityStarter,
    qsLogger: QSLogger,
    private val labelRes: Int,
    private val iconRes: Int,
    private val settingsAction: String,
) :
    QSTileImpl<QSTile.State>(
        host,
        uiEventLogger,
        backgroundLooper,
        mainHandler,
        falsingManager,
        metricsLogger,
        statusBarStateController,
        activityStarter,
        qsLogger,
    ) {
    override fun newTileState() = QSTile.State()

    override fun handleClick(expandable: Expandable?) {}

    override fun handleUpdateState(state: QSTile.State, arg: Any?) {
        state.label = tileLabel
        state.contentDescription = state.label
        state.icon = maybeLoadResourceIcon(iconRes)
    }

    override fun getLongClickIntent() = Intent(settingsAction)

    override fun getTileLabel(): CharSequence = mContext.getString(labelRes)
}

class BrightnessTile
@Inject
constructor(
    host: QSHost,
    uiEventLogger: QsEventLogger,
    @Background backgroundLooper: Looper,
    @Main mainHandler: Handler,
    falsingManager: FalsingManager,
    metricsLogger: MetricsLogger,
    statusBarStateController: StatusBarStateController,
    activityStarter: ActivityStarter,
    qsLogger: QSLogger,
) :
    SliderQSTile(
        host,
        uiEventLogger,
        backgroundLooper,
        mainHandler,
        falsingManager,
        metricsLogger,
        statusBarStateController,
        activityStarter,
        qsLogger,
        R.string.quick_settings_brightness_dialog_title,
        R.drawable.ic_brightness_medium,
        Settings.ACTION_DISPLAY_SETTINGS,
    ) {
    companion object {
        const val TILE_SPEC = "brightness"
    }
}

class VolumeTile
@Inject
constructor(
    host: QSHost,
    uiEventLogger: QsEventLogger,
    @Background backgroundLooper: Looper,
    @Main mainHandler: Handler,
    falsingManager: FalsingManager,
    metricsLogger: MetricsLogger,
    statusBarStateController: StatusBarStateController,
    activityStarter: ActivityStarter,
    qsLogger: QSLogger,
) :
    SliderQSTile(
        host,
        uiEventLogger,
        backgroundLooper,
        mainHandler,
        falsingManager,
        metricsLogger,
        statusBarStateController,
        activityStarter,
        qsLogger,
        R.string.media_output_dialog_accessibility_seekbar,
        R.drawable.ic_volume_on,
        Settings.ACTION_SOUND_SETTINGS,
    ) {
    companion object {
        const val TILE_SPEC = "volume"
    }
}
