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

package com.android.systemui.fundamental

import android.os.Handler
import android.os.Messenger
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Main
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The time between the start of the editor and its first picture. It needs a moment for the wallpaper. Until then the
 * lock screen stays as it is, although the editor is on top of it already.
 */
@SysUISingleton
class EditorOpening @Inject constructor(@Main private val handler: Handler) {
    /** Counts the starts, so that a late answer does not belong to the next one. */
    private var starts = 0
    private val isWaiting = MutableStateFlow(false)

    val isActive: Boolean
        get() = isWaiting.value

    /** The editor sends anything to it as soon as it looks like the lock screen. On the main thread. */
    fun start(): Messenger {
        val start = ++starts
        isWaiting.value = true
        val end = Runnable { if (start == starts) isWaiting.value = false }
        handler.postDelayed(end, LIMIT_MILLIS)
        return Messenger(
            Handler(handler.looper) {
                end.run()
                true
            }
        )
    }

    /** It opens at once, or not at all. */
    fun cancel() {
        isWaiting.value = false
    }

    /** Returns at once if no editor is on its way. */
    suspend fun await() {
        withTimeoutOrNull(LIMIT_MILLIS) { isWaiting.first { !it } }
    }

    private companion object {
        /** After this long it opens the way it is. The editor itself gives up on a live wallpaper after three seconds. */
        const val LIMIT_MILLIS = 3_500L
    }
}
