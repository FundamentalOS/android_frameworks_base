/*
 * Copyright (C) 2023 The Android Open Source Project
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
 *
 */

package com.android.systemui.shade.ui.composable

import android.content.res.Configuration.ORIENTATION_PORTRAIT
import android.util.Log
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.Button
import androidx.annotation.ColorInt
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.scene.ContentKey
import com.android.compose.animation.scene.ContentScope
import com.android.compose.animation.scene.ElementContentPicker
import com.android.compose.animation.scene.ElementKey
import com.android.compose.animation.scene.LowestZIndexContentPicker
import com.android.compose.animation.scene.SceneTransitionLayoutState
import com.android.compose.animation.scene.ValueKey
import com.android.compose.animation.scene.content.state.TransitionState
import com.android.systemui.Flags
import com.android.systemui.Flags.groupedPrivacyChip
import com.android.systemui.agenticon.shared.StatusBarAgentIcon
import com.android.systemui.agenticon.shared.model.AgentIconLocation
import com.android.systemui.agenticon.ui.viewmodel.AgentIconViewModel
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.common.ui.compose.byLayoutId
import com.android.systemui.common.ui.compose.windowinsets.CutoutLocation
import com.android.systemui.common.ui.compose.windowinsets.LocalDisplayCutout
import com.android.systemui.common.ui.compose.windowinsets.LocalScreenCornerRadius
import com.android.systemui.compose.modifiers.sysuiResTag
import com.android.systemui.kairos.util.nameTag
import com.android.systemui.privacy.AbstractOngoingPrivacyChip
import com.android.systemui.privacy.OngoingPrivacyChip
import com.android.systemui.privacy.PrivacyItem
import com.android.systemui.privacy.ui.view.ComposeOngoingPrivacyChip
import com.android.systemui.res.R
import com.android.systemui.scene.shared.model.DualShadeEducationElement
import com.android.systemui.scene.shared.model.Scenes
import com.android.systemui.scene.ui.composable.ShadeDimens
import com.android.systemui.shade.highlight.ui.compose.ShadeHighlightLine
import com.android.systemui.shade.ui.viewmodel.ShadeHeaderViewModel
import com.android.systemui.statusbar.phone.StatusBarLocation
import com.android.systemui.statusbar.phone.domain.interactor.IsAreaDark
import com.android.systemui.statusbar.pipeline.battery.ui.composable.BatteryWithEstimate
import com.android.systemui.statusbar.pipeline.mobile.StatusBarMobileIconKairos
import com.android.systemui.statusbar.pipeline.mobile.domain.model.SignalIconModel
import com.android.systemui.statusbar.pipeline.mobile.ui.MobileViewLogger
import com.android.systemui.statusbar.pipeline.mobile.ui.model.MobileContentDescription
import com.android.systemui.statusbar.pipeline.mobile.ui.view.ModernShadeCarrierGroupMobileView
import com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.MobileIconViewModelKairos
import com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.MobileIconsViewModelKairosComposeWrapper
import com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.ShadeCarrierGroupMobileIconViewModel
import com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.ShadeCarrierGroupMobileIconViewModelKairos
import com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.composeWrapper
import com.android.systemui.statusbar.pipeline.shared.ui.composable.SignalShape
import com.android.systemui.statusbar.systemstatusicons.SystemStatusIconsInCompose
import com.android.systemui.statusbar.systemstatusicons.domain.interactor.SystemStatusIconBlocklistInteractor
import com.android.systemui.statusbar.systemstatusicons.ui.compose.SystemStatusIcons
import com.android.systemui.statusbar.systemstatusicons.ui.compose.SystemStatusIconsLegacy
import com.android.systemui.util.composable.kairos.ActivatedKairosSpec
import com.android.systemui.util.kotlin.toDp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import org.fundamentalos.ui.component.LocalPanelColors
import org.fundamentalos.ui.foundation.textStyle
import platform.test.motion.compose.values.MotionTestValueKey

object ShadeHeader {
    object Elements {
        val ExpandedContent = ElementKey("ShadeHeaderExpandedContent")
        val CollapsedContentStart = ElementKey("ShadeHeaderCollapsedContentStart")
        val CollapsedContentEnd = ElementKey("ShadeHeaderCollapsedContentEnd")
        val PrivacyChip = ElementKey("PrivacyChip", contentPicker = LowestZIndexContentPicker)
        val Clock = ElementKey("ShadeHeaderClock", contentPicker = createShadeContentPicker())
        val ShadeCarrierGroup = ElementKey("ShadeCarrierGroup")
        val AgentIcon = ElementKey("ShadeAgentIcon", contentPicker = createShadeContentPicker())
    }

    enum class LayoutId {
        StartContent,
        EndContent,
    }

    object Values {
        /** 0 for the time in the status bar, 1 for the large one. */
        val ClockSize = ValueKey("ShadeHeaderClockSize")
    }

