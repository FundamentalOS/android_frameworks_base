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

package org.fundamentalos.lockscreen

/** What SystemUI, the editor and the widget provider have agreed on. */
object LockscreenContract {
    /** Settings.Secure, per user: the lock screen as the editor saved it, see LockscreenConfig.toJson(). */
    const val SETTING_CONFIG = "fundamental_lockscreen_config"
    /** Settings.Secure, per user: 1 shows this lock screen, which is the default, 0 that of AOSP. */
    const val SETTING_ENABLED = "fundamental_lockscreen_enabled"

    /** Starts the editor. The phone has to be unlocked. */
    const val ACTION_EDIT = "org.fundamentalos.lockscreen.action.EDIT"
    const val EDITOR_PACKAGE = "org.fundamentalos.themepicker"
    /** A Messenger. The editor sends an empty message to it once it looks like the lock screen. May be missing. */
    const val EXTRA_COVERED = "org.fundamentalos.lockscreen.extra.COVERED"

    /** The service that hands out an ILockscreenWidgetProvider. */
    const val ACTION_WIDGET_PROVIDER = "org.fundamentalos.lockscreen.action.WIDGET_PROVIDER"
    const val WIDGET_PROVIDER_PACKAGE = "org.fundamentalos.intelligence"
    /** Guards that service. A signature permission, declared by the provider. */
    const val PERMISSION_BIND_WIDGETS = "org.fundamentalos.permission.BIND_LOCKSCREEN_WIDGETS"
}
