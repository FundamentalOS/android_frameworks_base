/*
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

package com.android.systemui.fundamental.backdrop

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.HardwareBufferRenderer
import android.graphics.HardwareBufferRenderer.RenderResult
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.hardware.HardwareBuffer
import java.time.Duration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.fundamentalos.ui.material.Backdrop
import org.fundamentalos.ui.material.Material

/**
 * Makes the pictures of the materials on the GPU: the shade over the top, the blur, then the new colours, as
 * [org.fundamentalos.ui.material.StillBackdrop] does it. [scale] is the size of a dp in these pictures.
 *
 * Every material has up to three buffers in turn: one is shown, one was shown before, one is drawn into.
 * Not for the main thread.
 */
class MaterialRenderer(private val width: Int, private val height: Int, private val scale: Float) : AutoCloseable {
    private val targets = HashMap<Material, MutableList<Target>>()

    /**
     * Null if it did not work. [opacity] is that of [source] where there is a wallpaper. [isInUse] tells which of the
     * pictures it made before may not be drawn over.
     */
    suspend fun render(
        source: Bitmap,
        dim: Float,
        opacity: Float,
        material: Material,
        isInUse: (Bitmap) -> Boolean,
    ): Bitmap? {
        val list = targets.getOrPut(material) { mutableListOf() }
        val target =
            list.firstOrNull { t -> t.picture?.let(isInUse) != true } ?: Target(material).also(list::add)
        return target.draw(source, dim, opacity)
    }

    override fun close() {
        targets.values.flatten().forEach { it.close() }
        targets.clear()
    }

    private fun effect(m: Material, opacity: Float): RenderEffect {
        val plain = LiveBackdrop.plain(m)
        val colours =
            RuntimeShader(COLOURS).apply {
                setFloatUniform("contrast", m.contrast)
                setFloatUniform("saturation", m.saturation)
                setFloatUniform("add", m.add)
                setFloatUniform("white", m.white)
                setFloatUniform("cap", m.cap)
                setFloatUniform("lift", m.lift)
                setFloatUniform("plain", plain.red, plain.green, plain.blue)
                setFloatUniform("opacity", opacity)
            }
        // The inverse of what the system makes of a radius, because ours is a standard deviation.
        val radius = (m.sigma * scale - .5f).coerceAtLeast(.01f) / .57735f
        return RenderEffect.createChainEffect(
            RenderEffect.createRuntimeShaderEffect(colours, "content"),
            RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP),
        )
    }

    private inner class Target(private val material: Material) {
        private var opacity = Float.NaN
        private val buffer = HardwareBuffer.create(width, height, PixelFormat.RGBA_8888, 1, USAGE)
        private val renderer = HardwareBufferRenderer(buffer)
        private val node =
            // Not with apply(): in there, width and height are those of the node.
            RenderNode("FundamentalBackdrop").also {
                it.setPosition(0, 0, width, height)
            }
        private val copy = Paint().apply { blendMode = BlendMode.SRC }
        private val shade = Paint().apply { blendMode = BlendMode.SRC_ATOP }

        /** The last one made from the buffer. It has to be a new object each time, or it is not drawn again. */
        var picture: Bitmap? = null
            private set

        suspend fun draw(source: Bitmap, dim: Float, opacity: Float): Bitmap? {
            if (opacity != this.opacity) {
                node.setRenderEffect(effect(material, opacity))
                this.opacity = opacity
            }
            shade.shader =
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    height * Backdrop.DIM_END,
                    Color.argb(dim, 0f, 0f, 0f),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            val canvas = node.beginRecording()
            try {
                canvas.drawBitmap(source, 0f, 0f, copy)
                // Only on the wallpaper: a hole in it stays one.
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), shade)
            } finally {
                node.endRecording()
            }
            renderer.setContentRoot(node)
            val done = CompletableDeferred<RenderResult>()
            // Called on the render thread, which only passes it on.
            renderer.obtainRenderRequest().setColorSpace(SRGB).draw(Runnable::run) {
                if (!done.complete(it)) it.fence.close()
            }
            val result =
                try {
                    withTimeoutOrNull(TIMEOUT.toMillis()) { done.await() }
                } finally {
                    done.cancel()
                } ?: return null
            // An invalid fence has nothing to wait for, but await() says false.
            val isDrawn = result.fence.use { !it.isValid || it.await(TIMEOUT) }
            if (!isDrawn || result.status != RenderResult.SUCCESS) return null
            return Bitmap.wrapHardwareBuffer(buffer, SRGB).also { picture = it }
        }

        /** The picture that is still shown keeps the memory of the buffer. */
        fun close() {
            renderer.close()
            buffer.close()
        }
    }

    private companion object {
        const val USAGE = HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE
        val TIMEOUT: Duration = Duration.ofMillis(500)
        val SRGB: ColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)

        /** The same as StillBackdrop.recolour(). Where there is no wallpaper, it is [plain]. */
        const val COLOURS =
            """
            uniform shader content;
            uniform float contrast;
            uniform float saturation;
            uniform float add;
            uniform float white;
            uniform float cap;
            uniform float lift;
            uniform float3 plain;
            uniform float opacity;

            half4 main(float2 p) {
                float4 s = float4(content.eval(p));
                float there = clamp(s.a / opacity, 0.0, 1.0);
                // Still as dark as on black, which is how the display shows it.
                float3 c = s.rgb / max(there, 0.004);
                float l = dot(c, float3(0.2126, 0.7152, 0.0722));
                if (cap < 1.0 && l > 0.0) {
                    float m = cap * (1.0 - exp(-l / cap));
                    c *= m / l;
                    l = m;
                }
                float a = add + lift * (1.0 - clamp((l - 0.38) / 0.12, 0.0, 1.0));
                c = clamp(contrast * (l + saturation * (c - l)) + a, 0.0, 1.0);
                c += white * (1.0 - c);
                return half4(half3(mix(plain, c, there)), 1.0);
            }
            """
    }
}
