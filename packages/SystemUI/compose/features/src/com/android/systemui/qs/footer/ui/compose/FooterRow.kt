/*
 * Copyright (C) 2027 FundamentalOS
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

package com.android.systemui.qs.footer.ui.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.android.compose.animation.Expandable
import com.android.compose.modifiers.fadedEndEdge
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.compose.modifiers.sysuiResTag
import com.android.systemui.qs.panels.ui.viewmodel.toolbar.EditModeButtonViewModel
import com.android.systemui.res.R
import org.fundamentalos.ui.component.LocalPanelColors
import org.fundamentalos.ui.foundation.PillShape
import org.fundamentalos.ui.foundation.Standard
import org.fundamentalos.ui.foundation.textStyle

/**
 * How far the message has come in. Read it while measuring or drawing, it changes with every frame.
 */
class FooterRowState(private val progress: () -> Float) {
    val messageShown: Float
        get() = progress()

    /**
     * The width of the message once it is there, so that its text need not be fitted again on the
     * way.
     */
    internal var messageWidth = 0
}

/**
 * The button that edits the tiles, what there is to tell, and the other buttons. As long as there
 * is a message, the first button gives up its text for it.
 */
@Composable
fun FooterRow(
    hasMessage: Boolean,
    height: Dp,
    spacing: Dp,
    edit: @Composable (FooterRowState) -> Unit,
    message: @Composable (FooterRowState) -> Unit,
    buttons: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress =
        animateFloatAsState(
            if (hasMessage) 1f else 0f,
            tween(MESSAGE_MILLIS, easing = Standard),
            label = "footerMessage",
        )
    val state = remember { FooterRowState { progress.value } }
    Layout(contents = listOf({ edit(state) }, { message(state) }, buttons), modifier = modifier) {
        (editButton, messages, others),
        constraints ->
        val h = height.roundToPx()
        val gap = spacing.roundToPx()
        val shown = state.messageShown
        val end = others.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        val room = (constraints.maxWidth - end.sumOf { it.width + gap }).coerceAtLeast(0)
        val whole = editButton.maxOfOrNull { it.maxIntrinsicWidth(h) }?.coerceAtMost(room) ?: 0
        val small = minOf(whole, h)
        fun left(edit: Int) = (room - if (edit > 0) edit + gap else 0).coerceAtLeast(0)
        val width = lerp(whole, small, shown)
        val start = editButton.map { it.measure(Constraints.fixed(width, h)) }
        state.messageWidth = left(small)
        val middle = messages.map { it.measure(Constraints.fixed(left(width), h)) }
        layout(constraints.maxWidth, h) {
            start.forEach { it.placeRelative(0, 0) }
            if (shown > 0f) middle.forEach { it.placeRelative(room - it.width, 0) }
            var x = room
            end.forEach {
                x += gap
                it.placeRelative(x, (h - it.height) / 2)
                x += it.width
            }
        }
    }
}

/** Edits the tiles. Only its symbol stays when there is a message beside it. */
@Composable
fun FooterEditButton(
    viewModel: EditModeButtonViewModel,
    state: FooterRowState,
    modifier: Modifier = Modifier,
) {
    val ink = LocalPanelColors.current.ink
    val label = stringResource(R.string.qs_edit_edit_tab)
    Expandable(
        color = colorResource(R.color.shade_footer_button),
        contentColor = ink,
        shape = PillShape,
        onClick = { viewModel.onButtonClick() },
        modifier = modifier.sysuiResTag("qs_edit_mode_button"),
        useModifierBasedImplementation = true,
    ) {
        Row(
            Modifier.fillMaxSize().padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(R.drawable.ic_fundamental_edit),
                // The text is not there for TalkBack once it is transparent
                contentDescription = label,
                // To the middle of what will be a circle
                Modifier.offset { IntOffset((-1.dp * state.messageShown).roundToPx(), 0) }
                    .size(20.dp),
                tint = ink,
            )
            BasicText(
                label,
                // Unbounded, so that only the edge of the button cuts it off
                Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                    .padding(start = 8.dp, end = 20.dp)
                    .graphicsLayer { alpha = (1f - 2 * state.messageShown).coerceAtLeast(0f) }
                    .clearAndSetSemantics {},
                style = textStyle(15f, 600, ink),
                overflow = TextOverflow.Clip,
                softWrap = false,
                maxLines = 1,
            )
        }
    }
}

/**
 * A message in the footer: made as wide as it will be, and cut off by its button until then. Text
 * that is too long for it runs through.
 */
@Composable
fun FooterMessage(
    icon: Icon,
    text: String,
    state: FooterRowState,
    modifier: Modifier = Modifier,
    end: @Composable () -> Unit = {},
) {
    val ink = LocalPanelColors.current.ink
    var textWidth by remember { mutableIntStateOf(0) }
    Row(
        modifier
            .layout { measurable, constraints ->
                val width = maxOf(state.messageWidth, constraints.minWidth)
                val placeable = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                layout(constraints.constrainWidth(width), placeable.height) {
                    placeable.placeRelative(0, 0)
                }
            }
            .padding(start = 13.dp, end = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, Modifier.padding(end = 6.dp).size(20.dp), ink)
        BasicText(
            text,
            Modifier.weight(1f)
                .fadedEndEdge(edgeWidth = 16.dp, showFade = { width -> textWidth > width })
                .basicMarquee(),
            style = textStyle(15f, 600, ink),
            onTextLayout = { textWidth = it.size.width },
            softWrap = false,
            maxLines = 1,
        )
        end()
    }
}

private fun Constraints.constrainWidth(width: Int) = width.coerceIn(minWidth, maxWidth)

private const val MESSAGE_MILLIS = 400
