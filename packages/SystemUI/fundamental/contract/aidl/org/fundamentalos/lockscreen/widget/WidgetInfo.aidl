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

parcelable WidgetInfo {
    /** Never changes: it is saved with the user's lock screen. */
    String id = "";
    /** For the editor, in the language of the system. */
    String name = "";
    /** 1: round, 66 x 66 dp. 2: wide, 159 x 66 dp. The row has four columns. */
    int columns = 1;
}
