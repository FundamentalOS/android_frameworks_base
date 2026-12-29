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
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.fundamentalos.lockscreen.LockscreenState
import org.fundamentalos.lockscreen.config.Widget
import org.fundamentalos.lockscreen.layout.LockscreenFrame
import org.fundamentalos.ui.interaction.pressable
import org.fundamentalos.ui.interaction.tap

/** One of the grid's cells is this wide and high. */
val CELL = 66.dp
private val CELL_GAP = 27.dp

val Widget.width get() = CELL * columns + CELL_GAP * (columns - 1)

/** Where the middle of [w] is in the row, from the middle of the row. */
fun List<Widget>.place(w: Widget): Dp {
    var left = 0.dp
    for (o in this) { if (o == w) break; left += o.width + CELL_GAP }
    return left + w.width / 2 - (fold(-CELL_GAP) { sum, o -> sum + o.width + CELL_GAP }) / 2
}

/** A grid of [LockscreenConfig.COLUMNS] cells, about as wide as the digits above; a shorter row is centred. */
@Composable
fun WidgetRow(widgets: List<Widget>, state: LockscreenState, modifier: Modifier = Modifier, onTap: (Widget) -> Unit) {
    val tap by rememberUpdatedState(onTap)
    Box(modifier, Alignment.Center) {
        for (w in widgets) key(w) {
            Box(Modifier.offset(x = widgets.place(w)).width(w.width).pressable(1.08f, onClick = { tap(w) }),
                if (w.columns > 1) Alignment.CenterStart else Alignment.Center) { WidgetView(w, state) }
        }
    }
}

@Composable
fun BoxScope.WidgetsPart(f: LockscreenFrame, state: LockscreenState, onTap: (Widget) -> Unit) {
    if (state.config.widgets.isEmpty()) return
    WidgetRow(state.config.widgets, state, Modifier.align(Alignment.TopCenter).offset(y = f.rowTop).padding(horizontal = f.side)
        .fillMaxWidth().height(f.rowHeight), onTap)
}
