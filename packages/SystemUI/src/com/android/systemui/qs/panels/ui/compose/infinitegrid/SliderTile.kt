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

package com.android.systemui.qs.panels.ui.compose.infinitegrid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import com.android.compose.modifiers.nativeBackgroundBlur
import com.android.compose.modifiers.thenIf
import com.android.compose.ui.graphics.drawInOverlay
import com.android.systemui.brightness.ui.compose.animateMirrorBlurProgress
import com.android.systemui.brightness.ui.compose.animateMirrorContentAlpha
import com.android.systemui.haptics.slider.SeekableSliderTrackerConfig
import com.android.systemui.haptics.slider.SliderHapticFeedbackConfig
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.qs.panels.ui.viewmodel.SliderTileViewModel
import com.android.systemui.res.R
import com.android.systemui.shade.ui.shadePanelColor
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.fundamentalos.ui.component.LocalPanelColors
import org.fundamentalos.ui.foundation.continuous

/**
 * A tile that is filled from below, as far as its level. Dragging changes the level by as much as
 * the finger moves, wherever it is put down.
 *
 * @param isSettled whether there is no transition between scenes.
 */
@Composable
fun SliderTile(
    viewModel: SliderTileViewModel,
    isSettled: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val source = remember { MutableInteractionSource() }
    val haptics =
        rememberViewModel(traceName = "SliderTile-haptics", key = viewModel) {
            viewModel.hapticsViewModelFactory.create(
                source,
                0f..1f,
                Orientation.Vertical,
                SliderHapticFeedbackConfig(maxVelocityToScale = 1f),
                SeekableSliderTrackerConfig(),
            )
        }

    val shown = remember(viewModel) { Animatable(viewModel.level) }
    var dragged by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var drag by remember { mutableIntStateOf(0) }
    val level = { if (isDragging) dragged else shown.value }
    LaunchedEffect(viewModel) {
        // The latest only: a drag that ends stops the animation, which must not stop the collection
        var wasCurrent = false
        snapshotFlow { Triple(isDragging, viewModel.level, viewModel.isLevelCurrent) }
            .collectLatest { (isDragging, level, isCurrent) ->
                // What has changed while the panel was closed is not shown as a movement
                val moves = wasCurrent
                wasCurrent = isCurrent
                if (isDragging) return@collectLatest
                if (moves) shown.animateTo(level) else shown.snapTo(level)
            }
    }

    // What is around the slider is still transparent when the drag ends. The slider stays above it
    // until it is back, or until another slider is dragged and this one fades like the rest.
    var isHeld by remember { mutableStateOf(false) }
    val aroundAlpha by animateMirrorContentAlpha(viewModel.isMirrorShowing)
    val heldAlpha by
        animateFloatAsState(
            targetValue = if (isHeld) 1f else 0f,
            animationSpec = if (isHeld) snap() else spring(),
            label = "heldSliderAlpha",
        )
    if (isHeld) {
        LaunchedEffect(Unit) {
            snapshotFlow { !isDragging && (viewModel.isMirrorShowing || aroundAlpha == 1f) }
                .collect { if (it) isHeld = false }
        }
    }
    val isAbove by remember { derivedStateOf { isHeld || heldAlpha > 0f } }
    val visibleAlpha = { if (isHeld) 1f else maxOf(heldAlpha, aroundAlpha) }

    // As long as the window is not blurred as usual, every slider that can be seen has the blur
    // itself. In a transition between scenes it looks like the other tiles, which have none.
    val blurProgress by animateMirrorBlurProgress(viewModel.isMirrorShowing)
    val blurAlpha = {
        val isWindowBlurred = !viewModel.isMirrorShowing && blurProgress == 1f
        if (isWindowBlurred || !isSettled()) 0f else visibleAlpha()
    }
    val blurRadius = dimensionResource(R.dimen.max_shade_window_blur_radius)
    val cornerRadius = TileStyle.LargeRadius

    fun stop() {
        if (!isDragging) return
        viewModel.onDragStopped(dragged)
        val ended = drag
        scope
            .launch { shown.snapTo(dragged) }
            .invokeOnCompletion {
                // The next drag may have begun meanwhile
                if (ended == drag) isDragging = false
            }
        viewModel.setMirrorShowing(false)
    }
    DisposableEffect(viewModel) { onDispose { stop() } }

    val iconRes by remember(viewModel) { derivedStateOf { viewModel.iconRes(level()) } }
    val label = stringResource(viewModel.labelRes)
    var height by remember { mutableIntStateOf(1) }
    SliderTileContent(
        iconRes,
        level,
        modifier
            .then(
                if (isAbove) Modifier.drawInOverlay().graphicsLayer { alpha = visibleAlpha() }
                else Modifier
            )
            .onSizeChanged { height = it.height }
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(viewModel.level, 0f..1f)
                if (viewModel.isAdjustable) {
                    setProgress {
                        viewModel.onDragStopped(it.coerceIn(0f, 1f))
                        true
                    }
                } else {
                    disabled()
                }
            }
            .thenIf(!viewModel.isAdjustable) {
                Modifier.clickable(interactionSource = null, indication = null) {
                    viewModel.onBlocked()
                }
            }
            .draggable(
                rememberDraggableState {
                    val to = (dragged - it / height).coerceIn(0f, 1f)
                    if (isDragging && to != dragged) {
                        dragged = to
                        haptics.addVelocityDataPoint(to)
                        haptics.onValueChange(to)
                        viewModel.onDrag(to)
                    }
                },
                Orientation.Vertical,
                interactionSource = source,
                onDragStarted = {
                    if (viewModel.isAdjustable) {
                        dragged = shown.value
                        drag++
                        isDragging = true
                        isHeld = true
                        viewModel.setMirrorShowing(true)
                    } else {
                        viewModel.onBlocked()
                    }
                },
                onDragStopped = {
                    if (isDragging) haptics.onValueChangeEnded()
                    stop()
                },
            ),
        panelColor = shadePanelColor(viewModel.isTransparencyEnabled),
        panelAlpha = { if (isAbove) aroundAlpha else 1f },
        alpha = { if (isAbove) visibleAlpha() else 1f },
    ) {
        if (viewModel.isTransparencyEnabled) {
            Spacer(
                Modifier.matchParentSize().nativeBackgroundBlur(cornerRadius, blurAlpha) {
                    blurRadius.roundToPx()
                }
            )
        }
    }
}

