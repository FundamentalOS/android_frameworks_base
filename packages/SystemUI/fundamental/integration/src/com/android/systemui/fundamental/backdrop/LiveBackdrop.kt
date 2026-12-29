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
import android.graphics.Color.alpha
import android.graphics.Color.blue
import android.graphics.Color.green
import android.graphics.Color.red
import androidx.annotation.MainThread
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.fundamentalos.ui.material.Backdrop
import org.fundamentalos.ui.material.Material

/**
 * The backdrop whose pictures are replaced while it is shown. There is only one object for all wallpapers, because
 * a new one composes the whole lock screen again. Without a picture every material is plain, and the readings, which
 * the user's own colour depends on, stay as they were.
 */
@Stable
class LiveBackdrop : Backdrop {
    override var dim by mutableFloatStateOf(0f)
        private set

    override var dozeScrim by mutableFloatStateOf(Backdrop.dozeScrimFor(1.0))
        private set

    override var behind by mutableFloatStateOf(0f)
        private set

    private var pictures by mutableStateOf<Map<Material, ImageBitmap>>(emptyMap())
    /** What was shown before. Kept for one more picture, so that nothing that is being drawn changes. */
    @Volatile private var previous: Map<Material, ImageBitmap> = emptyMap()

    private val _wanted = MutableStateFlow(ALWAYS)
    /** The materials that are in use. */
    val wanted: StateFlow<Set<Material>> = _wanted.asStateFlow()

    val isBlank: Boolean
        get() = pictures.isEmpty()

    override val soft: ImageBitmap
        get() = blurred(SOFT)

    override fun blurred(m: Material): ImageBitmap {
        if (m !in _wanted.value) _wanted.update { it + m }
        return pictures[m] ?: PLAIN.getOrPut(m) { onePixel(plain(m)) }
    }

    /** Has all of [materials] made from the next picture on; null: only what the lock screen itself needs. */
    fun want(materials: Collection<Material>?) = _wanted.update { if (materials == null) ALWAYS else it + materials }

    fun lacks(materials: Set<Material>): Boolean = !pictures.keys.containsAll(materials)

    fun isInUse(picture: Bitmap): Boolean =
        (pictures.values + previous.values).any { it.asAndroidBitmap() === picture }

    @MainThread
    fun show(new: Map<Material, ImageBitmap>, dim: Float, behind: Float, dozeScrim: Float) {
        replace(new)
        this.dim = dim
        this.behind = behind
        this.dozeScrim = dozeScrim
    }

    @MainThread fun blank() = replace(emptyMap())

    /**
     * On the main thread, so that no picture is recycled in the middle of drawing with it. What was recorded with it
     * before has a reference of its own. Every picture is in one map only.
     */
    private fun replace(new: Map<Material, ImageBitmap>) {
        val shown = pictures
        val old = previous
        previous = shown
        pictures = new
        old.values.forEach { it.asAndroidBitmap().recycle() }
    }

    companion object {
        private val ALWAYS = setOf(Material.Text, Material.Control)
        /** [soft] is only blurred. */
        private val SOFT = Material(1f, 1f, 0f)
        /** Only used while drawing, which is on the main thread. */
        private val PLAIN = HashMap<Material, ImageBitmap>()

        /** [m] without a wallpaper. It is white unless the symbols on it are, too. */
        fun plain(m: Material): Color =
            when {
                m == SOFT -> Color.Black
                m == Material.Text || m.ink.luminance() < .5f -> Color.White
                else -> m.doze
            }

        private fun onePixel(color: Color): ImageBitmap =
            Bitmap.createBitmap(intArrayOf(color.toArgb()), 1, 1, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

/** What the wallpaper looks like, in the same terms as [org.fundamentalos.ui.material.StillBackdrop] but from fewer sums. */
class Readings(
    val dim: Float,
    val behind: Float,
    val dozeScrim: Float,
    /**
     * The system makes a wallpaper darker by making all of it a little transparent, with black behind it. It does so by
     * itself with every one that is neither dark nor bright.
     */
    val opacity: Float,
) {
    /**
     * A small step from here towards [goal]. The clock's colour and the shade follow a moving wallpaper slowly, and
     * not at all while it only wavers around the same value.
     */
    fun towards(goal: Readings, isMoving: Boolean): Readings =
        if (!isMoving && abs(goal.behind - behind) < BEHIND_SLACK && abs(goal.dim - dim) < DIM_SLACK) {
            if (goal.opacity == opacity) this else Readings(dim, behind, dozeScrim, goal.opacity)
        } else Readings(step(dim, goal.dim, DIM_STEP), step(behind, goal.behind, BEHIND_STEP), goal.dozeScrim, goal.opacity)

    companion object {
        private const val BEHIND_SLACK = .04f
        private const val BEHIND_STEP = .012f
        private const val DIM_SLACK = .008f
        private const val DIM_STEP = .002f
        /** Of 255. With less than this there is nothing to see of it anyway. */
        private const val MIN_ALPHA = 13
        private const val ALPHA_SLACK = 5

        private val LINEAR = DoubleArray(256) { Backdrop.linear(it / 255f) }

        /** Ends at exactly [to], which is how the caller knows that it is over. */
        private fun step(from: Float, to: Float, by: Float) =
            if (abs(to - from) <= by) to else if (to > from) from + by else from - by

        /** Null if there are holes in the picture: the wallpaper has gone, or it is not there yet. */
        fun of(pixels: IntArray, w: Int, h: Int): Readings? {
            val most = pixels.maxOf { alpha(it) }
            if (most < MIN_ALPHA || pixels.any { alpha(it) < most - ALPHA_SLACK }) return null
            // The colours come without the transparency.
            val opacity = (most / 2.55f).roundToInt() / 100f
            val area = (h * Backdrop.BEHIND_TOP).toInt() until (h * Backdrop.BEHIND_BOTTOM).toInt()
            var sum = 0.0
            for (i in area.first * w until (area.last + 1) * w) sum += luminance(pixels[i], opacity)
            val dim = Backdrop.dimFor(sum / (area.count() * w))
            var behind = 0.0
            var luma = 0.0
            for (y in 0 until h) {
                val k = opacity * (1 - dim * (1 - y / (h * Backdrop.DIM_END)).coerceAtLeast(0f))
                var row = 0.0
                for (x in y * w until (y + 1) * w) {
                    val p = pixels[x]
                    row += .2126 * red(p) + .7152 * green(p) + .0722 * blue(p)
                    if (y in area) behind += luminance(p, k)
                }
                luma += row * k / 255
            }
            return Readings(dim, (behind / (area.count() * w)).toFloat(), Backdrop.dozeScrimFor(luma / (w * h)), opacity)
        }

        private fun luminance(p: Int, k: Float) =
            .2126 * linear(red(p) * k) + .7152 * linear(green(p) * k) + .0722 * linear(blue(p) * k)

        private fun linear(channel: Float) = LINEAR[(channel + .5f).toInt()]
    }
}
