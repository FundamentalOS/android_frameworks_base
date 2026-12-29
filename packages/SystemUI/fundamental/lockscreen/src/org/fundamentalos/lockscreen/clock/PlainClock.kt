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

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import java.time.format.DateTimeFormatter
import org.fundamentalos.clock.ClockFace
import org.fundamentalos.clock.ClockFrame
import org.fundamentalos.clock.ClockHost
import org.fundamentalos.lockscreen.R
import org.fundamentalos.ui.R as UiR

/** The built-in clock, for when there is no other or it does not work: the time in one line, and nothing to choose. */
internal class PlainClock(context: Context, host: ClockHost) : ClockFace(context, host) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = context.resources.getFont(UiR.font.inter)
        fontVariationSettings = "'wght' 500, 'opsz' 32"
        fontFeatureSettings = "'tnum', 'ss02'"
        textAlign = Paint.Align.CENTER
    }

    override fun getName(): String = context.getString(R.string.fundamental_clock_plain)

    override fun getMinHeight() = 96f

    override fun draw(canvas: Canvas, frame: ClockFrame) {
        paint.textSize = frame.height / DIGIT
        val text = frame.time.format(DateTimeFormatter.ofPattern(if (frame.is24Hour) "HH:mm" else "h:mm"))
        val width = paint.measureText(text)
        if (width > frame.width) paint.textSize *= frame.width / width
        canvas.drawText(text, frame.width / 2, frame.height, paint)
    }

    private companion object {
        /** How high Inter's digits are. */
        const val DIGIT = .728f
    }
}
