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

package org.fundamentalos.lockscreen.clock

import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import org.fundamentalos.clock.ClockFace
import org.fundamentalos.clock.ClockFrame
import org.fundamentalos.clock.ClockOption
import org.fundamentalos.clock.ClockSettings

/**
 * A clock as the rest of the lock screen sees it. Whatever goes wrong inside of it stays there: from then on [fallback]
 * takes its place.
 */
@Stable
class Clock internal constructor(val id: String, private val face: ClockFace, private val fallback: ClockFace? = null) {
    private var isBroken by mutableStateOf(false)
    private val main = Handler(Looper.getMainLooper())

    val name: String by lazy { ask { name } }

    /** Only changes if the clock breaks. */
    val showsSeconds: Boolean get() = ask { showsSeconds() }

    val showsDate: Boolean get() = ask { showsDate() }

    val hasHands: Boolean get() = ask { hasHands() }

    val hasSecondary: Boolean get() = ask { hasSecondary() }

    /** How high it may be; the lowest is the usual height. */
    fun heights(settings: ClockSettings): ClosedRange<Dp> = ask {
        val low = minHeight.coerceIn(LOWEST, HIGHEST)
        low.dp..getMaxHeight(settings).coerceIn(low, HIGHEST).dp
    }

    fun options(settings: ClockSettings): List<ClockOption> = ask { getOptions(settings) }

    fun draw(canvas: Canvas, frame: ClockFrame) = canvas.keep { ask { draw(canvas, frame) } }

    fun drawHands(canvas: Canvas, frame: ClockFrame) = canvas.keep { ask { drawHands(canvas, frame) } }

    fun drawSecondary(canvas: Canvas, frame: ClockFrame) = canvas.keep { ask { drawSecondary(canvas, frame) } }

    fun drawItem(canvas: Canvas, size: Size, option: String, item: String) =
        canvas.keep { ask { drawItem(canvas, size.width, size.height, option, item) } }

    private fun <T> ask(question: ClockFace.() -> T): T {
        if (fallback == null) return face.question()
        if (isBroken) return fallback.question()
        return try {
            face.question()
        } catch (e: Exception) {
            replace(e, question)
        } catch (e: LinkageError) { // built for something else
            replace(e, question)
        }
    }

    private fun <T> replace(reason: Throwable, question: ClockFace.() -> T): T {
        Log.e(TAG, "clock $id does not work", reason)
        main.post { isBroken = true } // not while something is composed or drawn
        return fallback!!.question()
    }

    /** It may have stopped half way. */
    private inline fun Canvas.keep(draw: () -> Unit) {
        val count = save()
        draw()
        restoreToCount(count)
    }

    private companion object {
        const val LOWEST = 40f
        const val HIGHEST = 480f
    }
}

internal const val TAG = "LockscreenClock"
