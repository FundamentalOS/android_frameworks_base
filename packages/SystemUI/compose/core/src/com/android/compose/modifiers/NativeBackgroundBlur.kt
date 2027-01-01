/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.compose.modifiers

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.android.internal.graphics.drawable.BackgroundBlurDrawable
import kotlin.math.roundToInt

/**
 * A modifier that draws a native hardware-accelerated background blur behind the composable using
 * [android.view.ViewRootImpl.createBackgroundBlurDrawable].
 *
 * The blur is performed and composited by SurfaceFlinger behind the window surface.
 *
 * Since Canvas clipping does not affect SurfaceFlinger, [cornerRadius] must be supplied directly to
 * clip the blur region.
 *
 * The blur radius and the opacity are read from [blurRadiusProvider] and [alphaProvider] outside of
 * composition to avoid recompositions during animations. They reach SurfaceFlinger with the frame
 * that is drawn next, whether or not the content of this composable is drawn in it.
 *
 * @param cornerRadius The corner radius of the native blur region.
 * @param blurRadiusProvider A provider that returns the blur radius in pixels, evaluated with
 *   [Density].
 * @param alphaProvider A provider that returns how much the blur covers what is behind it. There is
 *   no blur region at 0.
 */
fun Modifier.nativeBackgroundBlur(
    cornerRadius: Dp,
    alphaProvider: () -> Float = { 1f },
    blurRadiusProvider: Density.() -> Int,
): Modifier = this then NativeBackgroundBlurElement(cornerRadius, alphaProvider, blurRadiusProvider)

private data class NativeBackgroundBlurElement(
    val cornerRadius: Dp,
    val alphaProvider: () -> Float,
    val blurRadiusProvider: Density.() -> Int,
) : ModifierNodeElement<NativeBackgroundBlurNode>() {

    override fun create(): NativeBackgroundBlurNode =
        NativeBackgroundBlurNode(cornerRadius, alphaProvider, blurRadiusProvider)

    override fun update(node: NativeBackgroundBlurNode) {
        node.cornerRadius = cornerRadius
        node.alphaProvider = alphaProvider
        node.blurRadiusProvider = blurRadiusProvider
        node.updateRegion()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "nativeBackgroundBlur"
        properties["cornerRadius"] = cornerRadius
    }
}

private class NativeBackgroundBlurNode(
    var cornerRadius: Dp,
    var alphaProvider: () -> Float,
    var blurRadiusProvider: Density.() -> Int,
) : Modifier.Node(), DrawModifierNode, ObserverModifierNode, CompositionLocalConsumerModifierNode {

    private var drawable: BackgroundBlurDrawable? = null
    private var isRegionMissing = false

    override fun onAttach() {
        updateRegion()
    }

    override fun onDetach() {
        removeRegion()
    }

    override fun onObservedReadsChanged() {
        updateRegion()
    }

    override fun onDensityChange() {
        updateRegion()
    }

    /**
     * Not while drawing: the regions of a frame are collected right before that, so that they would
     * be one frame late, and the last change would wait for a frame that may not come.
     */
    fun updateRegion() {
        var blurRadius = 0
        var alpha = 0
        observeReads {
            blurRadius = requireDensity().blurRadiusProvider()
            alpha = (alphaProvider().coerceIn(0f, 1f) * 255).roundToInt()
        }
        if (blurRadius <= 0 || alpha == 0) {
            removeRegion()
        } else {
            val d = drawable ?: createDrawable()?.also { drawable = it }
            isRegionMissing = d == null
            if (d == null) return
            d.setCornerRadius(with(requireDensity()) { cornerRadius.toPx() })
            d.setBlurRadius(blurRadius)
            d.setAlpha(alpha)
        }
        invalidateDraw()
    }

    /**
     * Gives the drawable up instead of keeping it for the next time. A region loses its place when
     * the content fades out completely, and does not always get it back.
     */
    private fun removeRegion() {
        drawable?.setBlurRadius(0)
        drawable = null
        isRegionMissing = false
    }

    override fun ContentDrawScope.draw() {
        // There was no window yet
        if (isRegionMissing) updateRegion()
        drawable?.let { d ->
            d.setBounds(0, 0, size.width.toInt(), size.height.toInt())
            drawIntoCanvas { canvas -> d.draw(canvas.nativeCanvas) }
        }
        drawContent()
    }

    private fun createDrawable(): BackgroundBlurDrawable? =
        currentValueOf(LocalView).viewRootImpl?.createBackgroundBlurDrawable()?.apply {
            setBlurRadius(0)
            setXfermode(null)
        }
}
