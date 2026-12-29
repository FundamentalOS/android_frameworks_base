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

package com.android.systemui.fundamental.indication

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import androidx.compose.ui.graphics.Color
import androidx.core.view.children
import androidx.core.view.isVisible
import com.android.systemui.keyguard.KeyguardIndication
import com.android.systemui.res.R
import com.android.systemui.statusbar.phone.KeyguardIndicationTextView
import org.fundamentalos.lockscreen.part.StatusText
import org.fundamentalos.ui.component.ROLLING_MILLIS

/**
 * Takes the place of AOSP's KeyguardIndicationArea, with the same two texts: one for the always-on display and one
 * for the lit lock screen. They keep everything but their looks: announcements, clicks, and when a message counts as
 * shown. [onMessage] gets what there is to draw.
 */
@SuppressLint("ViewConstructor")
class IndicationView(context: Context, private val onMessage: (Message?) -> Unit) : LinearLayout(context) {
    /** [isBatteryLevel]: only the number, which the always-on display shows while there is nothing else to say. */
    data class Message(val status: StatusText, val isBatteryLevel: Boolean)

    init {
        id = R.id.keyguard_indication_area
        orientation = VERTICAL
        gravity = Gravity.CENTER
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        for (textId in listOf(R.id.keyguard_indication_text, R.id.keyguard_indication_text_bottom)) {
            // Only as wide as the text, so that a tap next to the button does not count.
            addView(MessageView(textId), LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        }
    }

    override fun setVisibility(visibility: Int) {
        super.setVisibility(visibility)
        update()
    }

    private fun update() {
        val view = children.firstOrNull { it.isVisible } as MessageView?
        onMessage(if (isVisible) view?.message() else null)
    }

    private inner class MessageView(textId: Int) : KeyguardIndicationTextView(context) {
        private var onShown: Runnable? = null
        private val shown = Runnable {
            onShown?.run()
            onShown = null
        }

        init {
            id = textId
            gravity = Gravity.CENTER
            accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            // Large enough for a finger.
            minHeight = resources.getDimensionPixelSize(R.dimen.keyguard_indication_text_min_height)
            val side = (16 * resources.displayMetrics.density).toInt()
            setPadding(side, 0, side, 0)
            visibility = GONE
        }

        /** Without AOSP's animation: ours starts at once. */
        override fun switchIndication(
            text: CharSequence?,
            indication: KeyguardIndication?,
            animate: Boolean,
            onAnimationEnd: Runnable?,
        ) {
            super.switchIndication(text, indication, false, null)
            update()
            // On the always-on display a wake lock is held until then.
            if (onAnimationEnd != null) {
                onShown = onAnimationEnd
                removeCallbacks(shown)
                if (isAttachedToWindow) postDelayed(shown, ROLLING_MILLIS) else shown.run()
            }
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            removeCallbacks(shown)
            shown.run()
        }

        override fun clearMessages() {
            super.clearMessages()
            update()
        }

        override fun setVisibility(visibility: Int) {
            super.setVisibility(visibility)
            update()
        }

        override fun draw(canvas: Canvas) {}

        fun message(): Message? {
            val said = text.toString()
            if (said.isBlank()) return null
            val button = background != null
            val status = StatusText(said, Color(currentTextColor).takeIf { !button && it.isColourful() }, button)
            return Message(status, id == R.id.keyguard_indication_text && said.none(Char::isLetter))
        }

        /** The usual colour is black, white or grey, depending on the wallpaper, and the material does that better. */
        private fun Color.isColourful() = maxOf(red, green, blue) - minOf(red, green, blue) > .2f
    }
}
