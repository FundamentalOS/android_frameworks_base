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

package com.android.systemui.statusbar.pipeline.shared.ui.composable

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.sp
import com.android.systemui.common.ui.compose.load
import com.android.systemui.res.R
import com.android.systemui.statusbar.pipeline.mobile.ui.compose.TextIcon
import com.android.systemui.statusbar.pipeline.mobile.ui.model.NetworkType
import com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.StackedMobileIconViewModel
import com.android.systemui.statusbar.pipeline.shared.ui.composable.StackedMobileIconDimensions.IconHeightSp
import com.android.systemui.statusbar.pipeline.shared.ui.composable.StackedMobileIconDimensions.IconSpacingSp
import com.android.systemui.statusbar.pipeline.shared.ui.composable.StackedMobileIconDimensions.RatIndicatorPaddingSp
import com.android.systemui.statusbar.pipeline.shared.ui.composable.StackedMobileIconDimensions.RoamingIconHeightSp

/**
 * The dual sim icon that shows both connections stacked vertically with the active connection on
 * top
 */
@Composable
fun StackedMobileIcon(
    viewModel: StackedMobileIconViewModel,
    modifier: Modifier = Modifier,
    isAfterBadge: Boolean = false,
) {
    val dualSim = viewModel.dualSim ?: return

    val contentColor = LocalContentColor.current
    val horizontalArrangement = with(LocalDensity.current) { spacedBy(IconSpacingSp.toDp()) }

    Row(
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier.clearAndSetSemantics {
                viewModel.contentDescription?.let { contentDescription = it }
            },
    ) {
        if (viewModel.activityContainerVisible) {
            ActivityIndicators(
                isActivityInVisible = viewModel.activityInVisible,
                isActivityOutVisible = viewModel.activityOutVisible,
                color = contentColor,
            )
        }

        viewModel.networkTypeIcon?.let {
            // Provide the RAT context needed for the resource overlays
            val ratContext = viewModel.mobileContext ?: LocalContext.current
            key(ratContext) {
                CompositionLocalProvider(LocalContext provides ratContext) {
                    val height = with(LocalDensity.current) { IconHeightSp.toDp() }
                    val paddingEnd = with(LocalDensity.current) { RatIndicatorPaddingSp.toDp() }
                    when (it) {
                        is NetworkType.Drawable -> {
                            Image(
                                painter = painterResource(it.wrapped.resId),
                                contentDescription = null, // content description is set above
                                modifier =
                                    Modifier.height(height)
                                        .padding(end = paddingEnd)
                                        .clearAndSetSemantics {},
                                colorFilter = ColorFilter.tint(contentColor, BlendMode.SrcIn),
                                contentScale = ContentScale.FillHeight,
                            )
                        }

                        is NetworkType.Text -> {
                            it.text.load()?.let { text ->
                                TextIcon(text = text, modifier = Modifier.padding(end = paddingEnd))
                            }
                        }
                    }
                }
            }
        }

        SignalShape(
            primary = dualSim.primary,
            secondary = dualSim.secondary,
            color = contentColor,
            isFirst = viewModel.networkTypeIcon == null && !viewModel.activityContainerVisible,
            isCrowded = viewModel.roaming || isAfterBadge,
        )

        if (viewModel.roaming) {
            val height = with(LocalDensity.current) { RoamingIconHeightSp.toDp() }
            // The row already has a part of the space
            val paddingStart =
                with(LocalDensity.current) { RoamingSpacing.toDp() - IconSpacingSp.toDp() }
            Image(
                painter = painterResource(R.drawable.stat_sys_roaming_updated),
                contentDescription = null, // set on the top level Row
                modifier =
                    Modifier.padding(start = paddingStart)
                        .overlapEnd(RoamingEndOverlap)
                        .height(height)
                        .clearAndSetSemantics {},
                colorFilter = ColorFilter.tint(contentColor, BlendMode.SrcIn),
                contentScale = ContentScale.FillHeight,
            )
        }
    }
}

private object StackedMobileIconDimensions {
    val IconHeightSp = 12.sp
    val IconSpacingSp = 2.sp
    val RatIndicatorPaddingSp = 1.5.sp // 3.5.sp total between RAT and signal
    val RoamingIconHeightSp = 12.sp
}
