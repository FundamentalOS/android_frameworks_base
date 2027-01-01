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

package com.android.systemui.shade.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import com.android.systemui.res.R
import org.fundamentalos.ui.component.LocalPanelColors
import org.fundamentalos.ui.component.PanelColors

/** The colour over the blur, behind everything in the shade and the quick settings. */
@Composable
@ReadOnlyComposable
fun shadePanelColor(isTransparencyEnabled: Boolean): Color {
    // Read configuration to invalidate on changes
    LocalConfiguration.current
    // The colours of AOSP lie over the blur and hide most of it. Text needs only some black, or
    // white in the light theme, and the accent colour calms down what is colourful behind it.
    if (isTransparencyEnabled) {
        return colorResource(R.color.shade_scrim_accent)
            .compositeOver(colorResource(R.color.shade_scrim))
    }
    return Color(
        ShadeColors.shadePanel(
            context = LocalContext.current,
            blurSupported = isTransparencyEnabled,
            withScrim = true,
        )
    )
}

/** Lets the shade and the quick settings use the colours that fit the theme. */
@Composable
fun ShadePanelColors(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalPanelColors provides
            if (isSystemInDarkTheme()) PanelColors.Dark else PanelColors.Light,
        content = content,
    )
}
