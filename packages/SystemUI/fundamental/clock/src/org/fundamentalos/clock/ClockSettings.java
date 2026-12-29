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

import java.util.Map;

/**
 * What the user has chosen, by the id of the {@link ClockOption}. It may come from another clock or an older version of
 * this one, so a clock has to cope with items it does not know.
 */
public final class ClockSettings {
    private final Map<String, String> mValues;

    public ClockSettings(Map<String, String> values) {
        mValues = Map.copyOf(values);
    }

    /** The id of the item, or null if the user has not chosen any. */
    public String getItem(String option) {
        return mValues.get(option);
    }

    public int getNumber(String option, int min, int max, int initial) {
        final String value = mValues.get(option);
        try {
            return value == null ? initial : Math.clamp(Integer.parseInt(value), min, max);
        } catch (NumberFormatException e) {
            return initial;
        }
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ClockSettings && ((ClockSettings) other).mValues.equals(mValues);
    }

    @Override
    public int hashCode() {
        return mValues.hashCode();
    }
}
