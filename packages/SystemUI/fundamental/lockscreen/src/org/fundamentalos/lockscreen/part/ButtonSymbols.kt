/*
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
 */

package org.fundamentalos.lockscreen.part

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable
import kotlin.math.abs
import org.fundamentalos.lockscreen.R

/** Affordances that only our SystemUI has. */
const val AFFORDANCE_CALCULATOR = "fundamental_calculator"
const val AFFORDANCE_CALENDAR = "fundamental_calendar"

/**
 * Our drawable for one of the system's quick affordances. The ids are those of SystemUI, which its CustomizationProvider
 * hands out as well. Null for one we do not know and for the shortcuts to apps: they come with an icon of their own.
 */
fun buttonSymbol(affordanceId: String): Int? = when (affordanceId) {
    "camera" -> R.drawable.ic_fundamental_camera
    "video_camera" -> R.drawable.ic_fundamental_video_camera
    "flashlight" -> R.drawable.ic_fundamental_flashlight
    "do_not_disturb" -> R.drawable.ic_fundamental_do_not_disturb
    "mute" -> R.drawable.ic_fundamental_bell_off
    "wallet" -> R.drawable.ic_fundamental_wallet
    "qr_code_scanner" -> R.drawable.ic_fundamental_qr_code
    "home" -> R.drawable.ic_fundamental_home
    "create_note" -> R.drawable.ic_fundamental_note
    "now_playing" -> R.drawable.ic_fundamental_music
    AFFORDANCE_CALCULATOR -> R.drawable.ic_fundamental_calculator
    AFFORDANCE_CALENDAR -> R.drawable.ic_fundamental_calendar
    "app_launch_setup" -> R.drawable.ic_fundamental_plus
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
