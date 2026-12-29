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

package org.fundamentalos.lockscreen.config

sealed interface Widget {
    /** How many of the row's four columns it takes. */
    val columns: Int get() = 1

    data class App(val component: String) : Widget
    /**
     * Supplied by an app; [id] is its package, a slash and the id it has given to the widget. The width is kept here,
     * so that the row looks right before the app answers.
     */
    data class Provided(val id: String, override val columns: Int) : Widget {
        val packageName get() = id.substringBefore('/')
    }
}

enum class WidgetPlace { BelowClock, Bottom }