    object Dimensions {
        @Deprecated(
            "Approximation of the collapsed shade header height, used in legacy shade transitions.",
            replaceWith = ReplaceWith("ShadeHeaderViewModel.statusBarHeightPx"),
        )
        val CollapsedHeightForTransitions = 48.dp
        /** From the status bar to the end of the last line of the expanded header. */
        private val ExpandedContentHeight = 91.dp
        val LineHeight = 20.dp
        val ChipMinimumHeight = 24.dp
        val ChipPaddingHorizontal = 6.dp
        val ChipPaddingVertical = 2.dp

        fun expandedHeight(statusBarHeight: Dp): Dp = statusBarHeight + ExpandedContentHeight

        val MinHorizontalPadding: Dp
            @Composable
            @ReadOnlyComposable
            get() = maxOf(LocalScreenCornerRadius.current / 2f, 16.dp)

        /**
         * The margins of the status bar, see StatusBarContentInsetsProvider and status_bar.xml, so
         * that the time and the icons stay where they are when the shade opens.
         */
        val statusBarPadding: PaddingValues
            @Composable
            @ReadOnlyComposable
            get() {
                val corner = dimensionResource(R.dimen.rounded_corner_content_padding)
                return PaddingValues(
                    start = corner + dimensionResource(R.dimen.status_bar_padding_start),
                    end = corner + dimensionResource(R.dimen.status_bar_padding_end),
                )
            }
    }

    object Colors {
        val textColor: Color
            @Composable
            @ReadOnlyComposable
            get() = if (isSystemInDarkTheme()) Color.White else Color.Black

        val inverseTextColor: Color
            @Composable
            @ReadOnlyComposable
            get() = if (isSystemInDarkTheme()) Color.Black else Color.White
    }

    object TestTags {
        const val Root = "shade_header_root"
        const val BatteryTestTag = "battery_meter_composable_view"
    }
}

