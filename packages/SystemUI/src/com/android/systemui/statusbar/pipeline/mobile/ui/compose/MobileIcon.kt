/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.systemui.statusbar.pipeline.mobile.ui.compose

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.sp
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.common.ui.compose.load
import com.android.systemui.res.R
import com.android.systemui.statusbar.pipeline.mobile.domain.model.SignalIconModel
import com.android.systemui.statusbar.pipeline.mobile.ui.model.NetworkType
import com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.MobileIconState
import com.android.systemui.statusbar.pipeline.shared.ui.composable.ActivityIndicators
import com.android.systemui.statusbar.pipeline.shared.ui.composable.RoamingEndOverlap
import com.android.systemui.statusbar.pipeline.shared.ui.composable.RoamingSpacing
import com.android.systemui.statusbar.pipeline.shared.ui.composable.SignalShape
import com.android.systemui.statusbar.pipeline.shared.ui.composable.overlapEnd

/** Composable for displaying a single mobile icon. */
@Composable
fun MobileIcon(
    state: MobileIconState,
    modifier: Modifier = Modifier,
    isAfterBadge: Boolean = false,
) {
    val isVisible = state.isVisible

    if (!isVisible) return

    val iconModel = state.icon
    val contentDescription = state.contentDescription
    val context = LocalContext.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier.clearAndSetSemantics {
                contentDescription?.let {
                    this.contentDescription = it.loadContentDescription(context)
                }
            },
    ) {
        when (iconModel) {
            is SignalIconModel.CellularTypeIconModel ->
                MobileIcon(state = state, iconModel = iconModel, isAfterBadge = isAfterBadge)
            is SignalIconModel.Satellite -> {
                Icon(iconModel.icon)
            }
        }
    }
}

@Composable
private fun MobileIcon(
    state: MobileIconState,
    iconModel: SignalIconModel.CellularTypeIconModel,
    isAfterBadge: Boolean,
) {
    val networkTypeIcon = state.networkTypeIcon
    val roaming = state.roaming
    val activityInVisible = state.activityInVisible
    val activityOutVisible = state.activityOutVisible
    val activityContainerVisible = state.activityContainerVisible
    val contentColor = LocalContentColor.current
    val spacing = with(LocalDensity.current) { MobileIconDimensions.IconSpacingSp.toDp() }
    val netTypeSpacing =
        with(LocalDensity.current) { MobileIconDimensions.NetworkTypeIconSpacing.toDp() }

    if (activityContainerVisible) {
        Column {
            ActivityIndicators(
                isActivityInVisible = activityInVisible,
                isActivityOutVisible = activityOutVisible,
                color = contentColor,
            )
        }

        Spacer(Modifier.size(spacing))
    }

    networkTypeIcon?.let { networkIcon ->
        val height = with(LocalDensity.current) { MobileIconDimensions.IconHeightSp.toDp() }

        // Provide the RAT context needed for the resource overlays
        key(state.mobileContext) {
            CompositionLocalProvider(LocalContext provides state.mobileContext) {
                Box(modifier = Modifier.height(height), contentAlignment = Alignment.Center) {
                    when (networkIcon) {
                        is NetworkType.Drawable -> {
                            Image(
                                painter = painterResource(networkIcon.wrapped.resId),
                                contentDescription = networkIcon.wrapped.contentDescription?.load(),
                                modifier = Modifier.height(height),
                                colorFilter = ColorFilter.tint(contentColor, BlendMode.SrcIn),
                                contentScale = ContentScale.FillHeight,
                            )
                        }

                        is NetworkType.Text -> {
                            networkIcon.text.load()?.let { TextIcon(it) }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.size(netTypeSpacing))
    }

    SignalShape(
        primary = iconModel,
        secondary = null,
        color = contentColor,
        isFirst = networkTypeIcon == null && !activityContainerVisible,
        isCrowded = roaming || isAfterBadge,
    )

    if (roaming) {
        Spacer(Modifier.size(with(LocalDensity.current) { RoamingSpacing.toDp() }))

        val height = with(LocalDensity.current) { MobileIconDimensions.RoamingIconHeightSp.toDp() }
        Image(
            painter = painterResource(R.drawable.stat_sys_roaming_updated),
            contentDescription = stringResource(R.string.data_connection_roaming),
            modifier = Modifier.overlapEnd(RoamingEndOverlap).height(height),
            colorFilter = ColorFilter.tint(contentColor, BlendMode.SrcIn),
            contentScale = ContentScale.FillHeight,
        )
    }
}

private object MobileIconDimensions {
    val IconHeightSp = 12.sp
    val IconSpacingSp = 2.sp
    // The wedge is low where it starts, so the space looks wider than it is
    val NetworkTypeIconSpacing = 3.5.sp
    val RoamingIconHeightSp = 12.sp
}
