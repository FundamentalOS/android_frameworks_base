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
package com.android.systemui.fundamental.editor

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.keyguard.data.repository.KeyguardRepository
import com.android.systemui.keyguard.shared.model.DismissAction
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Whether the lock screen is being edited, or is going to be. After a long press on the locked phone the next unlocking,
 * no matter how, leads back to the lock screen and there to the editor, and not to the last app.
 *
 * Those parts of the system that have to keep still meanwhile only know this class.
 */
@SysUISingleton
class EditSession @Inject constructor(private val keyguardRepository: KeyguardRepository) {
    enum class State {
        None,
        /** Until the phone is unlocked. */
        Waiting,
        /** The editor can open as soon as the lock screen is back. */
        Unlocked,
        Editing,
    }

    private val _state = MutableStateFlow(State.None)
    val state: StateFlow<State> = _state.asStateFlow()

    val isEditing: Flow<Boolean> = _state.map { it == State.Editing }.distinctUntilChanged()

    /** Going back closes the editor or its panel, unlike on the rest of the lock screen. From any thread. */
    val takesBack: Boolean
        get() = _state.value == State.Editing

    private val _othersAlpha = MutableStateFlow(1f)
    /** Of the notifications, which are not part of what is edited. */
    val othersAlpha: StateFlow<Float> = _othersAlpha.asStateFlow()

    /** Whether unlocking stays on the lock screen. Not if the user has tapped a notification or the like since. */
    val keepsLockscreen: Boolean
        get() =
            _state.value != State.None && keyguardRepository.dismissAction.value == DismissAction.None

    /** The phone has to be unlocked first. */
    fun request() {
        _state.value = State.Waiting
    }

    /** True: stay on the lock screen, or go back to it from the bouncer. More than one unlocking may be reported. */
    fun onUnlocked(isOnLockscreen: Boolean): Boolean {
        val stays = isOnLockscreen && keepsLockscreen
        if (!stays) _state.value = State.None else if (_state.value == State.Waiting) _state.value = State.Unlocked
        return stays
    }

    fun edit() {
        _state.value = State.Editing
    }

    fun end() {
        _state.value = State.None
    }

    fun setOthersAlpha(alpha: Float) {
        _othersAlpha.value = alpha
    }
}