/** The status bar that appears above the Shade scene */
@Composable
fun ContentScope.CollapsedShadeHeader(
    viewModel: ShadeHeaderViewModel,
    isSplitShade: Boolean,
    modifier: Modifier = Modifier,
) {
    val cutoutLocation = LocalDisplayCutout.current().location
    val padding = ShadeHeader.Dimensions.statusBarPadding

    val useExpandedTextFormat by
        remember(cutoutLocation) {
            derivedStateOf {
                cutoutLocation != CutoutLocation.CENTER || shouldUseExpandedFormat(layoutState)
            }
        }

    val textColor = ShadeHeader.Colors.textColor

    val agentIconViewModel = viewModel.agentIconViewModel.takeIf { StatusBarAgentIcon.isEnabled }

    // This layout assumes it is globally positioned at (0, 0) and is the same size as the screen.
    CutoutAwareShadeHeader(
        statusBarHeightPx = viewModel.statusBarHeightPx,
        modifier = modifier.sysuiResTag(ShadeHeader.TestTags.Root),
        startContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(padding).layoutId(ShadeHeader.LayoutId.StartContent),
            ) {
                if (StatusBarAgentIcon.isEnabled && agentIconViewModel != null) {
                    AgentIcon(
                        viewModel = viewModel,
                        location = AgentIconLocation.SHADE,
                        agentIconViewModel = agentIconViewModel,
                        textColor = textColor,
                        modifier =
                            Modifier.element(ShadeHeader.Elements.AgentIcon)
                                .sysuiResTag("collapsed_header_agent_icon"),
                    )
                }
                ShadeHeaderClock(
                    viewModel = viewModel,
                    color = textColor,
                    onClick = viewModel::onClockClicked,
                    modifier = Modifier.sysuiResTag("expanded_header_clock"),
                )
                VariableDayDate(
                    longerDateText = viewModel.clockViewModel.dateTexts.longerDateText,
                    shorterDateText = viewModel.clockViewModel.dateTexts.shorterDateText,
                    textColor = textColor,
                    modifier =
                        Modifier.element(ShadeHeader.Elements.CollapsedContentStart)
                            .weight(1f, fill = false),
                )
            }
        },
        endContent = {
            if (viewModel.isPrivacyChipVisible) {
                Box(
                    modifier =
                        Modifier.fillMaxSize()
                            .padding(padding)
                            .layoutId(ShadeHeader.LayoutId.EndContent)
                ) {
                    PrivacyChip(
                        privacyList = viewModel.privacyItems,
                        onClick = viewModel::onPrivacyChipClicked,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier.element(ShadeHeader.Elements.CollapsedContentEnd)
                            .padding(padding)
                            .layoutId(ShadeHeader.LayoutId.EndContent),
                ) {
                    if (isSplitShade) {
                        ShadeCarrierGroup(
                            viewModel = viewModel,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    // TODO: b/529390851 - Use Row Instead of ShadeHighlightChip for Split Shade.
                    ShadeHighlightChip(
                        isClickable = isSplitShade,
                        clipCircleShape = false,
                        onClick = viewModel::onSystemIconsGroupClicked,
                    ) {
                        val paddingEnd = with(LocalDensity.current) { 3.sp.toDp() }
                        StatusIcons(
                            viewModel = viewModel,
                            systemStatusIconBlocklistInteractor =
                                viewModel.collapsedShadeHeaderStatusIconBlocklistInteractor,
                            useExpandedFormat = useExpandedTextFormat,
                            foregroundColor = textColor.toArgb(),
                            backgroundColor = ShadeHeader.Colors.inverseTextColor.toArgb(),
                            modifier = Modifier.padding(end = paddingEnd).weight(1f, fill = false),
                        )
                        BatteryInfo(
                            viewModel = viewModel,
                            showIcon = true,
                            useExpandedFormat = useExpandedTextFormat,
                            modifier =
                                if (LocalConfiguration.current.equals(ORIENTATION_PORTRAIT)) {
                                    Modifier.padding(vertical = 8.dp)
                                } else {
                                    Modifier
                                },
                            textColor = textColor,
                        )
                    }
                }
            }
        },
    )
}

/**
 * The header of the Quick Settings scene on small screens. The time is right below the status bar,
 * which stays empty. In the other lines something stands on both sides: the SIMs beside the time,
 * the date and the status icons, and the lunar date where it is used.
 */
@Composable
fun ContentScope.ExpandedShadeHeader(
    viewModel: ShadeHeaderViewModel,
    modifier: Modifier = Modifier,
) {
    val textColor = ShadeHeader.Colors.textColor
    val agentIconViewModel = viewModel.agentIconViewModel.takeIf { StatusBarAgentIcon.isEnabled }
    // 0 until it is known
    val statusBarHeight = with(LocalDensity.current) { viewModel.statusBarHeightPx.toDp() }
    val density = LocalDensity.current
    // The lines do not get higher, so there is a limit for what fits
    val limited =
        remember(density) { Density(density.density, density.fontScale.coerceAtMost(MaxFontScale)) }

    CompositionLocalProvider(LocalDensity provides limited) {
        Box(
            modifier
                .sysuiResTag(ShadeHeader.TestTags.Root)
                .fillMaxWidth()
                .height(ShadeHeader.Dimensions.expandedHeight(statusBarHeight))
        ) {
            if (viewModel.isPrivacyChipVisible) {
                Box(modifier = Modifier.height(statusBarHeight).fillMaxWidth()) {
                    PrivacyChip(
                        privacyList = viewModel.privacyItems,
                        onClick = viewModel::onPrivacyChipClicked,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                }
            }
            Box(
                Modifier.element(ShadeHeader.Elements.ShadeCarrierGroup)
                    .fillMaxWidth()
                    .padding(top = (statusBarHeight - 4.dp).coerceAtLeast(0.dp))
            ) {
                ShadeCarriers(viewModel, textColor, Modifier.align(Alignment.TopEnd))
            }
            // The digits start right below the status bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(top = (statusBarHeight - 8.dp).coerceAtLeast(0.dp)),
            ) {
                if (agentIconViewModel != null) {
                    AgentIcon(
                        viewModel = viewModel,
                        location = AgentIconLocation.QUICK_SETTINGS,
                        agentIconViewModel = agentIconViewModel,
                        textColor = textColor,
                        modifier =
                            Modifier.element(ShadeHeader.Elements.AgentIcon)
                                .sysuiResTag("expanded_header_agent_icon"),
                    )
                }
                ShadeHeaderClock(
                    viewModel = viewModel,
                    color = textColor,
                    isLarge = true,
                    onClick = viewModel::onClockClicked,
                    modifier = Modifier.sysuiResTag("expanded_header_clock"),
                )
            }
            Column(
                Modifier.element(ShadeHeader.Elements.ExpandedContent)
                    .fillMaxWidth()
                    .padding(top = statusBarHeight + 51.dp)
            ) {
                HeaderLine(
                    viewModel.clockViewModel.dateTexts.longerDateText,
                    textColor,
                    Modifier.sysuiResTag("expanded_shade_header_day_date"),
                ) {
                    StatusIcons(
                        viewModel = viewModel,
                        systemStatusIconBlocklistInteractor =
                            viewModel.expandedShadeHeaderStatusIconBlocklistInteractor,
                        useExpandedFormat = false,
                        foregroundColor = textColor.toArgb(),
                        backgroundColor = ShadeHeader.Colors.inverseTextColor.toArgb(),
                        modifier =
                            Modifier.padding(end = with(LocalDensity.current) { 3.sp.toDp() }),
                    )
                    BatteryInfo(
                        viewModel = viewModel,
                        showIcon = true,
                        useExpandedFormat = false,
                        textColor = textColor,
                    )
                }
                LastLine(viewModel)
            }
        }
    }
}

private const val MaxFontScale = 1.2f

/**
 * Here the text at the start is short, and what is at the end may need all the room that is left.
 */
@Composable
private fun LastLine(viewModel: ShadeHeaderViewModel) {
    Row(
        Modifier.fillMaxWidth().height(ShadeHeader.Dimensions.LineHeight),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        viewModel.lunarDate?.let {
            Text(it, style = headerTextStyle(15f, LocalPanelColors.current.secondary), maxLines = 1)
        }
        ShadeHighlightLine(
            viewModel.highlight,
            headerTextStyle(15f, LocalPanelColors.current.ink),
            viewModel::onHighlightClicked,
            Modifier.weight(1f),
        )
    }
}

/** What is at the end belongs to the text at the start: both are centred in the same line. */
@Composable
private fun HeaderLine(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    end: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().height(ShadeHeader.Dimensions.LineHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            modifier.weight(1f),
            style = headerTextStyle(15f, color),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Some icons need more room above and below than there is in the line
        Row(
            Modifier.wrapContentHeight(unbounded = true),
            verticalAlignment = Alignment.CenterVertically,
            content = end,
        )
    }
}

/** With the whole height of the line, also for the first and the last one. */
@Composable
private fun headerTextStyle(size: Float, color: Color) =
    textStyle(size, 600, color)
        .copy(
            lineHeight = with(LocalDensity.current) { ShadeHeader.Dimensions.LineHeight.toSp() },
            lineHeightStyle =
                LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )

/** Each SIM in a line, with its own signal. */
@Composable
private fun ShadeCarriers(
    viewModel: ShadeHeaderViewModel,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    Column(
        modifier
            .clickable(role = Role.Button) {
                onClickWithSound(view, "carrier name", viewModel::onShadeCarrierGroupClicked)
            }
            .defaultMinSize(minWidth = 48.dp)
            .widthIn(max = 180.dp),
        horizontalAlignment = Alignment.End,
    ) {
        val subIds = viewModel.mobileSubIds
        if (subIds.isEmpty() || viewModel.isInSatelliteMode) {
            CarrierLine(viewModel.carrierText?.toString().orEmpty(), null, null, textColor)
        } else {
            for (subId in subIds) {
                key(subId) {
                    val carrier =
                        remember(viewModel, subId) {
                            viewModel.mobileIconsViewModel
                                .get()
                                .viewModelForSub(subId, StatusBarLocation.SHADE_CARRIER_GROUP)
                                as ShadeCarrierGroupMobileIconViewModel
                        }
                    val name by carrier.carrierName.collectAsStateWithLifecycle("")
                    val signal by carrier.icon.collectAsStateWithLifecycle(null)
                    val description by carrier.contentDescription.collectAsStateWithLifecycle(null)
                    CarrierLine(name, signal, description, textColor)
                }
            }
        }
    }
}

@Composable
private fun CarrierLine(
    name: String,
    signal: SignalIconModel?,
    description: MobileContentDescription?,
    color: Color,
) {
    val context = LocalContext.current
    Row(
        Modifier.height(ShadeHeader.Dimensions.LineHeight),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            name,
            Modifier.weight(1f, fill = false).basicMarquee(),
            style = headerTextStyle(14f, color),
            maxLines = 1,
        )
        val signalModifier =
            Modifier.semantics {
                description?.let { contentDescription = it.loadContentDescription(context) }
            }
        when (signal) {
            is SignalIconModel.CellularTypeIconModel ->
                SignalShape(
                    signal,
                    secondary = null,
                    color = color,
                    isFirst = false,
                    isCrowded = false,
                    modifier = signalModifier,
                )
            is SignalIconModel.Satellite ->
                Icon(signal.icon, signalModifier.height(16.dp), tint = color)
            null -> {}
        }
    }
}

