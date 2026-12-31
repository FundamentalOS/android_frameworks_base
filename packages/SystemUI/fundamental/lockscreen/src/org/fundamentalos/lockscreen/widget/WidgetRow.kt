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

package org.fundamentalos.lockscreen.widget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import org.fundamentalos.lockscreen.LockscreenState
import org.fundamentalos.lockscreen.config.LockscreenConfig
import org.fundamentalos.lockscreen.config.Widget
import org.fundamentalos.lockscreen.layout.LockscreenFrame
import org.fundamentalos.ui.interaction.pressable

/** A round widget is this wide and high. */
val CELL = 58.dp
private val GAP = 32.dp
/** How far a full row may go beyond the corner buttons on each side. */
private val REACH = 24.dp
private val WIDE = CELL * 2 + GAP

val Widget.width get() = if (columns > 1) WIDE else CELL

/** Where the middle of [w] is in a row [room] wide, from the middle of it. A row that is full reaches from one side to the other. */
fun List<Widget>.place(w: Widget, room: Dp): Dp {
    val isFull = sumOf(Widget::columns) >= LockscreenConfig.COLUMNS
    val widths = fold(0.dp) { sum, o -> sum + o.width }
    // A narrow screen, or a large display size: closer together, but not over the edge.
    val gap = if (size > 1) ((room + REACH * 2 - widths) / (size - 1)).coerceIn(0.dp, GAP) else GAP
    val left = (room - widths - gap * (size - 1)).coerceAtLeast(0.dp)
    // What is left goes beside the wide widgets, so that the round ones stay together.
    val joints = zipWithNext { a, b -> a.columns > 1 || b.columns > 1 }
    val wide = joints.count { it }
    val gaps = joints.map { gap + if (!isFull || wide > 0 && !it) 0.dp else left / (if (wide > 0) wide else joints.size) }
    val i = indexOf(w)
    var x = 0.dp
    for (j in 0 until i) x += this[j].width + gaps[j]
    val all = widths + gaps.fold(0.dp) { sum, g -> sum + g }
    return x + w.width / 2 - all / 2
}

/** Which way the parts of [w] go, from -1 for the start to 1 for the end: outwards at the ends of the row. */
fun List<Widget>.alignment(w: Widget): Float = when {
    size == 1 -> 0f
    w == first() -> -1f
    w == last() -> 1f
    else -> 0f
}

/** A row of up to [LockscreenConfig.COLUMNS] columns; one that is not full is centred. */
@Composable
fun BoxScope.WidgetsPart(f: LockscreenFrame, state: LockscreenState, onTap: (Widget) -> Unit) {
    val widgets = state.config.widgets
    if (widgets.isEmpty()) return
    val tap by rememberUpdatedState(onTap)
    Box(Modifier.align(Alignment.TopCenter).offset(y = f.rowTop).padding(horizontal = f.shortcutInset).fillMaxWidth().height(f.rowHeight),
        Alignment.Center) {
        for (w in widgets) key(w) {
            Box(Modifier.offset(x = widgets.place(w, f.rowWidth)).width(w.width).pressable(1.08f, onClick = { tap(w) }),
                Alignment.Center) { WidgetView(w, state, widgets.alignment(w)) }
        }
    }
}
