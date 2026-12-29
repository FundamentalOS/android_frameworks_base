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

import org.fundamentalos.lockscreen.widget.WidgetInfo;
import org.fundamentalos.widget.IWidgetCallback;

/**
 * What SystemUI offers to the lock screen editor. The editor does not talk to the apps itself, so that everything
 * they send is checked in one place. Both always come with the same build.
 */
interface IWidgetHost {
    /** Everything the user can choose from. No app is started for that. */
    List<WidgetInfo> getWidgets() = 0;

    /** As IWidgetProvider.setObserved(), with the full ids. Starts the apps the widgets belong to. */
    oneway void setObserved(IWidgetCallback callback, in String[] ids) = 1;
}
