/*
 * Copyright (C) 2026-2027 FundamentalOS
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.fundamentalos.lockscreen.LockscreenState
import org.fundamentalos.lockscreen.config.Widget
import org.fundamentalos.ui.material.LocalBackdrop
import org.fundamentalos.ui.material.drawMaterial
import org.fundamentalos.ui.material.material
import org.fundamentalos.ui.material.surface

/** [side]: see [alignment]. */
@Composable
fun WidgetView(w: Widget, state: LockscreenState, side: Float = -1f) = when (w) {
    is Widget.App -> AppWidget(w.component)
    is Widget.Provided -> ProvidedWidget(w, state.content(w.id), state.clock, side, Modifier.size(w.width, CELL))
}

/**
 * The app's symbol on a disc. Only the disc while it is loaded, or if the app is gone. The always-on display has no
 * surfaces: there the disc is plain, and the symbol is cut out of it.
 */
@Composable
private fun AppWidget(component: String) {
    val context = LocalAppContext.current ?: LocalContext.current
    val app by remember(context, component) { AppSymbols.of(context, component) }
        .collectAsState(remember(context, component) { AppSymbols.known(context, component) })
    val label = app?.label
    val backdrop = LocalBackdrop.current
    val symbol: DrawScope.() -> Unit = {
        app?.let { symbol ->
            val s = size.width * symbol.scale
            val a = ((size.width - s) / 2).toInt()
            symbol.drawable.setBounds(a, a, (a + s).toInt(), (a + s).toInt())
            drawIntoCanvas { symbol.drawable.draw(it.nativeCanvas) }
        }
    }
    Box(Modifier.size(CELL).surface(CircleShape).semantics { if (label != null) contentDescription = label }) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = (1 - 2 * backdrop.doze()).coerceAtLeast(0f) }.material(), symbol)
        Box(Modifier.fillMaxSize().graphicsLayer {
            alpha = DISC * (2 * backdrop.doze() - 1).coerceAtLeast(0f)
            compositingStrategy = CompositingStrategy.Offscreen
        }.drawWithContent {
            drawContent()
            drawIntoCanvas { it.withSaveLayer(size.toRect(), CUT) { symbol() } }
        }.drawMaterial { drawCircle(it) })
    }
}

private val CUT = Paint().apply { blendMode = BlendMode.DstOut }

/** The disc is a large area next to thin lines and letters, so it is darker than these. */
private const val DISC = .7f
