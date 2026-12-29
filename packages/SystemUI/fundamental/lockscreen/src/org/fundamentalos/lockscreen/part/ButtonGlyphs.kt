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

package org.fundamentalos.lockscreen.part

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable
import kotlin.math.abs
import org.fundamentalos.ui.icon.Glyph

/**
 * Our symbol for one of the system's quick affordances. The ids are those of SystemUI, which its CustomizationProvider
 * hands out as well. Null for one we do not know and for the shortcuts to apps: they come with an icon of their own.
 */
fun buttonGlyph(affordanceId: String): Glyph? = when (affordanceId) {
    "camera" -> Glyph.Camera
    "video_camera" -> Glyph.VideoCamera
    "flashlight" -> Glyph.Flashlight
    "do_not_disturb" -> Glyph.DoNotDisturb
    "mute" -> Glyph.BellOff
    "wallet" -> Glyph.Wallet
    "qr_code_scanner" -> Glyph.QrCode
    "home" -> Glyph.Home
    "create_note" -> Glyph.Note
    "now_playing" -> Glyph.Music
    "fundamental_calculator" -> Glyph.Calculator
    "fundamental_calendar" -> Glyph.Calendar
    "app_launch_setup" -> Glyph.Plus
    else -> null
}

/**
 * Whether this is a shape in a single colour on nothing, which may be drawn in any other colour. The icons of apps
 * are often pictures, of which only a blot would be left.
 */
internal fun Drawable.isSymbol(): Boolean {
    val bitmap = Bitmap.createBitmap(PROBE, PROBE, Bitmap.Config.ARGB_8888)
    setBounds(0, 0, PROBE, PROBE)
    try {
        draw(Canvas(bitmap))
    } catch (_: IllegalArgumentException) {
        return false // a bitmap that only the GPU can read
    }
    val pixels = IntArray(PROBE * PROBE).also { bitmap.getPixels(it, 0, PROBE, 0, 0, PROBE, PROBE) }
    val solid = pixels.filter { Color.alpha(it) > 200 }
    val first = solid.firstOrNull() ?: return true
    fun near(a: Int, b: Int) = abs(a - b) < 40
    return solid.size < pixels.size * .8f && solid.all {
        near(Color.red(it), Color.red(first)) && near(Color.green(it), Color.green(first)) &&
            near(Color.blue(it), Color.blue(first))
    }
}

private const val PROBE = 32
