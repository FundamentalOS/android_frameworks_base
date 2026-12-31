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

package org.fundamentalos.lockscreen.config

import android.content.res.Resources
import androidx.compose.ui.unit.coerceIn
import org.fundamentalos.clock.ClockSettings
import org.fundamentalos.lockscreen.R
import org.json.JSONArray
import org.json.JSONObject

/** Everything the editor can change, except for the corner buttons: the system keeps those itself. The lock screen, the editor and the previews all read this. */
data class LockscreenConfig(
    val clock: String = "digital",
    /** In dp; 0 is the clock's own default. */
    val clockHeight: Float = 0f,
    val widgets: List<Widget> = emptyList(),
    val widgetPlace: WidgetPlace = WidgetPlace.BelowClock,
    /** Only matters where the lunar calendar is used at all. */
    val lunar: Boolean = true,
    /** What the user has chosen for the options of the clocks, by their ids. */
    val clockOptions: Map<String, String> = emptyMap(),
    /** ARGB; null: the material, which takes its colour from the wallpaper. */
    val color: Int? = null,
    /** The packages of the apps whose widgets may show something while the phone is locked. Our own need not ask. */
    val publicApps: Set<String> = emptySet(),
) {
    val clockSettings get() = ClockSettings(clockOptions)

    fun hasBattery(resources: Resources) = resources.getString(R.string.config_fundamental_lockscreen_battery_widget)
        .let { battery -> widgets.any { it is Widget.Provided && it.id == battery } }

    fun toJson(): String = JSONObject()
        .put("version", 1)
        .put("clock", clock)
        .put("clockHeight", clockHeight.toDouble())
        .put("widgetPlace", widgetPlace.name)
        .put("widgets", JSONArray(widgets.map {
            when (it) {
                is Widget.App -> JSONObject().put("type", "app").put("component", it.component)
                is Widget.Provided -> JSONObject().put("type", "provided").put("id", it.id).put("columns", it.columns)
            }
        }))
        .put("lunar", lunar)
        .put("clockOptions", JSONObject(clockOptions))
        .putOpt("color", color)
        .put("publicApps", JSONArray(publicApps))
        .toString()

    companion object {
        const val COLUMNS = 4

        /** For somebody who has not changed anything yet. */
        fun default(resources: Resources) =
            LockscreenConfig(widgets = resources.getStringArray(R.array.config_fundamental_lockscreen_widgets).map {
                val columns = it.substringAfterLast(':', "")
                if (columns.isEmpty()) Widget.App(it) else Widget.Provided(it.substringBeforeLast(':'), columns.toInt())
            })

        /** The [default] if there is nothing in [s], or something that cannot be read. */
        fun fromJson(s: String?, resources: Resources): LockscreenConfig = try {
            val o = JSONObject(s!!)
            val a = o.getJSONArray("widgets")
            LockscreenConfig(
                o.getString("clock"),
                o.getDouble("clockHeight").toFloat(),
                (0 until a.length()).mapNotNull {
                    val w = a.getJSONObject(it)
                    when (w.getString("type")) {
                        "app" -> Widget.App(w.getString("component"))
                        "provided" -> Widget.Provided(w.getString("id"), w.getInt("columns").coerceIn(1, 2))
                        else -> null
                    }
                }.distinct().fold(emptyList()) { row, w -> if (row.sumOf(Widget::columns) + w.columns <= COLUMNS) row + w else row },
                WidgetPlace.valueOf(o.getString("widgetPlace")),
                o.optBoolean("lunar", true),
                o.optJSONObject("clockOptions")?.let { v -> v.keys().asSequence().associateWith { v.getString(it) } }.orEmpty(),
                if (o.has("color")) o.getInt("color") else null,
                o.optJSONArray("publicApps")?.let { v -> List(v.length(), v::getString).toSet() }.orEmpty(),
            )
        } catch (_: Exception) {
            default(resources)
        }
    }
}
