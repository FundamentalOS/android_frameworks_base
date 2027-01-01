/*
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

package com.android.systemui.shade.highlight.shared.model

import android.app.smartspace.SmartspaceTarget
import com.android.systemui.common.shared.model.Icon

/** The one thing that is most worth telling now, as the system's Smartspace provider sees it. */
data class ShadeHighlight(
    val icon: Icon?,
    val title: String,
    val subtitle: String?,
    /** Smaller things after it, each with a symbol of its own. */
    val details: List<Detail>,
    val contentDescription: String?,
    /** What it was made from, to tell the provider what has become of it. */
    val target: SmartspaceTarget,
) {
    val id: String
        get() = target.smartspaceTargetId

    /** Whether there is something to open. */
    val isClickable: Boolean
        get() = target.headerAction?.pendingIntent != null

    data class Detail(val icon: Icon?, val text: String)
}
