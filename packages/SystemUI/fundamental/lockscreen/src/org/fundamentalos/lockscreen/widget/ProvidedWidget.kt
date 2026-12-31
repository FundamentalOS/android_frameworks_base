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

import android.content.Context
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.delay
import org.fundamentalos.lockscreen.R
import org.fundamentalos.lockscreen.clock.ClockState
import org.fundamentalos.lockscreen.config.Widget
import org.fundamentalos.ui.component.Bar
import org.fundamentalos.ui.component.Ring
import org.fundamentalos.ui.foundation.capitals
import org.fundamentalos.ui.foundation.textStyle
import org.fundamentalos.ui.icon.LineIcon
import org.fundamentalos.ui.material.Material
import org.fundamentalos.ui.material.material
import org.fundamentalos.widget.BarNode
import org.fundamentalos.widget.ColumnNode
import org.fundamentalos.widget.Frame
import org.fundamentalos.widget.IconNode
import org.fundamentalos.widget.LineNode
import org.fundamentalos.widget.RingNode
import org.fundamentalos.widget.RowNode
import org.fundamentalos.widget.StackNode
import org.fundamentalos.widget.TextNode
import org.fundamentalos.widget.WidgetAlign
import org.fundamentalos.widget.WidgetContent
import org.fundamentalos.widget.WidgetLayout
import org.fundamentalos.widget.WidgetNode

/** How long a widget may stay empty before it says that it has nothing to show. */
private const val PATIENCE = 1000L
private const val FADE = 300

/** Draws what the provider describes, in the material, towards [side]: see [alignment]. If there is nothing that can be drawn, the widget keeps its place and says so. */
@Composable
internal fun ProvidedWidget(w: Widget.Provided, content: WidgetContent?, clock: ClockState, side: Float, modifier: Modifier = Modifier) {
    val read = remember(content?.layout) { content?.let { WidgetLayout.fromJson(it.layout) }?.takeIf(::canDraw) }
    val root = read.takeIf { content != null && content.validUntil !in 1..clock.millis() }
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val placeholder = remember(w, configuration) { placeholder(context, w) }

    // Whoever has just been asked gets a moment to answer, so that the placeholder does not flash at each wake.
    var waiting by remember(w) { mutableStateOf(root == null) }
    LaunchedEffect(w, root == null) {
        if (root == null && waiting) delay(PATIENCE)
        waiting = false
    }
    // What was there before goes at once and only the new part fades in: it may be gone because the phone was locked.
    val shown by animateFloatAsState(if (root != null) 1f else 0f, tween(FADE))
    val rest by animateFloatAsState(if (root == null && !waiting) 1f else 0f, tween(FADE))
    val at = animateFloatAsState(side, spring(.8f, 500f))
    val auto = remember { Auto { at.value } }
    val text = if (root != null) content!!.description else placeholder.description
    val hasSecondary = remember(root, placeholder) { placeholder.root.hasSecondary() || root?.hasSecondary() == true }
    Box(modifier.clearAndSetSemantics { contentDescription = text }) {
        // Each material is one layer. Both have all of the widget in them, so that everything is in the same place.
        for (secondary in if (hasSecondary) listOf(false, true) else listOf(false)) {
            Box(Modifier.fillMaxSize().material(if (secondary) Material.Secondary else Material.Primary),
                if (w.columns > 1) auto else Alignment.Center) {
                if (rest > 0) Box(Modifier.fade { rest }) { Node(placeholder.root, clock, auto, secondary) }
                if (root != null) Box(Modifier.fade { shown }) { Node(root, clock, auto, secondary) }
            }
        }
    }
}

private fun WidgetNode.hasSecondary(): Boolean = when (this) {
    is RowNode -> children.any { it.hasSecondary() }
    is ColumnNode -> children.any { it.hasSecondary() }
    is StackNode -> children.any { it.hasSecondary() }
    else -> secondary
}

/** [side] goes from -1, the start, to 1, the end. It is only read during layout. */
private class Auto(val side: () -> Float) : Alignment, Alignment.Horizontal {
    override fun align(size: IntSize, space: IntSize, layoutDirection: LayoutDirection) =
        BiasAlignment(side(), 0f).align(size, space, layoutDirection)

    override fun align(size: Int, space: Int, layoutDirection: LayoutDirection) =
        BiasAlignment.Horizontal(side()).align(size, space, layoutDirection)
}

/** Without a layer of its own, which would cut off what stands out. */
private fun Modifier.fade(alpha: () -> Float) =
    graphicsLayer { this.alpha = alpha(); compositingStrategy = CompositingStrategy.ModulateAlpha }

private class Placeholder(val root: WidgetNode, val description: String)

/** Knows nothing about the widget: an app that has no data says so in its own way. */
private fun placeholder(context: Context, w: Widget.Provided) =
    Placeholder(TextNode("--", if (w.columns > 1) 38f else 24f, 400), context.getString(R.string.fundamental_widget_unavailable))

/**
 * Stands in for [content] while nobody but the owner of the phone may see that. A tap still opens it, after unlocking.
 * [name] is what the app calls the widget.
 */
fun hiddenContent(context: Context, w: Widget.Provided, name: String, content: WidgetContent): WidgetContent {
    val hint = context.getString(R.string.fundamental_widget_locked)
    return WidgetContent().apply {
        layout = WidgetLayout.toJson(
            if (w.columns > 1) ColumnNode(listOf(TextNode(name, 15f, 600), TextNode(hint, 15f, 500, secondary = true)), gap = 7.4f, align = WidgetAlign.Auto)
            else TextNode("--", 24f, 400))
        description = "$name, $hint"
        open = content.open
        validUntil = content.validUntil
    }
}

