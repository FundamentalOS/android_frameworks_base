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
package org.fundamentalos.lockscreen.widget;

/** A widget as its app has declared it. */
parcelable WidgetInfo {
    /** The package, a slash and the id within it. Saved with the user's lock screen. */
    String id = "";
    /** In the language of the system. */
    String name = "";
    /** 1: round, 66 x 66 dp. 2: wide, 159 x 66 dp. The row has four columns. */
    int columns = 1;
    /** The name of the app. */
    String app = "";
    /** Comes with the system: nothing to ask the user about. */
    boolean isTrusted = false;
    /** Would like to be seen while the phone is locked. */
    boolean asksPublic = false;
    /** What it looks like, as WidgetLayout.toJson() writes it. */
    @nullable String preview;
}
