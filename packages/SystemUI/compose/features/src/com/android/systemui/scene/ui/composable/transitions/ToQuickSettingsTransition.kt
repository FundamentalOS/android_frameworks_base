/*
 * Copyright (C) 2024 The Android Open Source Project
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

package com.android.systemui.scene.ui.composable.transitions

import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp
import com.android.compose.animation.scene.Edge
import com.android.compose.animation.scene.TransitionBuilder
import com.android.systemui.brightness.ui.compose.BrightnessSlider
import com.android.systemui.brightness.ui.compose.BrightnessSliderDimensions
import com.android.systemui.notifications.ui.composable.Notifications
import com.android.systemui.qs.shared.ui.QuickSettings.Elements
import com.android.systemui.qs.ui.composable.QuickSettingsScene
import com.android.systemui.shade.ui.composable.Shade
import com.android.systemui.shade.ui.composable.ShadeHeader
import kotlin.time.Duration.Companion.milliseconds

fun TransitionBuilder.toQuickSettingsSceneTransition(
    expandedHeaderHeight: Dp,
    durationScale: Double = 1.0,
) {
    spec = tween(durationMillis = (DefaultDuration * durationScale).inWholeMilliseconds.toInt())

    val translationY = ShadeHeader.Dimensions.CollapsedHeightForTransitions
    translate(ShadeHeader.Elements.ExpandedContent, y = -(expandedHeaderHeight - translationY))
    translate(ShadeHeader.Elements.AgentIcon, y = -translationY)
    translate(ShadeHeader.Elements.Clock, y = -translationY)
    translate(ShadeHeader.Elements.ShadeCarrierGroup, y = -translationY)

    fractionRange(start = .58f) {
        fade(ShadeHeader.Elements.ExpandedContent)
        fade(ShadeHeader.Elements.AgentIcon)
        fade(ShadeHeader.Elements.Clock)
        fade(ShadeHeader.Elements.ShadeCarrierGroup)
        fade(Elements.BrightnessSlider)
    }

    fade(Notifications.Elements.HeadsUpPlaceholder)
    fade(Shade.Elements.BackgroundScrim)

    // Ideally, we would want to have the BrightnessSlider start right off-screen and translate
    // down, and have the other elements of the content slide anchored to that. But
    // anchoredTranslate does not support that yet.
    translate(
        Elements.QuickSettingsContent,
        y = -expandedHeaderHeight - BrightnessSliderDimensions.Default.thumbHeight,
    )
    // The notifications stay where they end, below the screen. Without a background they would only
    // cut through the tiles on their way there.
    translate(QuickSettingsScene.Companion.InternalScenes.Edit.rootElementKey, Edge.Top, true)

    // Nothing uncovers the tiles on their way in, so let them fade in over what was there before.
    fractionRange(end = .6f) { fade(Elements.QuickSettingsContent) }
    // By then the notifications of the lock screen have passed the buttons.
    fractionRange(start = .7f) { fade(Elements.FooterActions) }
}

private val DefaultDuration = 500.milliseconds
