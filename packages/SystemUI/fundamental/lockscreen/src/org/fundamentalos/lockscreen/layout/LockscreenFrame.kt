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

package org.fundamentalos.lockscreen.layout

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import org.fundamentalos.lockscreen.config.LockscreenConfig
import org.fundamentalos.lockscreen.config.WidgetPlace

/** Text size of the date. */
internal const val DATE = 22f

/** How high the clock may be, and whether it goes where the date is otherwise, because it shows that itself. */
data class ClockSpace(val heights: ClosedRange<Dp>, val showsDate: Boolean)

/** Where everything goes, in dp. The lock screen, the editor and every preview use this one. */
class LockscreenFrame(
    val width: Dp, val height: Dp, val sensor: DpRect, statusBar: Dp, config: LockscreenConfig,
    space: ClockSpace,
    /** Keeps the widgets up, also below a stretched clock: the panel needs the bottom. */
    private val rowUp: Boolean = false,
) {
    private val clock = space.heights
    val hasDate = !space.showsDate
    val side = 16.dp
    /** Of a clock below the date. */
    private val usualTop = height * .172f
    val clockTop = if (hasDate) usualTop else height * .131f
    /** The lock is a little closer to what is below it than to the status bar's text. */
    private val statusBottom = statusBar / 2 + 5.5.dp
    private val dateTop = usualTop - 23.dp - DATE.dp * .96f
    val lockY = (statusBottom + if (hasDate) dateTop else clockTop) / 2 + 6.dp
    val dateBaseline = dateTop + DATE.dp * .86f
    /** Without the date, messages are for a moment in place of the lock. */
    val messageBaseline = lockY + DATE.dp * .36f
    val rowHeight = 72.dp
    val gap = 16.dp
    val shortcut = 50.dp
    /** From the sides and from the bottom alike. */
    val shortcutInset = 32.dp
    /** The outer widgets are above the corner buttons. */
    val rowWidth = width - shortcutInset * 2
    val shortcutY = height - shortcutInset - shortcut / 2

    private val hasRow = config.widgets.isNotEmpty()
    val stretches = clock.endInclusive > clock.start
    /** A stretched clock needs the room, so the widgets are at the bottom then. */
    val place = when {
        rowUp -> WidgetPlace.BelowClock
        stretches && config.clockHeight > clock.start.value -> WidgetPlace.Bottom
        else -> config.widgetPlace
    }
    private val rowBelow = hasRow && place == WidgetPlace.BelowClock
    val contentBottom = sensor.top - 16.dp

    /** The clock always leaves room for one notification above the fingerprint sensor. */
    private val room = contentBottom - clockTop - gap - 88.dp - if (hasRow && rowUp) rowHeight + gap else 0.dp
    val maxClock = minOf(clock.endInclusive, room).coerceAtLeast(clock.start)
    val clockHeight = (if (config.clockHeight > 0) config.clockHeight.dp else clock.start)
        .coerceIn(clock.start, maxClock)
    val clockBottom = clockTop + clockHeight

    fun rowTop(place: WidgetPlace) = when (place) {
        // Going there gives the clock its normal height back.
        WidgetPlace.BelowClock -> (if (rowUp) clockBottom else clockTop + clock.start) + gap
        WidgetPlace.Bottom -> shortcutY - shortcut / 2 - 26.dp - rowHeight
    }
    val rowTop = rowTop(place)
    /** The system's media player and notifications go from here to [contentBottom]. */
    val listTop = if (rowBelow) rowTop + rowHeight + gap else clockBottom + gap
}
