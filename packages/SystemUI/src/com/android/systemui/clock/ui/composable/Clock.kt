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

package com.android.systemui.clock.ui.composable

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import com.android.systemui.clock.ui.viewmodel.ClockViewModel

/** As thick as the network type and the battery percentage at the other end of the status bar. */
private val ClockWeight = FontWeight(650)

/** The default font with round ends, as in TextAppearance.StatusBar.Clock. */
private val ClockFont =
    FontFamily(Font(DeviceFontFamilyName("fundamental-sans-rounded"), ClockWeight))

/** Composable for the clock UI that is shown on the top left of the status bar and the shade. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Clock(
    clockViewModel: ClockViewModel,
    textColor: Color,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.bodyMediumEmphasized,
) {
    Text(
        text = clockViewModel.clockTexts.clockText,
        color = textColor,
        style =
            textStyle.copy(
                fontFamily = ClockFont,
                fontWeight = ClockWeight,
                fontFeatureSettings = if (clockViewModel.showSeconds) "tnum" else null,
                letterSpacing = TextUnit.Unspecified,
            ),
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}
