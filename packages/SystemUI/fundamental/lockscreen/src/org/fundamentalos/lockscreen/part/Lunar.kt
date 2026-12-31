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

import android.icu.text.SimpleDateFormat
import android.icu.util.TimeZone
import android.icu.util.ULocale
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

private val REGIONS = setOf("CN", "HK", "MO", "TW", "")

/** As they are written. */
data class LunarDate(val year: String, val month: String, val day: String) {
    override fun toString() = year + month + day
}

private class Known(val date: LocalDate, val locale: Locale, val lunar: LunarDate)

/** The clocks ask for it in every frame, and ICU takes a while. */
@Volatile
private var last: Known? = null

/** For Chinese as used in Greater China, else null. */
fun lunarDate(date: LocalDate, locale: Locale): LunarDate? {
    if (locale.language !in setOf("zh", "yue") || locale.country !in REGIONS) return null
    last?.let { if (it.date == date && it.locale == locale) return it.lunar }
    return format(date, locale).also { last = Known(date, locale, it) }
}

private fun format(date: LocalDate, locale: Locale): LunarDate {
    val chinese = ULocale.forLocale(locale).setKeywordValue("calendar", "chinese")
    val noon = Date.from(date.atTime(12, 0).toInstant(ZoneOffset.UTC))
    // The day as it is always written there, such as 初一 or 廿三.
    fun part(pattern: String, numbers: String = "") =
        SimpleDateFormat(pattern, numbers, chinese).apply { timeZone = TimeZone.GMT_ZONE }.format(noon)
    val month = part("MMM")
    // ICU has 腊月 for the twelfth month of Simplified Chinese, but not the name that goes with it for the eleventh.
    val isSimplified = ULocale.addLikelySubtags(chinese).script == "Hans"
    return LunarDate(part("U年"), if (isSimplified) month.replace("十一月", "冬月") else month, part("d", "hanidays"))
}
