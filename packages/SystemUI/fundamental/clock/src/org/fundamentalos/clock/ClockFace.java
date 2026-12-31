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

import android.content.Context;
import android.graphics.Canvas;

import java.util.List;

/**
 * A clock of the lock screen. Each comes in an app of its own, signed with the key of the platform, and is loaded into
 * SystemUI and the theme picker.
 *
 * <p>The app declares a service with {@link #ACTION} that has the name of the subclass, and in it {@link #META_ID} and
 * {@link #META_VERSION}. It is never started. Of the classes around it a clock only sees this package and the framework;
 * everything else it has to bring along. So neither side has to know how the other one is built.
 *
 * <p>A clock only draws itself, in the size it is given. Where it is, what it is made of, and that it moves against
 * burn-in are matters of the lock screen. If anything is thrown here, the lock screen shows its built-in clock instead.
 *
 * <p>Everything is called on the main thread.
 */
public abstract class ClockFace {
    public static final String ACTION = "org.fundamentalos.clock.action.CLOCK";
    /** What the settings call this clock. It must never change. */
    public static final String META_ID = "org.fundamentalos.clock.id";
    /** The {@link #VERSION} it was built for. */
    public static final String META_VERSION = "org.fundamentalos.clock.version";
    /** Goes up when existing clocks can no longer be used. */
    public static final int VERSION = 1;

    /** That of the clock's app, for its resources. */
    protected final Context context;

    protected final ClockHost host;

    protected ClockFace(Context context, ClockHost host) {
        this.context = context;
        this.host = host;
    }

    /** For the user. */
    public abstract String getName();

    /** Its usual height in dp. */
    public abstract float getMinHeight();

    /** How high the user can make it, in dp. */
    public float getMaxHeight(ClockSettings settings) {
        return getMinHeight();
    }

    /** What the user can change about it. One option may depend on what has been chosen for another. */
    public List<ClockOption> getOptions(ClockSettings settings) {
        return List.of();
    }

    /** Otherwise it is only drawn once a minute. */
    public boolean showsSeconds() {
        return false;
    }

    /** The lock screen leaves out its own date then, and the clock takes its place. */
    public boolean showsDate() {
        return false;
    }

    /** Draws in white; the lock screen turns that into the material or the colour the user has chosen. */
    public abstract void draw(Canvas canvas, ClockFrame frame);

    /** Whether there is anything for {@link #drawHands}. */
    public boolean hasHands() {
        return false;
    }

    /** Hands, also in white, on top of what {@link #draw} has drawn. The lock screen makes them a little brighter. */
    public void drawHands(Canvas canvas, ClockFrame frame) {}

    /** Whether there is anything for {@link #drawSecondary}. */
    public boolean hasSecondary() {
        return false;
    }

    /**
     * What only accompanies the time, such as the marks of the minutes or a second hand: also in white, on top of the
     * rest. The lock screen makes it of a material that lets more of the wallpaper through.
     */
    public void drawSecondary(Canvas canvas, ClockFrame frame) {}

    /** Shows what an item of a {@link ClockOption.Choice} looks like, in white, on a small tile. */
    public void drawItem(Canvas canvas, float width, float height, String option, String item) {}
}
