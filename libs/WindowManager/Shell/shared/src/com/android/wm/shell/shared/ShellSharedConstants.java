/*
 * Copyright (C) 2024 The Android Open Source Project
 * Copyright (C) 2027 FundamentalOS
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

package com.android.wm.shell.shared;

/**
 * General shell-related constants that are shared with users of the library.
 */
public class ShellSharedConstants {
    public static final String KEY_EXTRA_SHELL_CAN_HAND_OFF_ANIMATION =
            "extra_shell_can_hand_off_animation";

    /**
     * Key in the options Bundle of a recents transition request. Set by the launcher when it has
     * parked the window of an app launch animation that was interrupted on the task leash and
     * wants the recents transition to leave the position of that leash alone, so the window can be
     * continued by the gesture from where it is.
     */
    public static final String KEY_EXTRA_FUNDAMENTAL_KEEP_TASK_TRANSFORM =
            "extra_fundamental_keep_task_transform";

    /**
     * Defines the max screen width or height in dp for a device to be considered a small tablet.
     *
     * @see android.view.WindowManager#LARGE_SCREEN_SMALLEST_SCREEN_WIDTH_DP
     */
    public static final int SMALL_TABLET_MAX_EDGE_DP = 960;
}
