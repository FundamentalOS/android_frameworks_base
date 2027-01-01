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

package com.android.systemui.shade.highlight.ui.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.shade.highlight.shared.model.ShadeHighlight
import org.fundamentalos.ui.component.LocalPanelColors

/**
 * [highlight] in one line, at the end of the room there is. If that is too little, the title is
 * cut.
 */
@Composable
fun ShadeHighlightLine(
    highlight: ShadeHighlight?,
    style: TextStyle,
    onClick: (ShadeHighlight) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Without the box, the content would be stretched to the whole width
    Box(modifier, contentAlignment = Alignment.CenterEnd) {
        AnimatedContent(
            targetState = highlight,
            transitionSpec = { fadeIn() togetherWith fadeOut() using null },
            contentAlignment = Alignment.CenterEnd,
            // Only the numbers change while it is about the same
            contentKey = { it?.id },
            label = "shadeHighlight",
        ) {
            if (it != null) Content(it, style, onClick)
        }
    }
}

@Composable
private fun Content(
    highlight: ShadeHighlight,
    style: TextStyle,
    onClick: (ShadeHighlight) -> Unit,
) {
    val colors = LocalPanelColors.current
    val secondary = style.copy(color = colors.secondary)
    val description = highlight.contentDescription ?: highlight.title
    Row(
        Modifier.clickable(
                interactionSource = null,
                indication = null,
                enabled = highlight.isClickable,
            ) {
                onClick(highlight)
            }
            .clearAndSetSemantics {
                contentDescription = description
                if (highlight.isClickable) {
                    role = Role.Button
                    onClick {
                        onClick(highlight)
                        true
                    }
                }
            },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f, fill = false),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            highlight.icon?.let { Icon(it, Modifier.size(16.dp), colors.ink) }
            Text(
                highlight.title,
                Modifier.weight(1f, fill = false),
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        highlight.subtitle?.let { Text(it, style = secondary, maxLines = 1) }
        for (detail in highlight.details) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                detail.icon?.let { Icon(it, Modifier.size(12.dp), colors.secondary) }
                Text(detail.text, style = secondary, maxLines = 1)
            }
        }
    }
}