/**
 * The slider as a picture. [level] is read when it is drawn, and so is [panelAlpha]: how much is
 * left of the panel behind the slider, which has the [panelColor]. The slider makes up for the
 * rest, so that it always looks the same. [alpha] is that of the slider, if it is not drawn with
 * the panel.
 */
@Composable
fun SliderTileContent(
    iconRes: Int,
    level: () -> Float,
    modifier: Modifier = Modifier,
    fill: Color = colorResource(R.color.qs_tile_active),
    iconOnFill: Color = colorResource(R.color.qs_tile_active_icon),
    panelColor: Color = Color.Transparent,
    panelAlpha: () -> Float = { 1f },
    alpha: () -> Float = { 1f },
    background: @Composable BoxScope.() -> Unit = {},
) {
    val colors = LocalPanelColors.current
    val icon = painterResource(iconRes)
    val radius = TileStyle.LargeRadius
    // Drawn and not clipped with, see backgroundAroundCircle
    val shape = remember(radius) { continuous(radius) }
    Box(
        modifier.fillMaxSize().drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            onDrawBehind {
                val top = size.height * (1f - level())
                val left = panelAlpha()
                val visible = alpha()
                if (left < visible) {
                    // Together with what is left, this is as opaque as the panel
                    val opacity = panelColor.alpha
                    val missing = opacity * (visible - left) / ((1f - opacity * left) * visible)
                    drawOutline(outline, panelColor.copy(alpha = missing))
                }
                drawOutline(outline, colors.control)
                clipRect(top = top) { drawOutline(outline, fill) }
            }
        }
    ) {
        background()
        // The symbol has the colour that belongs to what is behind it, also if that is both
        for ((color, isOnFill) in listOf(colors.ink to false, iconOnFill to true)) {
            Box(
                Modifier.fillMaxSize().drawWithContent {
                    val top = size.height * (1f - level())
                    clipRect(
                        top = if (isOnFill) top else 0f,
                        bottom = if (isOnFill) size.height else top,
                    ) {
                        this@drawWithContent.drawContent()
                    }
                },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    Modifier.padding(bottom = dimensionResource(R.dimen.qs_slider_tile_icon_margin))
                        .size(CommonTileDefaults.SmallTileIconSize),
                    tint = color,
                )
            }
        }
    }
}
