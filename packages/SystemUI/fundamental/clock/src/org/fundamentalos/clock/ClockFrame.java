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

package org.fundamentalos.clock;

import java.time.LocalDateTime;
import java.util.List;

/** What a clock is to show at this moment. */
public final class ClockFrame {
    /** In pixels. */
    public final float width;

    public final float height;
    /** Pixels in a dp. */
    public final float density;

    public final LocalDateTime time;
    public final boolean is24Hour;
    /** From 0, lit, to 1, the always-on display, where few pixels should be bright and only the minute changes. */
    public final float doze;

    /** The month and the day of the lunar calendar as they are written, or nothing if the user does not want them. */
    public final List<String> lunarDate;

    public final ClockSettings settings;

    public ClockFrame(float width, float height, float density, LocalDateTime time, boolean is24Hour, float doze,
            List<String> lunarDate, ClockSettings settings) {
        this.width = width;
        this.height = height;
        this.density = density;
        this.time = time;
        this.is24Hour = is24Hour;
        this.doze = doze;
        this.lunarDate = List.copyOf(lunarDate);
        this.settings = settings;
    }
}
