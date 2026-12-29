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

package com.android.systemui.fundamental.entry

import android.os.SystemClock
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.deviceentry.domain.interactor.DeviceEntryFaceAuthInteractor
import com.android.systemui.deviceentry.domain.interactor.DeviceEntryInteractor
import com.android.systemui.deviceentry.domain.interactor.DeviceUnlockedInteractor
import com.android.systemui.deviceentry.shared.model.FailedFaceAuthenticationStatus
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import com.android.systemui.plugins.FalsingManager
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transformLatest
import org.fundamentalos.lockscreen.part.LockState
import org.fundamentalos.lockscreen.part.SCAN_DELAY

/** What the lock at the top shows, and what a tap on it does. */
@SysUISingleton
class LockSource
@Inject
constructor(
    private val face: DeviceEntryFaceAuthInteractor,
    private val deviceEntry: DeviceEntryInteractor,
    private val deviceUnlocked: DeviceUnlockedInteractor,
    private val keyguard: KeyguardInteractor,
    private val falsing: FalsingManager,
) {
    /** What to start with, so that a phone which is already unlocked does not show how the lock opens. */
    val initial: LockState
        get() = if (deviceUnlocked.isUnlocked) LockState.Unlocked else LockState.Locked

    /** Everything but [LockState.Failed]. While the phone dozes, also while it pulses, no face is shown. */
    private val lasting: Flow<LockState> =
        combine(deviceUnlocked.deviceUnlockStatus, face.isAuthRunningFlow, keyguard.isDozing) { status, scans, dozes ->
                when {
                    status.isUnlocked -> LockState.Unlocked
                    scans && !dozes -> LockState.Scanning
                    else -> LockState.Locked
                }
            }
            .distinctUntilChanged()

    /** Only real mismatches: help, timeouts and cancelled scans have a status of their own. */
    private val failures: Flow<LockState> =
        face.authenticationStatus
            .filter { it is FailedFaceAuthenticationStatus && !keyguard.isDozing.value }
            .map { LockState.Failed }

    /**
     * A failed attempt is an event of its own, even if the phone is simply locked right after it: it is held for as
     * long as the lock takes to show it. Only an unlocked phone is always shown at once.
     */
    val state: Flow<LockState> = flow {
        var lasting = initial
        var shown = lasting
        var since = 0L
        var failedUntil = 0L
        emitAll(
            merge(this@LockSource.lasting, failures).transformLatest { next ->
                val now = SystemClock.elapsedRealtime()
                if (next == LockState.Failed) {
                    if (lasting == LockState.Unlocked) return@transformLatest
                    failedUntil = now + FAILED_MILLIS
                } else {
                    lasting = next
                }
                when (next) {
                    LockState.Scanning -> delay(failedUntil - now)
                    LockState.Locked ->
                        if (!keyguard.isDozing.value) {
                            // The scan ends a moment before its result is known, and may start again right away.
                            val scanned = now - since
                            val isFaceShown = shown == LockState.Scanning && scanned >= SCAN_DELAY
                            val rest = if (isFaceShown) maxOf(RESULT_MILLIS, SCAN_MILLIS - scanned) else 0
                            delay(maxOf(failedUntil - now, rest))
                        }
                    LockState.Unlocked,
                    LockState.Failed -> {}
                }
                if (next == LockState.Scanning && shown != next) since = SystemClock.elapsedRealtime()
                shown = next
                emit(next)
                if (next == LockState.Failed) {
                    delay(FAILED_MILLIS)
                    shown = lasting
                    emit(lasting)
                }
            }
        )
    }

    /** Unlocked: goes on to the home screen. Otherwise looks for the face again, or asks for the PIN. */
    fun onTap() {
        if (falsing.isFalseTap(FalsingManager.LOW_PENALTY)) return
        when {
            deviceUnlocked.isUnlocked -> enter()
            face.isAuthRunning() -> {}
            // False if it is not set up, locked out, or not allowed at the moment.
            face.canFaceAuthRun() && !face.isCameraPrivacyInterfering.value -> face.onRetryButtonClicked()
            else -> enter()
        }
    }

    /** As a swipe up does: to whatever is behind the lock screen, or to the PIN if that is needed first. */
    private fun enter() = deviceEntry.attemptDeviceEntry("lock at the top", skipShowingAlternateBouncer = true)

    private companion object {
        /** The lock may still be busy with turning into a face when it fails. */
        const val FAILED_MILLIS = 1000L
        const val RESULT_MILLIS = 300L
        /** A face is not shown for less than this. */
        const val SCAN_MILLIS = 700L
    }
}
