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

package org.fundamentalos.lockscreen

import android.graphics.drawable.Drawable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import org.fundamentalos.lockscreen.clock.ClockState
import org.fundamentalos.lockscreen.clock.ClockStore
import org.fundamentalos.lockscreen.config.LockscreenConfig
import org.fundamentalos.lockscreen.layout.ClockSpace
import org.fundamentalos.lockscreen.part.LockState
import org.fundamentalos.ui.component.Ticker
import org.fundamentalos.ui.icon.Glyph
import org.fundamentalos.widget.WidgetContent

/** What the lock screen shows. SystemUI, the editor and its previews each fill this in. */
@Stable
interface LockscreenState {
    val config: LockscreenConfig
    /** The clocks there are. */
    val clocks: ClockStore
    val clock: ClockState
    val lock: LockState
    /** Null: nothing in that corner. */
    val start: CornerButton?
    val end: CornerButton?
    /** The line of the date also shows messages, if there is a ticker. */
    val ticker: Ticker?
    /** What the app shows in the widget with this id at the moment; null: nothing yet, or nothing at all. */
    fun content(id: String): WidgetContent?
}

/** A corner button as the system describes it. What it does and whether it may is up to the system as well. */
@Immutable
data class CornerButton(
    val id: String,
    /** For TalkBack. */
    val label: String,
    /** Our own symbol; without one the [icon] of the app is drawn. */
    val glyph: Glyph?,
    val icon: Drawable? = null,
)

/** For the LockscreenFrame. */
fun LockscreenState.clockSpace() = clocks.byId(config.clock).let { ClockSpace(it.heights(config.clockSettings), it.showsDate) }
