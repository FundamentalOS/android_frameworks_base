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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.fundamentalos.lockscreen.BatteryInfo
import org.fundamentalos.lockscreen.LockscreenState
import org.fundamentalos.lockscreen.config.Widget
import org.fundamentalos.ui.component.Ring
import org.fundamentalos.ui.foundation.textStyle
import org.fundamentalos.ui.material.material

@Composable
fun WidgetView(w: Widget, state: LockscreenState) = when (w) {
    Widget.Battery -> BatteryWidget(state.battery)
    is Widget.App -> AppWidget(w.component)
    is Widget.Provided -> ProvidedWidget(w, state.content(w.id), state.clock, Modifier.size(w.width, CELL))
}

@Composable
private fun BatteryWidget(b: BatteryInfo) {
    Box(Modifier.size(CELL).material(), Alignment.Center) {
        Ring(b.percent / 100f, Modifier.size(CELL))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText("${b.percent}", style = textStyle(20f, 600))
            if (b.charging) Canvas(Modifier.size(9.dp, 10.dp)) {
                val p = androidx.compose.ui.graphics.Path()
                p.moveTo(size.width * .6f, 0f); p.lineTo(0f, size.height * .58f); p.lineTo(size.width * .45f, size.height * .58f)
                p.lineTo(size.width * .4f, size.height); p.lineTo(size.width, size.height * .4f); p.lineTo(size.width * .55f, size.height * .4f)
                p.close()
                drawPath(p, Color.White)
            }
        }
    }
}

/** The app's symbol cut out of a disc. Only the disc while it is loaded, or if the app is gone. */
@Composable
private fun AppWidget(component: String) {
    val context = LocalAppContext.current ?: LocalContext.current
    val app by remember(context, component) { AppSymbols.of(context, component) }
        .collectAsState(remember(context, component) { AppSymbols.known(context, component) })
    val label = app?.label
    Canvas(Modifier.size(CELL).semantics { if (label != null) contentDescription = label }.material()) {
        drawCircle(Color.White)
        val symbol = app ?: return@Canvas
        // An adaptive icon's layers are half as large again as what is visible of them.
        val s = size.width * symbol.scale
        val a = ((size.width - s) / 2).toInt()
        drawIntoCanvas {
            val cut = android.graphics.Paint().apply { blendMode = android.graphics.BlendMode.DST_OUT }
            it.nativeCanvas.saveLayer(null, cut)
            symbol.drawable.setBounds(a, a, (a + s).toInt(), (a + s).toInt())
            symbol.drawable.draw(it.nativeCanvas)
            it.nativeCanvas.restore()
        }
    }
}