/** A path with a mistake in it would only fail while it is drawn. */
private fun canDraw(n: WidgetNode): Boolean = when (n) {
    is IconNode -> try {
        n.paths.forEach { PathParser().parsePathString(it.removePrefix("!")).toPath() }
        true
    } catch (_: RuntimeException) {
        false
    }
    is RowNode -> n.children.all(::canDraw)
    is ColumnNode -> n.children.all(::canDraw)
    is StackNode -> n.children.all(::canDraw)
    is TextNode, is LineNode, is RingNode, is BarNode -> true
}

private fun ClockState.millis() = minute().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Only draws what is [secondary], or only what is not. The rest keeps its place. */
@Composable
private fun Node(n: WidgetNode, clock: ClockState, auto: Alignment.Horizontal, secondary: Boolean) {
    val isGroup = n is RowNode || n is ColumnNode || n is StackNode
    val m = Modifier.then(if (n.alpha < 1) Modifier.fade { n.alpha } else Modifier)
        .then(if (isGroup || n.secondary == secondary) Modifier else Modifier.drawWithContent {}).frame(n.frame)
    val horizontal = { a: WidgetAlign -> when (a) { WidgetAlign.Start -> Alignment.Start; WidgetAlign.Center -> Alignment.CenterHorizontally; WidgetAlign.End -> Alignment.End; WidgetAlign.Auto -> auto } }
    val vertical = { a: WidgetAlign -> when (a) { WidgetAlign.Start -> Alignment.Top; WidgetAlign.Center, WidgetAlign.Auto -> Alignment.CenterVertically; WidgetAlign.End -> Alignment.Bottom } }
    when (n) {
        is TextNode -> BasicText(n.until?.let { remaining(clock.millis(), it) } ?: n.text, m.capitals(n.size),
            textStyle(n.size, n.weight), maxLines = n.lines, overflow = TextOverflow.Ellipsis, autoSize = Fitting(n.size))
        is IconNode -> LineIcon(n.paths, m.exactly(n.size), stroke = n.stroke)
        is LineNode -> Box(m.fillMaxSize().background(Color.White, CircleShape))
        is RingNode -> Ring(n.value, m, n.stroke.dp, n.gap)
        is BarNode -> Bar(n.value, if (n.frame.width == null) m.fillMaxWidth() else m)
        is RowNode -> Row(m, if (n.spread) Arrangement.SpaceBetween else Arrangement.spacedBy(n.gap.dp), vertical(n.align)) {
            for (c in n.children) Node(c, clock, auto, secondary)
        }
        is ColumnNode -> Column(m, if (n.spread) Arrangement.SpaceBetween else Arrangement.spacedBy(n.gap.dp), horizontal(n.align)) {
            for (c in n.children) Node(c, clock, auto, secondary)
        }
        is StackNode -> Box(m, Alignment.Center) { for (c in n.children) Node(c, clock, auto, secondary) }
    }
}

/** Text that is only a little too long gets smaller, so that all of it can be read. Longer text keeps its size and is cut. */
private data class Fitting(val size: Float) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        SIZES.firstOrNull { !performLayout(constraints, text, (size * it).sp).isCut() }.let { (size * (it ?: 1f)).sp }

    private fun TextLayoutResult.isCut() = hasVisualOverflow || isLineEllipsized(lineCount - 1)

    private companion object {
        val SIZES = listOf(1f, .95f, .9f, .85f)
    }
}

/** See [Frame]: a given width or height includes the margins. Like the parts of a row, left and right change places where one reads from the right. */
private fun Modifier.frame(f: Frame) = layout { measurable, c ->
    val x = (f.left + f.right).dp.roundToPx()
    val y = (f.top + f.bottom).dp.roundToPx()
    fun inside(given: Float?, max: Int, margin: Int): Pair<Int, Int> =
        if (given != null) given.dp.roundToPx().let { (it - margin).coerceAtLeast(0) }.let { it to it }
        else 0 to if (max == Constraints.Infinity) max else (max - margin).coerceAtLeast(0)
    val (minW, maxW) = inside(f.width, c.maxWidth, x)
    val (minH, maxH) = inside(f.height, c.maxHeight, y)
    val p = measurable.measure(Constraints(minW, maxW, minH, maxH))
    layout((p.width + x).coerceAtLeast(0), (p.height + y).coerceAtLeast(0)) { p.placeRelative(f.left.dp.roundToPx(), f.top.dp.roundToPx()) }
}

/** As large as it says, in the middle of the room it is given, even if that is smaller. */
private fun Modifier.exactly(size: Float) = layout { measurable, c ->
    val s = size.dp.roundToPx()
    val p = measurable.measure(Constraints.fixed(s, s))
    val w = if (c.hasFixedWidth) c.maxWidth else s
    val h = if (c.hasFixedHeight) c.maxHeight else s
    layout(w, h) { p.place((w - s) / 2, (h - s) / 2) }
}

/** The time left in the language of the system, such as "1h 20m". */
private fun remaining(now: Long, until: Long): String {
    // The clock stands still for a minute, so only whole ones can be compared. The last one has not passed before its end.
    val minutes = (until / 60_000 - now / 60_000).coerceAtLeast(if (until > now) 1 else 0)
    val parts = buildList {
        if (minutes >= 60) add(Measure(minutes / 60, MeasureUnit.HOUR))
        if (minutes < 60 || minutes % 60 > 0) add(Measure(minutes % 60, MeasureUnit.MINUTE))
    }
    return MeasureFormat.getInstance(Locale.getDefault(), MeasureFormat.FormatWidth.NARROW).formatMeasures(*parts.toTypedArray())
}
