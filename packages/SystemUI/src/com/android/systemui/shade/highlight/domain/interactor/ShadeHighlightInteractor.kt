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

package com.android.systemui.shade.highlight.domain.interactor

import android.app.smartspace.SmartspaceAction
import android.app.smartspace.SmartspaceConfig
import android.app.smartspace.SmartspaceManager
import android.app.smartspace.SmartspaceSession
import android.app.smartspace.SmartspaceTarget
import android.app.smartspace.SmartspaceTargetEvent
import android.content.Context
import android.os.UserHandle
import com.android.systemui.common.shared.model.ContentDescription
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.deviceentry.domain.interactor.DeviceUnlockedInteractor
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.shade.domain.interactor.ShadeInteractor
import com.android.systemui.shade.highlight.shared.model.ShadeHighlight
import com.android.systemui.user.domain.interactor.SelectedUserInteractor
import com.android.systemui.util.time.SystemClock
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest

/**
 * What there is to tell in the header of the quick settings. The provider of Smartspace decides
 * what that is; it is told when the header opens and closes, so that it need not work in between.
 */
@SysUISingleton
@OptIn(ExperimentalCoroutinesApi::class)
class ShadeHighlightInteractor
@Inject
constructor(
    @Application private val context: Context,
    @Background scope: CoroutineScope,
    @Background backgroundDispatcher: CoroutineDispatcher,
    @Background private val backgroundExecutor: Executor,
    selectedUserInteractor: SelectedUserInteractor,
    private val shadeInteractor: ShadeInteractor,
    deviceUnlockedInteractor: DeviceUnlockedInteractor,
    private val activityStarter: ActivityStarter,
    private val systemClock: SystemClock,
) {
    /** Guarded by [sessionLock]: one that is closed must not be told anything any more. */
    private var session: SmartspaceSession? = null
    private val sessionLock = Any()

    /** What the provider knows that it is shown. */
    private var reported: String? = null

    /** Null while there is none, and always while the quick settings are closed. */
    val highlight: StateFlow<ShadeHighlight?> =
        combine(
                selectedUserInteractor.selectedUser.flatMapLatest { targets(it) },
                deviceUnlockedInteractor.deviceUnlockStatus
                    .map { it.isUnlocked }
                    .distinctUntilChanged(),
            ) { targets, isUnlocked ->
                targets.filter { isUnlocked || !it.isSensitive }
            }
            .transformLatest { targets ->
                while (true) {
                    val now = systemClock.currentTimeMillis()
                    val target = targets.firstOrNull { it.isValid(now) }
                    emit(target?.toHighlight())
                    if (target?.smartspaceTargetId != reported) {
                        reported = target?.smartspaceTargetId
                        target?.let { notify(SmartspaceTargetEvent.EVENT_TARGET_SHOWN, it) }
                    }
                    if (target == null) break
                    delay(target.expiryTimeMillis - now)
                }
            }
            .flowOn(backgroundDispatcher)
            .stateIn(scope, SharingStarted.WhileSubscribed(KEEP_MILLIS), null)

    /** Opens what [highlight] is about, after the phone has been unlocked. */
    fun open(highlight: ShadeHighlight) {
        val action = highlight.target.headerAction ?: return
        val intent = action.pendingIntent ?: return
        backgroundExecutor.execute {
            notify(SmartspaceTargetEvent.EVENT_TARGET_INTERACTION, highlight.target, action)
        }
        activityStarter.postStartActivityDismissingKeyguard(intent)
    }

    private fun targets(user: Int): Flow<List<SmartspaceTarget>> = channelFlow {
        // What the last user had is not for this one
        send(emptyList())
        // Nobody needs the connection before that
        shadeInteractor.isQsExpanded.first { it }
        val userContext = context.createContextAsUser(UserHandle.of(user), 0)
        val newSession =
            userContext
                .getSystemService(SmartspaceManager::class.java)
                ?.createSmartspaceSession(SmartspaceConfig.Builder(userContext, UI_SURFACE).build())
                ?: return@channelFlow
        newSession.addOnTargetsAvailableListener(backgroundExecutor) {
            trySend(it)
            // Too late if they have been closed in the meantime
            if (!shadeInteractor.isQsExpanded.value) trySend(emptyList())
        }
        synchronized(sessionLock) { session = newSession }
        try {
            shadeInteractor.isQsExpanded.collect { isShown ->
                // The next time it may be about something else
                if (!isShown) send(emptyList())
                notify(
                    if (isShown) SmartspaceTargetEvent.EVENT_UI_SURFACE_SHOWN
                    else SmartspaceTargetEvent.EVENT_UI_SURFACE_HIDDEN
                )
            }
        } finally {
            synchronized(sessionLock) { session = null }
            newSession.close()
        }
    }

    private fun notify(
        event: Int,
        target: SmartspaceTarget? = null,
        action: SmartspaceAction? = null,
    ) {
        val built =
            SmartspaceTargetEvent.Builder(event)
                .apply {
                    target?.let { setSmartspaceTarget(it) }
                    action?.let { setSmartspaceActionId(it.id) }
                }
                .build()
        synchronized(sessionLock) { session?.notifySmartspaceEvent(built) }
    }

    private fun SmartspaceTarget.isValid(now: Long) =
        expiryTimeMillis > now && !headerAction?.title.isNullOrBlank()

    private fun SmartspaceTarget.toHighlight(): ShadeHighlight? {
        val header = headerAction ?: return null
        return ShadeHighlight(
            icon = header.loadIcon(),
            title = header.title.toString(),
            subtitle = header.subtitle?.toString(),
            details = actionChips.map { ShadeHighlight.Detail(it.loadIcon(), it.title.toString()) },
            contentDescription = header.contentDescription?.toString(),
            target = this,
        )
    }

    private fun SmartspaceAction.loadIcon(): Icon? =
        icon?.loadDrawable(context)?.let {
            Icon.Loaded(it, contentDescription = null as ContentDescription?)
        }

    private companion object {
        /** FundamentalIntelligence knows this name too. */
        const val UI_SURFACE = "fundamental_shade"

        /** Those who open the quick settings twice in a row need not wait for a new connection. */
        const val KEEP_MILLIS = 30_000L
    }
}
