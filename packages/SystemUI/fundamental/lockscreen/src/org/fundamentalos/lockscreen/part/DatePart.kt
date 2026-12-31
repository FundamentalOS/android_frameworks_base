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

package org.fundamentalos.lockscreen.part

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.fundamentalos.lockscreen.LockscreenState
import org.fundamentalos.lockscreen.layout.DATE
import org.fundamentalos.lockscreen.layout.LockscreenFrame
import org.fundamentalos.ui.component.TickerLine

/** The date, with the lunar calendar where the user wants it. For a moment it also shows messages. */
@Composable
fun BoxScope.DatePart(f: LockscreenFrame, state: LockscreenState) {
    val place = Modifier.align(Alignment.TopCenter).padding(horizontal = f.side)
    // It is gone before the outline of the next clock gets there.
    AnimatedVisibility(f.hasDate, place, fadeIn(tween(220, 60)), fadeOut(tween(100))) {
        TickerLine(state.ticker, dateText(state), f.dateBaseline, DATE, Modifier)
    }
    if (!f.hasDate) TickerLine(state.ticker, "", f.messageBaseline, DATE, place)
}

@Composable
internal fun dateText(state: LockscreenState): String {
    val locale = Locale.getDefault()
    val today = state.clock.minute().toLocalDate()
    val (solar, lunar) = remember(locale, today) {
        fun format(skeleton: String) =
            today.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
        format("MMMMdEEEE") to lunarDate(today, locale)?.let { format("MMMMdEEE") + " · " + it }
    }
    return lunar?.takeIf { state.config.lunar } ?: solar
}
