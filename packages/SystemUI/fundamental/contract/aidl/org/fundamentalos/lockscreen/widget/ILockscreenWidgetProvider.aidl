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

import org.fundamentalos.lockscreen.widget.ILockscreenWidgetCallback;
import org.fundamentalos.lockscreen.widget.WidgetInfo;

/**
 * Bound by the lock screen and its editor. The provider supplies data and a description of how to lay it out;
 * the lock screen draws. So a new widget only takes an update of the provider.
 *
 * Methods and fields are only ever added, at the end and with the next number. The other side may be older or
 * newer: ask getVersion() before calling anything that was not there in version 1.
 */
interface ILockscreenWidgetProvider {
    const int VERSION = 1;

    int getVersion() = 0;

    /** Everything the user can choose from, in the order in which the editor shows it. */
    List<WidgetInfo> getWidgets() = 1;

    /**
     * The widgets this callback wants to hear about, in place of those it named before; none ends it. The
     * current content of each follows at once, and then again whenever it changes. The provider drops a
     * callback whose process is gone.
     */
    oneway void setObserved(ILockscreenWidgetCallback callback, in String[] ids) = 2;
}