/**
 * The status bar that appears above both the Notifications and Quick Settings shade overlays when
 * overlay shade is enabled.
 */
@Composable
fun ContentScope.OverlayShadeHeader(
    viewModel: ShadeHeaderViewModel,
    notificationsHighlight: ChipHighlightModel,
    quickSettingsHighlight: ChipHighlightModel,
    showClock: Boolean,
    modifier: Modifier = Modifier,
) {
    val layoutDirection = LocalLayoutDirection.current
    val minPadding = ShadeHeader.Dimensions.MinHorizontalPadding
    val marginStart =
        when {
            !Flags.unifiedShadeDimensions() ->
                dimensionResource(R.dimen.overlay_panel_margin_horizontal)
            ShadeDimens.Notifications.horizontalAlignment == Alignment.Start ->
                ShadeDimens.Notifications.margins.calculateStartPadding(layoutDirection)
            // When both shades are end-aligned, their start margin is measured from the middle of
            // the screen, so shouldn't be used here. Instead, assume the margin from the end of the
            // screen should be symmetrical.
            else -> ShadeDimens.QuickSettings.margins.calculateEndPadding(layoutDirection)
        }.coerceAtLeast(minPadding)
    val marginEnd =
        if (Flags.unifiedShadeDimensions()) {
                ShadeDimens.QuickSettings.margins.calculateEndPadding(layoutDirection)
            } else {
                dimensionResource(R.dimen.overlay_panel_margin_horizontal)
            }
            .coerceAtLeast(minPadding)

    // This layout assumes it is globally positioned at (0, 0) and is the same width as the screen.
    CutoutAwareShadeHeader(
        statusBarHeightPx = viewModel.statusBarHeightPx,
        modifier = modifier,
        startContent = {
            Box(modifier = Modifier.layoutId(ShadeHeader.LayoutId.StartContent)) {
                ShadeHighlightChip(
                    backgroundColor = notificationsHighlight.backgroundColor,
                    hoverBackgroundColor = notificationsHighlight.hoverBackgroundColor,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    onClick = viewModel::onNotificationsChipClicked,
                    clickTargetModifier =
                        Modifier.fillMaxHeight().padding(start = marginStart, end = minPadding),
                    modifier =
                        Modifier.bouncy(
                            isEnabled = viewModel.animateNotificationsChipBounce,
                            onBoundsChange = { bounds ->
                                viewModel.onDualShadeEducationElementBoundsChange(
                                    element = DualShadeEducationElement.Notifications,
                                    bounds = bounds,
                                )
                            },
                        ),
                ) {
                    if (showClock) {
                        ShadeHeaderClock(
                            viewModel = viewModel,
                            color = notificationsHighlight.foregroundColor,
                        )
                    }
                    VariableDayDate(
                        longerDateText = viewModel.clockViewModel.dateTexts.longerDateText,
                        shorterDateText = viewModel.clockViewModel.dateTexts.shorterDateText,
                        textColor = notificationsHighlight.foregroundColor,
                    )
                }
            }
        },
        endContent = {
            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.layoutId(ShadeHeader.LayoutId.EndContent),
            ) {
                ShadeHighlightChip(
                    backgroundColor = quickSettingsHighlight.backgroundColor,
                    hoverBackgroundColor = quickSettingsHighlight.hoverBackgroundColor,
                    onClick = viewModel::onQuickSettingsChipClicked,
                    clickTargetModifier =
                        Modifier.fillMaxHeight().padding(start = minPadding, end = marginEnd),
                    modifier =
                        Modifier.bouncy(
                            isEnabled = viewModel.animateSystemIconChipBounce,
                            onBoundsChange = { bounds ->
                                viewModel.onDualShadeEducationElementBoundsChange(
                                    element = DualShadeEducationElement.QuickSettings,
                                    bounds = bounds,
                                )
                            },
                        ),
                ) {
                    val paddingEnd = with(LocalDensity.current) { 3.sp.toDp() }
                    StatusIcons(
                        viewModel = viewModel,
                        systemStatusIconBlocklistInteractor =
                            viewModel.emptySystemStatusIconBlocklistInteractor,
                        useExpandedFormat = false,
                        modifier = Modifier.padding(end = paddingEnd).weight(1f, fill = false),
                        foregroundColor = quickSettingsHighlight.foregroundColor.toArgb(),
                        backgroundColor = quickSettingsHighlight.backgroundColor.toArgb(),
                    )
                    BatteryInfo(
                        viewModel = viewModel,
                        showIcon = true,
                        useExpandedFormat = false,
                        chipHighlightModel = quickSettingsHighlight,
                    )
                }
                if (!groupedPrivacyChip() && viewModel.isPrivacyChipVisible) {
                    Box(modifier = Modifier.fillMaxHeight().padding(horizontal = minPadding)) {
                        PrivacyChip(
                            privacyList = viewModel.privacyItems,
                            onClick = viewModel::onPrivacyChipClicked,
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )
                    }
                }
            }
        },
    )
}

