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

import java.util.List;

/** Something about a clock that the user can change. The theme picker makes the controls for it. */
public abstract class ClockOption {
    /** Clocks that use the same id share what the user has chosen. */
    public final String id;
    /** For the user. */
    public final String label;

    private ClockOption(String id, String label) {
        this.id = id;
        this.label = label;
    }

    /** One of several items. The first one is the default. */
    public static final class Choice extends ClockOption {
        public final List<Item> items;

        public Choice(String id, String label, List<Item> items) {
            super(id, label);
            this.items = List.copyOf(items);
        }
    }

    /** See {@link ClockFace#drawItem}. */
    public static final class Item {
        public final String id;
        /** For the user. */
        public final String label;

        public Item(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    /** A number from {@link #min} to {@link #max}. */
    public static final class Range extends ClockOption {
        public final int min;
        public final int max;
        public final int initial;

        public Range(String id, String label, int min, int max, int initial) {
            super(id, label);
            this.min = min;
            this.max = max;
            this.initial = initial;
        }
    }
}
