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

package com.android.systemui.shade.ui.composable

import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import android.view.SoundEffectConstants
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.android.compose.animation.scene.ContentScope
import com.android.compose.animation.scene.animateElementFloatAsState
import com.android.compose.modifiers.thenIf
import com.android.systemui.shade.ui.viewmodel.ShadeHeaderViewModel
import kotlin.math.roundToInt
import platform.test.motion.compose.values.motionTestValues

/**
 * The time. On its way from the status bar to the quick settings it gets larger, wider and lighter.
 * All of that happens while drawing: the element itself always has the size of the small one, and
 * only what is around it, and can be touched, has the size of what is seen.
 */
@Composable
internal fun ContentScope.ShadeHeaderClock(
    viewModel: ShadeHeaderViewModel,
    color: Color,
    modifier: Modifier = Modifier,
    isLarge: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val text = viewModel.clockViewModel.clockTexts.clockText
    // Otherwise everything beside it would move with every second
    val isTabular = viewModel.clockViewModel.showSeconds
    val small = ClockFaces.width(0, text, isTabular, density)
    val shown = if (isLarge) ClockFaces.width(ClockFaces.STEPS, text, isTabular, density) else small

    Box(
        modifier
            .thenIf(onClick != null) {
                Modifier.clickable(role = Role.Button) {
                        Log.d(TAG, "Clock clicked, playing click sound")
                        view.playSoundEffect(SoundEffectConstants.CLICK)
                        onClick?.invoke()
                    }
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            }
            .semantics { contentDescription = text }
            .width(maxOf(shown, MinWidth)),
        contentAlignment = Alignment.CenterStart,
    ) {
        ElementWithValues(
            ShadeHeader.Elements.Clock,
            Modifier.size(maxOf(small, MinWidth), ClockFaces.height(density)).motionTestValues {
                ShadeHeader.Elements.Clock.currentAlpha()?.let { alpha ->
                    alpha exportAs ShadeHeaderMotionTestKeys.Alpha
                }
            },
        ) {
            val size by
                animateElementFloatAsState(
                    if (isLarge) 1f else 0f,
                    ShadeHeader.Values.ClockSize,
                    canOverflow = false,
                )
            content {
                Spacer(
                    Modifier.fillMaxSize().drawBehind {
                        val paint = ClockFaces.at(size, text, isTabular, this)
                        paint.color = color.toArgb()
                        val x =
                            if (layoutDirection == LayoutDirection.Ltr) 0f
                            else this.size.width - paint.measureText(text)
                        val y = (this.size.height - paint.ascent() - paint.descent()) / 2
                        drawIntoCanvas { it.nativeCanvas.drawText(text, x, y, paint) }
                    }
                )
            }
        }
    }
}

/**
 * The font on its way from small to large. Every variation is a typeface of its own that the system
 * has to make, so there are only a few, for all clocks together. Between two of them, the nearest
 * one is stretched to the width that the text would have. Only for the main thread.
 */
private object ClockFaces {
    const val STEPS = 10
    private val SmallSize = 14.sp
    private val LargeSize = 44.sp
    private const val MEASURED_SIZE = 100f

    private val paints = arrayOfNulls<Paint>(STEPS + 1)
    private val widths = FloatArray(STEPS + 1)
    private var text = ""
    private var isTabular = false

    fun at(progress: Float, text: String, isTabular: Boolean, density: Density): Paint {
        use(text, isTabular)
        val place = progress.coerceIn(0f, 1f) * STEPS
        val step = place.toInt().coerceAtMost(STEPS - 1)
        val nearest = place.roundToInt()
        // At the ends there is nothing to stretch, and no need for the next one
        val stretch =
            if (place == nearest.toFloat()) 1f
            else lerp(width(step), width(step + 1), place - step) / width(nearest)
        return paint(nearest).apply {
            textScaleX = stretch
            textSize = with(density) { lerp(SmallSize.toPx(), LargeSize.toPx(), progress) }
        }
    }

    fun width(step: Int, text: String, isTabular: Boolean, density: Density): Dp {
        use(text, isTabular)
        val size = if (step == 0) SmallSize else LargeSize
        return with(density) { (width(step) / MEASURED_SIZE * size.toPx()).toDp() }
    }

    /** The height of a line of the small one. */
    fun height(density: Density): Dp =
        with(density) {
            paint(0).run {
                textSize = SmallSize.toPx()
                (descent() - ascent()).toDp()
            }
        }

    private fun use(text: String, isTabular: Boolean) {
        if (text == this.text && isTabular == this.isTabular) return
        this.text = text
        this.isTabular = isTabular
        widths.fill(0f)
        for (paint in paints) paint?.fontFeatureSettings = features()
    }

    private fun features() = if (isTabular) "'tnum'" else null

    private fun paint(step: Int) =
        paints[step]
            ?: Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                val p = step.toFloat() / STEPS
                typeface = Typeface.create("fundamental-sans-rounded", Typeface.NORMAL)
                fontVariationSettings =
                    "'ROND' 100, 'wght' ${lerp(650f, 540f, p)}, " +
                        "'wdth' ${lerp(100f, 150f, p)}, 'opsz' ${lerp(14f, 32f, p)}"
                fontFeatureSettings = features()
                paints[step] = this
            }

    private fun width(step: Int): Float {
        if (widths[step] == 0f) {
            widths[step] =
                paint(step).run {
                    textScaleX = 1f
                    textSize = MEASURED_SIZE
                    measureText(text)
                }
        }
        return widths[step]
    }
}

private val MinWidth = 48.dp
private const val TAG = "ShadeHeader"