/** The header that appears at the top of the Quick Settings shade overlay. */
@Composable
fun QuickSettingsOverlayHeader(viewModel: ShadeHeaderViewModel, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        ShadeCarrierGroup(viewModel = viewModel)
        BatteryInfo(viewModel = viewModel, showIcon = false, useExpandedFormat = true)
    }
}

@Composable
fun ContentScope.QuickSettingsOverlayPrivacyChip(
    viewModel: ShadeHeaderViewModel,
    modifier: Modifier = Modifier,
) {
    if (groupedPrivacyChip() && viewModel.isPrivacyChipVisible) {
        Box(modifier = modifier.height(48.dp).fillMaxWidth()) {
            PrivacyChip(
                privacyList = viewModel.privacyItems,
                onClick = viewModel::onPrivacyChipClicked,
                showPrivacyText = true,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

/*
 * Places startContent and endContent according to the location of the display cutout.
 * Assumes it is globally positioned at (0, 0) and the same size as the screen.
 */
@Composable
private fun CutoutAwareShadeHeader(
    statusBarHeightPx: Int,
    modifier: Modifier = Modifier,
    startContent: @Composable () -> Unit,
    endContent: @Composable () -> Unit,
) {
    val cutoutProvider = LocalDisplayCutout.current
    Layout(
        modifier = modifier.sysuiResTag(ShadeHeader.TestTags.Root),
        contents = listOf(startContent, endContent),
    ) { measurables, constraints ->
        val measurableStartContent = measurables[0].byLayoutId<ShadeHeader.LayoutId>()
        val measurableEndContent = measurables[1].byLayoutId<ShadeHeader.LayoutId>()
        val cutout = cutoutProvider()

        val cutoutWidth = cutout.width
        val cutoutHeight = cutout.height
        val cutoutTop = cutout.top
        val cutoutLocation = cutout.location

        check(constraints.hasBoundedWidth)

        val screenWidth = constraints.maxWidth
        val width = max((screenWidth - cutoutWidth) / 2, 0)
        val height = max(cutoutHeight + (cutoutTop * 2), statusBarHeightPx)
        val childConstraints = Constraints.fixed(width, height)

        fun measureStart(constraints: Constraints) =
            measurableStartContent[ShadeHeader.LayoutId.StartContent]!!.measure(constraints)
        fun measureEnd(constraints: Constraints) =
            measurableEndContent[ShadeHeader.LayoutId.EndContent]!!.measure(constraints)

        layout(screenWidth, height) {
            if (cutoutLocation == CutoutLocation.RIGHT) {
                val isRightToLeftEnabled = layoutDirection == LayoutDirection.Rtl
                if (isRightToLeftEnabled) {
                    val rightCutoutChildConstraints =
                        Constraints.fixed(screenWidth - cutoutWidth, height)
                    val startPlaceable = measureStart(rightCutoutChildConstraints)
                    val endPlaceable = measureEnd(rightCutoutChildConstraints)

                    startPlaceable.place(
                        x = screenWidth - cutoutWidth - startPlaceable.width,
                        y = 0,
                    )
                    endPlaceable.place(x = 0, y = 0)
                } else {
                    val startPlaceable = measureStart(childConstraints)
                    val endPlaceable = measureEnd(childConstraints)
                    startPlaceable.placeRelative(x = 0, y = 0)
                    endPlaceable.placeRelative(x = startPlaceable.width, y = 0)
                }
            } else {
                val startPlaceable = measureStart(childConstraints)
                val endPlaceable = measureEnd(childConstraints)
                if (cutoutLocation == CutoutLocation.NONE) {
                    startPlaceable.placeRelative(x = 0, y = 0)
                    endPlaceable.placeRelative(x = startPlaceable.width, y = 0)
                } else if (cutoutLocation == CutoutLocation.CENTER) {
                    startPlaceable.placeRelative(x = 0, y = 0)
                    endPlaceable.placeRelative(x = startPlaceable.width + cutoutWidth, y = 0)
                } else {
                    // CutoutLocation.LEFT
                    startPlaceable.placeRelative(x = cutoutWidth, y = 0)
                    endPlaceable.placeRelative(x = startPlaceable.width + cutoutWidth, y = 0)
                }
            }
        }
    }
}

@VisibleForTesting
object ShadeHeaderMotionTestKeys {
    val Alpha = MotionTestValueKey<Float>("alpha")
}

@Composable
private fun AgentIcon(
    viewModel: ShadeHeaderViewModel,
    location: AgentIconLocation,
    agentIconViewModel: AgentIconViewModel,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    viewModel.agentIconComposer.StateIconOnlyContent(
        viewModel = agentIconViewModel,
        location = location,
        iconColor = textColor,
        modifier = modifier,
    )
}

@Composable
private fun BatteryInfo(
    viewModel: ShadeHeaderViewModel,
    showIcon: Boolean,
    useExpandedFormat: Boolean,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    chipHighlightModel: ChipHighlightModel? = null,
) {
    val isQuickSettingsDarkTheme = isSystemInDarkTheme()
    // `viewModel.isShadeAreaDark` does not account for when the shade is pulled down and scrim is
    // applied behind the battery. Use `isSystemInDarkTheme` for sufficient contrast against the
    // shade.
    val isDarkProvider: IsAreaDark =
        when (chipHighlightModel) {
            // null means directly on top of the shade scrim.
            null -> IsAreaDark { isQuickSettingsDarkTheme }
            ChipHighlightModel.Transparent -> viewModel.isShadeAreaDark
            ChipHighlightModel.Strong -> IsAreaDark { !isQuickSettingsDarkTheme }
            ChipHighlightModel.Weak -> IsAreaDark { isQuickSettingsDarkTheme }
        }
    BatteryWithEstimate(
        viewModelFactory = viewModel.batteryViewModelFactory,
        isDarkProvider = { isDarkProvider },
        showIcon = showIcon,
        showEstimate = useExpandedFormat,
        textColor = textColor,
        modifier = modifier.sysuiResTag(ShadeHeader.TestTags.BatteryTestTag),
    )
}

@Composable
private fun CarrierTextWithSubscriptionId(
    viewModel: ShadeHeaderViewModel,
    subId: Int,
    textColor: Color,
    inverseTextColor: Color,
    modifier: Modifier = Modifier,
) {
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    AndroidView(
        factory = { context ->
            ModernShadeCarrierGroupMobileView.constructAndBind(
                    context = context,
                    logger = viewModel.mobileIconsViewModel.get().logger,
                    slot = "mobile_carrier_shade_group",
                    viewModel =
                        (viewModel.mobileIconsViewModel
                            .get()
                            .viewModelForSub(subId, StatusBarLocation.SHADE_CARRIER_GROUP)
                            as ShadeCarrierGroupMobileIconViewModel),
                )
                .also {
                    it.setOnClickListener {
                        onClickWithSound(it, "carrier name", viewModel::onShadeCarrierGroupClicked)
                    }
                }
        },
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        update = { view ->
            val newConfig = config
            val newDensity = density
            view.setStyleAndTint(
                R.style.TextAppearance_QS_Status_Carrier,
                textColor.toArgb(),
                inverseTextColor.toArgb(),
            )
        },
        onRelease = { it.cleanUp() },
    )
}

@Composable
private fun CarrierTextNoSubscriptionId(
    viewModel: ShadeHeaderViewModel,
    modifier: Modifier = Modifier,
) {
    Text(
        text = viewModel.carrierText.toString(),
        modifier = modifier.basicMarquee(),
        color = ShadeHeader.Colors.textColor,
        style =
            TextStyle(
                fontFamily =
                    FontFamily(
                        Font(DeviceFontFamilyName("fundamental-sans-rounded"), FontWeight(650))
                    ),
                fontWeight = FontWeight(650),
                letterSpacing = 0.01.em,
            ),
        maxLines = 1,
    )
}

@Composable
private fun ShadeCarrierGroup(viewModel: ShadeHeaderViewModel, modifier: Modifier = Modifier) {
    if (StatusBarMobileIconKairos.isEnabled) {
        ShadeCarrierGroupKairos(viewModel, modifier)
        return
    }

    val textColor = ShadeHeader.Colors.textColor
    val inverseTextColor = ShadeHeader.Colors.inverseTextColor
    val mobileSubIds = viewModel.mobileSubIds

    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (mobileSubIds.isEmpty() || viewModel.isInSatelliteMode) {
            CarrierTextNoSubscriptionId(viewModel)
        } else {
            for (subId in mobileSubIds) {
                key(subId) {
                    CarrierTextWithSubscriptionId(
                        viewModel,
                        subId,
                        textColor,
                        inverseTextColor,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShadeCarrierGroupKairos(
    viewModel: ShadeHeaderViewModel,
    modifier: Modifier = Modifier,
) {
    val textColor = ShadeHeader.Colors.textColor
    val inverseTextColor = ShadeHeader.Colors.inverseTextColor
    Row(modifier = modifier) {
        ActivatedKairosSpec(
            buildSpec = viewModel.mobileIconsViewModelKairos.get().composeWrapper(),
            kairosNetwork = viewModel.kairosNetwork,
            name = nameTag("ShadeCarrierGroupKairos"),
        ) { iconsViewModel: MobileIconsViewModelKairosComposeWrapper ->
            if (iconsViewModel.icons.isEmpty() || viewModel.isInSatelliteMode) {
                CarrierTextNoSubscriptionId(viewModel)
            } else {
                for ((subId, icon) in iconsViewModel.icons) {
                    key(subId) {
                        CarrierTextWithSubscriptionIdKairos(
                            viewModel,
                            subId,
                            icon,
                            iconsViewModel.logger,
                            textColor,
                            inverseTextColor,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContentScope.StatusIcons(
    viewModel: ShadeHeaderViewModel,
    systemStatusIconBlocklistInteractor: SystemStatusIconBlocklistInteractor,
    useExpandedFormat: Boolean,
    @ColorInt foregroundColor: Int,
    @ColorInt backgroundColor: Int,
    modifier: Modifier = Modifier,
) {
    val statusIconContext = LocalStatusIconContext.current
    val iconContainer = statusIconContext.iconContainer(contentKey)
    val iconManager = statusIconContext.iconManager(contentKey)
    val movableContent =
        remember(statusIconContext, iconManager) { statusIconContext.movableContent(iconManager) }

    // TODO(408001821): Add support for background color like [TintedIconManager.setTint].
    if (SystemStatusIconsInCompose.isEnabled) {
        SystemStatusIcons(
            viewModelFactory = viewModel.systemStatusIconsViewModelFactory,
            systemStatusIconBlocklistInteractor = systemStatusIconBlocklistInteractor,
            tint = Color(foregroundColor),
            modifier = modifier.padding(end = 3.dp),
        )
    } else {
        val isTransitioning: Boolean by remember {
            derivedStateOf {
                layoutState.isTransitioningBetween(Scenes.Shade, Scenes.QuickSettings)
            }
        }

        SystemStatusIconsLegacy(
            iconContainer = iconContainer,
            iconManager = iconManager,
            statusBarIconController = viewModel.statusBarIconController,
            useExpandedFormat = useExpandedFormat,
            isTransitioning = isTransitioning,
            foregroundColor = foregroundColor,
            backgroundColor = backgroundColor,
            isSingleCarrier = viewModel.isSingleCarrier,
            isMicCameraIndicationEnabled = viewModel.isMicCameraIndicationEnabled,
            isPrivacyChipEnabled = viewModel.isPrivacyChipVisible,
            isLocationIndicationEnabled = viewModel.isLocationIndicationEnabled,
            modifier = modifier,
            content = movableContent,
        )
    }
}

@Composable
private fun CarrierTextWithSubscriptionIdKairos(
    viewModel: ShadeHeaderViewModel,
    subId: Int,
    icon: MobileIconViewModelKairos,
    logger: MobileViewLogger,
    textColor: Color,
    inverseTextColor: Color,
    modifier: Modifier = Modifier,
) {
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    Spacer(modifier = Modifier.width(5.dp))
    val scope = rememberCoroutineScope()
    AndroidView(
        factory = { context ->
            ModernShadeCarrierGroupMobileView.constructAndBindKairos(
                    context = context,
                    logger = logger,
                    slot = "mobile_carrier_shade_group",
                    viewModel =
                        ShadeCarrierGroupMobileIconViewModelKairos(icon, icon.iconInteractor),
                    scope = scope,
                    subscriptionId = subId,
                    location = StatusBarLocation.SHADE_CARRIER_GROUP,
                    kairosNetwork = viewModel.kairosNetwork,
                )
                .first
                .also { view ->
                    view.setOnClickListener { clickedView ->
                        onClickWithSound(
                            clickedView,
                            "carrier name",
                            viewModel::onShadeCarrierGroupClicked,
                        )
                    }
                }
        },
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        update = { view ->
            val newConfig = config
            val newDensity = density
            view.setStyleAndTint(
                R.style.TextAppearance_QS_Status_Carrier,
                textColor.toArgb(),
                inverseTextColor.toArgb(),
            )
        },
        onRelease = { it.cleanUp() },
    )
}

@Composable
private fun ContentScope.PrivacyChip(
    privacyList: List<PrivacyItem>,
    onClick: (AbstractOngoingPrivacyChip) -> Unit,
    modifier: Modifier = Modifier,
    showPrivacyText: Boolean = false,
) {
    AndroidView(
        factory = { context ->
            val view =
                if (groupedPrivacyChip()) {
                        ComposeOngoingPrivacyChip(context).apply {
                            this.showPrivacyText = showPrivacyText
                            layoutParams.apply { height = MATCH_PARENT }
                        }
                    } else {
                        OngoingPrivacyChip(context, null)
                    }
                    .also { privacyChip: AbstractOngoingPrivacyChip ->
                        privacyChip.privacyList = privacyList
                        privacyChip.setOnClickListener { onClick(privacyChip) }
                    }
            view
        },
        update = {
            it.privacyList = privacyList
            if (groupedPrivacyChip()) {
                (it as ComposeOngoingPrivacyChip).apply { this.showPrivacyText = showPrivacyText }
            }
        },
        modifier = modifier.element(ShadeHeader.Elements.PrivacyChip),
    )
}

/** Modifies the given [Modifier] such that it shows a looping vertical bounce animation. */
@Composable
private fun Modifier.bouncy(
    isEnabled: Boolean,
    onBoundsChange: (bounds: IntRect) -> Unit,
): Modifier {
    val density = LocalDensity.current
    val animatable = remember { Animatable(0f) }
    LaunchedEffect(isEnabled) {
        if (isEnabled) {
            while (true) {
                // Lifts the element up to the first peak.
                animatable.animateTo(
                    targetValue = with(density) { -(10.dp).toPx() },
                    animationSpec =
                        tween(
                            durationMillis = 200,
                            easing = CubicBezierEasing(0.15f, 0f, 0.23f, 1f),
                        ),
                )
                // Drops the element back to the ground from the first peak.
                animatable.animateTo(
                    targetValue = 0f,
                    animationSpec =
                        tween(
                            durationMillis = 167,
                            easing = CubicBezierEasing(0.74f, 0f, 0.22f, 1f),
                        ),
                )
                // Lifts the element up again, this time to the second, smaller peak.
                animatable.animateTo(
                    targetValue = with(density) { -(5.dp).toPx() },
                    animationSpec =
                        tween(
                            durationMillis = 150,
                            easing = CubicBezierEasing(0.62f, 0f, 0.35f, 1f),
                        ),
                )
                // Drops the element back to the ground from the second peak.
                animatable.animateTo(
                    targetValue = 0f,
                    animationSpec =
                        tween(
                            durationMillis = 117,
                            easing = CubicBezierEasing(0.67f, 0f, 0.51f, 1f),
                        ),
                )
                // Wait for a moment before repeating it.
                delay(1000.milliseconds)
            }
        } else {
            animatable.animateTo(targetValue = 0f, animationSpec = tween(durationMillis = 500))
        }
    }

    return onGloballyPositioned { coordinates ->
            val offset = coordinates.positionInWindow()
            onBoundsChange(
                IntRect(
                    offset = IntOffset(x = offset.x.roundToInt(), y = offset.y.roundToInt()),
                    size = coordinates.size,
                )
            )
        }
        .offset { IntOffset(x = 0, y = animatable.value.roundToInt()) }
}

private const val TAG = "ShadeHeader"

/**
 * Helper function to handle click events inside the Shade Header. It plays the standard Android
 * click sound effect on the provided [view], logs a debug message using [logName], and executes the
 * actual [onClick] action. //TODO(b/493978894, b/218064821): Migrate from View to whatever Compose
 * adds later
 */
private fun onClickWithSound(view: View, logName: String, onClick: () -> Unit) {
    Log.d(TAG, "Shade Header $logName clicked, playing click sound")
    view.playSoundEffect(android.view.SoundEffectConstants.CLICK)
    onClick()
}

private fun shouldUseExpandedFormat(state: SceneTransitionLayoutState): Boolean {
    return state.isIdle(Scenes.QuickSettings) ||
        (state is TransitionState.Transition &&
            ((state.isTransitioning(to = Scenes.QuickSettings) && state.progress >= 0.5) ||
                (state.isTransitioning(from = Scenes.QuickSettings) && state.progress <= 0.5)))
}

private fun createShadeContentPicker(): ElementContentPicker {
    return object : ElementContentPicker {
        override fun contentDuringTransition(
            element: ElementKey,
            transition: TransitionState.Transition,
            fromContentZIndex: Long,
            toContentZIndex: Long,
        ): ContentKey {
            return Scenes.Shade
        }
    }
}
