/*
 * Copyright (C) 2026-2027 FundamentalOS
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

package com.android.systemui.fundamental.clock

import android.content.Context
import android.os.UserHandle
import com.android.systemui.clock.data.repository.ClockRepository
import com.android.systemui.common.domain.interactor.PackageChangeInteractor
import com.android.systemui.common.shared.model.PackageChangeModel
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardTransitionInteractor
import com.android.systemui.keyguard.shared.model.KeyguardState
import com.android.systemui.keyguard.shared.model.TransitionState
import com.android.systemui.util.time.DateFormatUtil
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import org.fundamentalos.lockscreen.clock.ClockStore

/** The clocks, the time and how far the phone has gone to the always-on display. The flows only run while they are collected. */
@SysUISingleton
class ClockSource
@Inject
constructor(
    @Application context: Context,
    private val clockRepository: ClockRepository,
    private val dateFormat: DateFormatUtil,
    private val keyguardInteractor: KeyguardInteractor,
    private val transitionInteractor: KeyguardTransitionInteractor,
    private val packages: PackageChangeInteractor,
    @Background private val background: CoroutineDispatcher,
) {
    /** Those of the system, whichever user is there: SystemUI runs for all of them. */
    val clocks = ClockStore(context)

    /** Notices clocks that are installed, updated or removed. */
    @OptIn(FlowPreview::class)
    suspend fun keepClocks() =
        packages
            .packageChanged(UserHandle.SYSTEM)
            .filter { it !is PackageChangeModel.UpdateStarted }
            // Of any app: often many in a row.
            .debounce(SETTLE)
            .map {}
            .onStart { emit(Unit) }
            .collect { withContext(background) { clocks.refresh() } }

    /** 0: lit, 1: always-on display. */
    val doze: Flow<Float> = keyguardInteractor.dozeAmount

    /** The same for the first frame, for which the flow would be too late. */
    fun currentDoze(): Float {
        val step = transitionInteractor.transitionState.value
        val dozing = if (keyguardInteractor.isAodAvailable.value) KeyguardState.AOD else KeyguardState.DOZING
        val value = if (step.transitionState == TransitionState.FINISHED) 1f else step.value
        return when (dozing) {
            step.to -> value
            step.from -> 1 - value
            else -> 0f
        }
    }

    /**
     * Every second while the display is lit. While it dozes only when the system draws a frame for it (each minute,
     * or for a pulse), and at once if somebody sets the clock or the time zone changes.
     *
     * To be collected with the immediate dispatcher of the main thread: the phone is only kept awake until the call
     * that brings the tick returns, so what is to be drawn has to be known by then.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val time: Flow<LocalDateTime> =
        merge(
                doze.map { it < DOZING }.distinctUntilChanged().flatMapLatest { if (it) seconds() else emptyFlow() },
                keyguardInteractor.dozeTimeTick.map {},
                keyguardInteractor.dozeTransitionModel.map {},
                clockRepository.currentTimeZone.map {},
                clockRepository.onTimeFormatChange,
            )
            // A new zone is announced here before the process may know about it.
            .map { LocalDateTime.now(clockRepository.currentTimeZone.value.toZoneId()) }

    /** For the first frame: the zone of the repository may be an old one while nobody collects it. */
    fun now(): LocalDateTime = LocalDateTime.now()

    /** Follows the setting, the user and the language. */
    val is24Hour: Flow<Boolean> =
        clockRepository.onTimeFormatChange
            .onStart { emit(Unit) }
            .map { is24HourNow() }
            .distinctUntilChanged()
            .flowOn(background)

    fun is24HourNow(): Boolean = dateFormat.is24HourFormat

    private fun seconds() = flow {
        while (true) {
            emit(Unit)
            delay(1000L - System.currentTimeMillis() % 1000)
        }
    }

    private companion object {
        /** From here on the clocks of AOSP do not tick either. */
        const val DOZING = .99f
        /** In milliseconds. */
        const val SETTLE = 1_000L
    }
}
