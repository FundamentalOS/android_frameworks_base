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

package org.fundamentalos.lockscreen.part

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.fundamentalos.lockscreen.LockscreenState
import org.fundamentalos.lockscreen.R
import org.fundamentalos.lockscreen.layout.LockscreenFrame
import org.fundamentalos.ui.interaction.tap
import org.fundamentalos.ui.material.material

private fun Modifier.at(centerY: Dp, height: Dp) = offset(y = centerY - height / 2).height(height)

/** The lock, or the face while it is being looked for. */
@Composable
fun BoxScope.LockPart(f: LockscreenFrame, state: LockscreenState, visible: Boolean = true, onTap: () -> Unit) {
    val tap by rememberUpdatedState(onTap)
    val label = stringResource(when (state.lock) {
        LockState.Unlocked -> R.string.fundamental_unlocked
        LockState.Scanning -> R.string.fundamental_scanning
        LockState.Locked, LockState.Failed -> R.string.fundamental_locked
    })
    val action = stringResource(if (state.lock == LockState.Unlocked) R.string.fundamental_enter else R.string.fundamental_unlock)
    // Without a date, messages are in this place.
    val isFree = f.hasDate || state.ticker?.message == null
    AnimatedVisibility(visible && isFree, Modifier.align(Alignment.TopCenter).at(f.lockY, 48.dp), fadeIn(), fadeOut()) {
        Box(Modifier.size(48.dp).tap { tap() }.semantics {
            contentDescription = label
            role = Role.Button
            onClick(action) { tap(); true }
        }, Alignment.Center) { LockIcon(state.lock, Modifier.size(LOCK_BOX.dp).material()) }
    }
}
