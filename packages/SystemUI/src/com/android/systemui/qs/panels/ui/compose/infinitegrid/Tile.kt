/*
 * Copyright (C) 2024 The Android Open Source Project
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

@file:OptIn(ExperimentalFoundationApi::class)

package com.android.systemui.qs.panels.ui.compose.infinitegrid

import android.content.Context
import android.content.res.Resources
import android.os.Trace
import android.service.quicksettings.Tile.STATE_ACTIVE
import android.service.quicksettings.Tile.STATE_INACTIVE
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.trace
import com.android.compose.animation.Expandable
import com.android.compose.animation.ExpandableController
import com.android.compose.animation.rememberExpandableController
import com.android.compose.animation.scene.ContentScope
import com.android.compose.modifiers.thenIf
import com.android.mechanics.compose.modifier.verticalFadeContentReveal
import com.android.mechanics.compose.modifier.verticalTactileSurfaceReveal
import com.android.mechanics.effects.VerticalTactileSurfaceRevealEffect
import com.android.systemui.Flags
import com.android.systemui.animation.Expandable
import com.android.systemui.animation.TransitionAnimator.Companion.dynamicTargetResolutionEnabled
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.common.ui.compose.gestures.handleMouseClick
import com.android.systemui.compose.modifiers.sysuiResTag
import com.android.systemui.haptics.msdl.qs.TileHapticsViewModel
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.qs.flags.QsDetailedView
import com.android.systemui.qs.panels.ui.compose.Tooltip
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.TileHeight
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.longPressLabelMoreDetails
import com.android.systemui.qs.panels.ui.compose.infinitegrid.CommonTileDefaults.longPressLabelSettings
import com.android.systemui.qs.panels.ui.viewmodel.AccessibilityUiState
import com.android.systemui.qs.panels.ui.viewmodel.DetailsViewModel
import com.android.systemui.qs.panels.ui.viewmodel.IconProvider
import com.android.systemui.qs.panels.ui.viewmodel.TileUiState
import com.android.systemui.qs.panels.ui.viewmodel.TileViewModel
import com.android.systemui.qs.panels.ui.viewmodel.toIconProvider
import com.android.systemui.qs.panels.ui.viewmodel.toUiState
import com.android.systemui.qs.pipeline.shared.TileSpec
import com.android.systemui.qs.tileimpl.QSTileImpl
import com.android.systemui.qs.tunable.qsTileRevealTunableAsState
import com.android.systemui.res.R
import org.fundamentalos.ui.component.LocalPanelColors
import platform.test.motion.compose.values.MotionTestValueKey
import platform.test.motion.compose.values.motionTestValues

private val TileViewModel.traceName
    get() = spec.toString().takeLast(Trace.MAX_SECTION_NAME_LEN)

/**
 * This composable function is responsible for rendering a tile based on the provided
 * [TileViewModel]. It handles different states of the tile (e.g., available, unavailable),
 * interactions (click, long click), and visual styles (icon only or large tile).
 *
 * @param tile The [TileViewModel] containing the data and logic for the tile.
 * @param iconOnly A boolean indicating whether to display only the icon of the tile or the full
 *   tile content (false for large tiles).
 * @param corners The radii of the corners of the tile while it is not a circle.
 * @param squishiness The float value representing the current squishiness factor of the tile, used
 *   for animations.
 * @param tileHapticsViewModelFactory A factory for creating a [TileHapticsViewModel] instance, used
 *   for haptic feedback.
 * @param modifier An optional [Modifier] to be applied to the root composable of the tile.
 * @param isVisible Whether the tile is currently visible. Defaults to true.
 * @param requestToggleTextFeedback A lambda function that is invoked when a toggleable icon only
 *   tile is clicked, used to request the feedback text.
 * @param detailsViewModel An optional [DetailsViewModel] used to handle navigation to a detailed
 *   view when a tile is clicked, if applicable.
 * @param enableRevealEffect If `true`, the tiles will animate using the reveal animation.
 */
