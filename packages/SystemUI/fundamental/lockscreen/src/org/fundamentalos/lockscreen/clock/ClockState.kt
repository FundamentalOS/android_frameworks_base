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

import java.time.LocalDateTime

/** What a clock may show. Lambdas are read while drawing, so a tick does not lay anything out again. */
class ClockState(
    /** Changes every second. */
    val time: () -> LocalDateTime,
    /** Changes every minute: enough for a clock without a second hand. */
    val minute: () -> LocalDateTime,
    val is24Hour: Boolean,
    val doze: () -> Float = { 0f },
)
