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

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

private val REGIONS = setOf("CN", "HK", "MO", "TW", "")

/** As they are written. */
data class LunarDate(val year: String, val month: String, val day: String) {
    override fun toString() = year + month + day
}

/** For Chinese as used in Greater China, else null. */
fun lunarDate(date: LocalDate, locale: Locale): LunarDate? {
    if (locale.language !in setOf("zh", "yue") || locale.country !in REGIONS) return null
    val traditional = locale.script == "Hant" || locale.script != "Hans" && locale.country in setOf("HK", "MO", "TW")

    fun entry(year: Int) = YEARS.getOrNull(year - FIRST_YEAR)
    fun start(year: Int, entry: Int) = LocalDate.of(year, 1, 1).plusDays((entry and 63).toLong())
    var year = date.year
    if (entry(year).let { it == null || date < start(year, it) }) year--
    val e = entry(year) ?: return null
    val leapMonth = e shr 6 and 15
    var day = ChronoUnit.DAYS.between(start(year, e), date).toInt()
    var i = 0
    while (true) {
        val length = 29 + (e shr (10 + i) and 1)
        if (day < length) break
        day -= length
        if (++i == if (leapMonth > 0) 13 else 12) return null
    }
    day++
    // The leap month follows the month whose number it repeats.
    val leap = leapMonth > 0 && i == leapMonth
    val month = if (leapMonth > 0 && i >= leapMonth) i else i + 1

    val name = when {
        month <= 10 -> "正二三四五六七八九十"[month - 1].toString()
        traditional -> if (month == 11) "十一" else "十二"
        else -> if (month == 11) "冬" else "腊"
    }
    val tens = when (day) {
        in 1..10 -> "初"
        in 11..19 -> "十"
        20 -> "二"
        in 21..29 -> "廿"
        else -> "三"
    }
    val cycle = "甲乙丙丁戊己庚辛壬癸"[(year - 4) % 10].toString() + "子丑寅卯辰巳午未申酉戌亥"[(year - 4) % 12] + "年"
    return LunarDate(cycle, (if (!leap) "" else if (traditional) "閏" else "闰") + name + "月", tens + "十一二三四五六七八九"[day % 10])
}

private const val FIRST_YEAR = 2020

/**
 * From the Hong Kong Observatory's tables. Not Android's ChineseCalendar: it calculates the new
 * moons too roughly and puts the new year of 2027 a day late.
 *
 * Bits 0-5: days from 1 January to the new year; 6-9: leap month or 0; from 10: the months with 30 days.
 */
private val YEARS = intArrayOf(
    0x54b918, 0x15582a, 0x2ad41f, 0x56c895, 0x1b4828, 0x3a959c, 0x1c942f, 0x192c24,
    0x325d59, 0x32ac2b, 0x156821, 0x2b58d6, 0x2da429, 0x5d4ade, 0x2d4831, 0x2c9426,
    0x692d9b, 0x292c2d, 0x12ac22, 0x156d57, 0x16b42a, 0x2da81f, 0x6d4895, 0x364828,
    0x7495dd, 0x34942f, 0x295424, 0x52b559, 0x12d82c, 0x16d420, 0x36a8d6, 0x3b2429,
    0x7a4a1f, 0x3a4831, 0x349826, 0x29599b, 0x295c2d, 0x155822, 0x1b5517, 0x1d542a,
    0x1d2420, 0x3a4cd4, 0x1a4c27, 0x54addc, 0x14ac2f, 0x296c23, 0x556959, 0x15a82c,
    0x2d9421, 0x5d2916, 0x2d2829, 0x6a561e, 0x2a5431, 0x14b425, 0x2ab59a, 0x2ad42d,
    0x16a823, 0x2e9517, 0x36942a, 0x352820, 0x7254d5, 0x325827, 0x6539dc, 0x15582f,
    0x2ad424, 0x56c959, 0x1b482c, 0x3a9421, 0x392917, 0x1a2c28, 0x325e1d, 0x12ac30,
    0x156c25, 0x2b599a, 0x2da82d, 0x1d4823, 0x5c9518, 0x2d142a, 0x2a2c1f, 0x526c94,
)