@Composable
fun ContentScope.Tile(
    tile: TileViewModel,
    iconOnly: Boolean,
    corners: () -> TileCorners,
    squishiness: () -> Float,
    tileHapticsViewModelFactory: TileHapticsViewModel.Factory,
    modifier: Modifier = Modifier,
    isVisible: () -> Boolean = { true },
    requestToggleTextFeedback: (TileSpec) -> Unit = {},
    detailsViewModel: DetailsViewModel?,
    enableRevealEffect: Boolean = false,
) {
    trace(tile.traceName) {
        val resources = resources()

        /*
         * Use produce state because [QSTile.State] doesn't have well defined equals (due to
         * inheritance). This way, even if tile.state changes, uiState may not change and lead to
         * recomposition.
         */
        val uiState by
            produceState(tile.currentState.toUiState(resources), tile, resources) {
                tile.state.collect { value = it.toUiState(resources) }
            }
        val isClickable = uiState.handlesMainClick

        val icon by
            produceState(tile.currentState.toIconProvider(), tile) {
                tile.state.collect { value = it.toIconProvider() }
            }

        val colors = TileDefaults.getColorForState(uiState, iconOnly)
        val hapticsViewModel: TileHapticsViewModel =
            rememberViewModel(traceName = "TileHapticsViewModel") {
                tileHapticsViewModelFactory.create(tile)
            }

        // TODO(b/361789146): Draw the shapes instead of clipping
        val tileShape = TileDefaults.animateTileShape(uiState, iconOnly, corners)
        val animatedColor by animateColorAsState(colors.background, label = "QSTileBackgroundColor")
        val isDualTarget = uiState.handlesToggleClick
        val interactionSource = remember { MutableInteractionSource() }

        val surfaceRevealModifier: Modifier
        val contentRevealModifier: Modifier
        if (enableRevealEffect) {
            val animatedCornerRadius by animateDpAsState(TileDefaults.tileRadius(iconOnly))

            val tunable by qsTileRevealTunableAsState()
            surfaceRevealModifier =
                Modifier.verticalTactileSurfaceReveal(
                    effectSpec =
                        remember(tunable) {
                            VerticalTactileSurfaceRevealEffect(
                                maxCornerSize = { animatedCornerRadius },
                                guaranteeDistance = tunable.guaranteeDistanceDp.dp,
                                phase1HeightMin = tunable.phase1HeightMinDp.dp,
                                phase1MarginX = tunable.phase1MarginXDp.dp,
                                phase1FractionalInput = tunable.phase1FractionalInput,
                                phase2HeightPercentStart = tunable.phase2HeightPercentStart,
                                phase2FractionalInput = tunable.phase2FractionalInput,
                            )
                        },
                    label = tile.traceName,
                )

            contentRevealModifier = Modifier.verticalFadeContentReveal(label = tile.traceName)
        } else {
            surfaceRevealModifier = Modifier
            contentRevealModifier = Modifier
        }

        val expandable =
            if (dynamicTargetResolutionEnabled()) tile.expandable
            else remember { Expandable.empty() }
        Tooltip(
            text = uiState.label,
            modifier = modifier,
            enabled = Flags.enableQsTileTooltips(),
        ) { modifier ->
            // A large tile has a hole, which it draws itself. Not while it grows into a dialog or
            // an
            // app: there is more to fill then than the tile.
            var currentController by remember { mutableStateOf<ExpandableController?>(null) }
            val drawsBackground = { !iconOnly && currentController?.isAnimating != true }
            val controller =
                rememberExpandableController(
                    color = { if (drawsBackground()) Color.Transparent else animatedColor },
                    shape = tileShape,
                )
            SideEffect { currentController = controller }
            TileExpandable(
                expandable = expandable,
                controller = controller,
                shape = tileShape,
                squishiness = squishiness,
                hapticsViewModel = hapticsViewModel,
                modifier =
                    modifier
                        .then(surfaceRevealModifier)
                        .indication(
                            interactionSource = interactionSource,
                            indication =
                                ripple(
                                    focusRingShape = tileShape,
                                    enablePressIndication = false,
                                    enableHoverIndication = false,
                                    enableDragIndication = false,
                                ),
                        )
                        .sysuiResTag("tile_expandable")
                        .fillMaxWidth()
                        .growOnPress(interactionSource),
            ) { expandable ->
                // Use main click on long press for small, available dual target tiles.
                // Open settings otherwise.
                val useLongClickToSettings = !(iconOnly && isDualTarget && isClickable)
                val longClick: (() -> Unit)? =
                    {
                            hapticsViewModel.setTileInteractionState(
                                TileHapticsViewModel.TileInteractionState.LONG_CLICKED
                            )

                            if (useLongClickToSettings) {
                                tile.settingsClick(expandable)
                            } else {
                                val hasDetails =
                                    QsDetailedView.isEnabled &&
                                        detailsViewModel?.onTileClicked(tile.spec) == true
                                if (!hasDetails) {
                                    tile.mainClick(expandable)
                                }
                            }
                        }
                        .takeIf { !useLongClickToSettings || uiState.handlesSettingsClick }

                val isTileEnabled = isClickable || longClick != null
                TileContainer(
                    interactionSource = interactionSource,
                    onClick = onClick@{
                            if (!isClickable) return@onClick

                            if (iconOnly && isDualTarget) {
                                tile.toggleClick()
                            } else {
                                val hasDetails =
                                    QsDetailedView.isEnabled &&
                                        detailsViewModel?.onTileClicked(tile.spec) == true
                                if (hasDetails) return@onClick

                                // For those tile's who doesn't have a detailed view, process with
                                // their `onClick` behavior.
                                tile.mainClick(expandable)
                            }

                            // Side effects of the click
                            hapticsViewModel.setTileInteractionState(
                                TileHapticsViewModel.TileInteractionState.CLICKED
                            )

                            if (uiState.isToggleable && iconOnly) {
                                // And show footer text feedback for icons
                                requestToggleTextFeedback(tile.spec)
                            }
                        },
                    onLongClick = longClick,
                    shape = tileShape,
                    accessibilityUiState = uiState.accessibilityUiState,
                    iconOnly = iconOnly,
                    isDualTarget = isDualTarget,
                    enabled = isTileEnabled,
                    modifier =
                        if (iconOnly) {
                            Modifier
                        } else {
                            Modifier.backgroundAroundCircle(
                                tileShape,
                                CommonTileDefaults.StartPadding,
                            ) {
                                if (drawsBackground()) animatedColor else Color.Transparent
                            }
                        },
                ) {
                    val iconProvider: Context.() -> Icon = { getTileIcon(icon = icon) }
                    if (iconOnly) {
                        SmallTileContent(
                            iconProvider = iconProvider,
                            color = colors.icon,
                            modifier = contentRevealModifier,
                        )
                    } else {
                        val secondaryClick: (() -> Unit)? =
                            {
                                    hapticsViewModel.setTileInteractionState(
                                        TileHapticsViewModel.TileInteractionState.CLICKED
                                    )
                                    tile.toggleClick()
                                }
                                .takeIf { isDualTarget }
                        LargeTileContent(
                            label = uiState.label,
                            secondaryLabel = uiState.secondaryLabel,
                            iconProvider = iconProvider,
                            sideDrawable = uiState.sideDrawable,
                            colors = colors,
                            toggleClick = secondaryClick,
                            onLongClick = longClick,
                            accessibilityUiState = uiState.accessibilityUiState,
                            squishiness = squishiness,
                            isVisible = isVisible,
                            modifier =
                                contentRevealModifier.largeTilePadding(
                                    isDualTarget = uiState.handlesSettingsClick
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TileExpandable(
    expandable: Expandable,
    controller: ExpandableController,
    shape: Shape,
    squishiness: () -> Float,
    hapticsViewModel: TileHapticsViewModel?,
    modifier: Modifier = Modifier,
    content: @Composable (Expandable) -> Unit,
) {
    Expandable(
        expandable = expandable,
        controller = controller,
        modifier =
            modifier
                // Nothing but the ripple gets to the corners, which has a clip of its own, unless
                // the
                // tile is squished
                .graphicsLayer {
                    if (squishiness() < 1f) {
                        this.shape = shape
                        clip = true
                    }
                }
                .motionTestValues { squishiness() exportAs TileMotionTestKeys.Squishness }
                .verticalSquish(squishiness),
        useModifierBasedImplementation = true,
    ) {
        content(hapticsViewModel?.createStateAwareExpandable(it) ?: it)
    }
}

@Composable
fun TileContainer(
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    shape: Shape,
    accessibilityUiState: AccessibilityUiState,
    iconOnly: Boolean,
    isDualTarget: Boolean,
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.Center,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .tileCombinedClickable(
                    onClick = onClick ?: {},
                    onLongClick = onLongClick,
                    accessibilityUiState = accessibilityUiState,
                    iconOnly = iconOnly,
                    isDualTarget = isDualTarget,
                    interactionSource = interactionSource,
                    enabled = enabled,
                )
                .tileTestTag(iconOnly),
        contentAlignment = contentAlignment,
    ) {
        content()
        // Not clipped as long as there is nothing to draw
        Spacer(
            Modifier.matchParentSize()
                .clip(shape)
                .indication(interactionSource, LocalIndication.current)
        )
    }
}

@Composable
fun SmallStaticTile(
    uiState: TileUiState,
    iconProvider: IconProvider,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val colors = TileDefaults.getColorForState(uiState = uiState, iconOnly = true)

    Box(
        modifier
            .clip(TileDefaults.animateTileShape(uiState, iconOnly = true))
            .background(colors.background)
            .size(TileHeight)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        SmallTileContent(
            iconProvider = { getTileIcon(icon = iconProvider) },
            color = colors.icon,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

@Composable
fun LargeStaticTile(
    uiState: TileUiState,
    iconProvider: IconProvider,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val colors = TileDefaults.getColorForState(uiState = uiState, iconOnly = false)
    val shape = TileDefaults.animateTileShape(uiState, iconOnly = false)

    Box(
        modifier
            .clip(shape)
            .height(TileHeight)
            .backgroundAroundCircle(shape, CommonTileDefaults.StartPadding) { colors.background }
            .clickable(onClick = onClick)
            .largeTilePadding(),
        contentAlignment = Alignment.Center,
    ) {
        LargeTileContent(
            label = uiState.label,
            secondaryLabel = "",
            iconProvider = { getTileIcon(icon = iconProvider) },
            sideDrawable = null,
            colors = colors,
            squishiness = { 1f },
        )
    }
}

private fun Context.getTileIcon(icon: IconProvider): Icon {
    return icon.icon?.let {
        if (it is QSTileImpl.ResourceIcon) {
            Icon.Resource(it.resId, null)
        } else {
            Icon.Loaded(it.getDrawable(this), null)
        }
    } ?: Icon.Resource(R.drawable.ic_error_outline, null)
}

fun tileHorizontalArrangement(): Arrangement.Horizontal {
    return spacedBy(space = CommonTileDefaults.LabelStartPadding, alignment = Alignment.Start)
}

@Composable
fun Modifier.tileCombinedClickable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    accessibilityUiState: AccessibilityUiState,
    interactionSource: MutableInteractionSource?,
    iconOnly: Boolean,
    isDualTarget: Boolean,
    enabled: Boolean = true,
): Modifier {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentEnabled by rememberUpdatedState(enabled)
    val longPressLabel =
        if (iconOnly && isDualTarget) longPressLabelMoreDetails() else longPressLabelSettings()

    return this.combinedClickable(
            indication = null, // Drawn separately
            onClick = onClick,
            onLongClick = onLongClick,
            onClickLabel = accessibilityUiState.clickLabel,
            onLongClickLabel = longPressLabel,
            hapticFeedbackEnabled = false, // Haptics handled separately
            interactionSource = interactionSource,
            enabled = enabled,
        )
        .thenIf(Flags.qsInterceptMouseClicks()) {
            Modifier.pointerInput(Unit) {
                handleMouseClick(
                    onPrimaryClick = {
                        if (currentEnabled) {
                            currentOnClick()
                        }
                    },
                    onSecondaryClick = {
                        if (currentEnabled) {
                            currentOnLongClick?.invoke()
                        }
                    },
                )
            }
        }
        .semantics {
            val accessibilityRole =
                if (iconOnly && isDualTarget) {
                    Role.Switch
                } else {
                    accessibilityUiState.accessibilityRole
                }
            if (accessibilityRole == Role.Switch) {
                accessibilityUiState.toggleableState?.let { toggleableState = it }
            }
            role = accessibilityRole
            stateDescription = accessibilityUiState.stateDescription
        }
        .thenIf(iconOnly) {
            Modifier.semantics { contentDescription = accessibilityUiState.contentDescription }
        }
}

data class TileColors(
    val background: Color,
    val iconBackground: Color,
    val label: Color,
    val secondaryLabel: Color,
    val icon: Color,
)

@VisibleForTesting
object TileMotionTestKeys {
    val Squishness = MotionTestValueKey<Float>("tile_squishiness")
}

private object TileDefaults {
    /** Only the circle of a large tile tells whether it is on, a small one is a circle itself. */
    @Composable
    @ReadOnlyComposable
    fun getColorForState(uiState: TileUiState, iconOnly: Boolean): TileColors {
        val colors = LocalPanelColors.current
        val isActive = uiState.visualState == STATE_ACTIVE
        val active = colorResource(R.color.qs_tile_active)
        val result =
            TileColors(
                background = if (isActive && iconOnly) active else colors.control,
                iconBackground = if (isActive && !iconOnly) active else Color.Transparent,
                label = colors.ink,
                secondaryLabel = colors.secondary,
                icon = if (isActive) colorResource(R.color.qs_tile_active_icon) else colors.ink,
            )
        return if (isActive || uiState.visualState == STATE_INACTIVE) result else result.faded()
    }

    private fun TileColors.faded(): TileColors {
        fun Color.fade() = copy(alpha = alpha * UNAVAILABLE_ALPHA)
        return TileColors(
            background.fade(),
            iconBackground.fade(),
            label.fade(),
            secondaryLabel.fade(),
            icon.fade(),
        )
    }

    @Composable
    @ReadOnlyComposable
    fun tileRadius(iconOnly: Boolean): Dp =
        if (iconOnly) TileStyle.SmallRadius else TileStyle.LargeRadius

    @Composable
    fun animateTileShape(uiState: TileUiState, iconOnly: Boolean): Shape {
        val corners = TileCorners(tileRadius(iconOnly))
        return animateTileShape(uiState, iconOnly) { corners }
    }

    @Composable
    fun animateTileShape(
        uiState: TileUiState,
        iconOnly: Boolean,
        corners: () -> TileCorners,
    ): Shape {
        val isCircle = iconOnly && uiState.visualState == STATE_ACTIVE
        val roundness = animateFloatAsState(if (isCircle) 1f else 0f, label = "QSTileRoundness")
        val currentCorners by rememberUpdatedState(corners)
        return remember { TileShape({ currentCorners() }) { roundness.value } }
    }

    const val UNAVAILABLE_ALPHA = .38f
}

/**
 * A composable function that returns the [Resources]. It will be recomposed when [Configuration]
 * gets updated.
 */
@Composable
@ReadOnlyComposable
private fun resources(): Resources {
    LocalConfiguration.current
    return LocalResources.current
}
