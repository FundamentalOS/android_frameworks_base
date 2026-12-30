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

package com.android.systemui.statusbar.chips.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle

/** [text] with all digits replaced by the widest one, that is, as wide as it can ever be. */
@Composable
fun rememberWidestDigits(text: String, style: TextStyle, measurer: TextMeasurer): String {
    val zeros = text.map { if (it.isDigit()) it - it.digitToInt() else it }.joinToString("")
    return remember(zeros, style, measurer) {
        (0..9)
            .map { digit -> zeros.map { if (it.isDigit()) it + digit else it }.joinToString("") }
            .maxBy { measurer.measure(it, style, softWrap = false).size.width }
    }
}

/**
 * Makes a text at least as wide as [widest], see [rememberWidestDigits], so that what is around it
 * does not move when its digits change. The text should be centered.
 */
fun Modifier.atLeastAsWideAs(widest: String, style: TextStyle, measurer: TextMeasurer): Modifier =
    layout { measurable, constraints ->
        val width = measurer.measure(widest, style, softWrap = false).size.width
        val minWidth = width.coerceIn(constraints.minWidth, constraints.maxWidth)
        val placeable = measurable.measure(constraints.copy(minWidth = minWidth))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
