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

import android.content.Context
import android.os.UserHandle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import com.android.systemui.dagger.qualifiers.MainImmediate
import com.android.systemui.fundamental.backdrop.BackdropSource
import com.android.systemui.fundamental.clock.ClockSource
import com.android.systemui.fundamental.editor.EditSession
import com.android.systemui.fundamental.editor.EditStarter
import com.android.systemui.fundamental.editor.LockscreenEditorHost
import com.android.systemui.fundamental.entry.LockSource
import com.android.systemui.fundamental.widgets.WidgetSource
import com.android.systemui.keyguard.ui.viewmodel.DeviceEntryIconViewModel
import com.android.systemui.lifecycle.HydratedActivatable
import com.android.systemui.plugins.BcSmartspaceDataPlugin.SmartspaceTargetListener
import com.android.systemui.plugins.FalsingManager
import com.android.systemui.res.R
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.statusbar.lockscreen.LockscreenSmartspaceController
import com.android.systemui.statusbar.policy.domain.interactor.ZenModeInteractor
import com.android.systemui.user.domain.interactor.SelectedUserInteractor
import com.android.systemui.wallpapers.data.repository.WallpaperRepository
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.fundamentalos.lockscreen.LockscreenState
import org.fundamentalos.lockscreen.R as LockscreenR
import org.fundamentalos.lockscreen.clock.ClockState
import org.fundamentalos.lockscreen.config.LockscreenConfig
import org.fundamentalos.lockscreen.config.Widget
import org.fundamentalos.lockscreen.part.LockState
import org.fundamentalos.ui.component.Ticker
import org.fundamentalos.ui.material.Backdrop
import org.fundamentalos.widget.WidgetContent

/** Brings together what our lock screen shows. Each part comes from a source of its own. */
class FundamentalLockscreenViewModel
@AssistedInject
constructor(
    @ShadeDisplayAware private val context: Context,
    @MainImmediate private val mainImmediate: CoroutineDispatcher,
    configSource: ConfigSource,
    private val clockSource: ClockSource,
    private val lockSource: LockSource,
    private val widgetSource: WidgetSource,
    private val backdropSource: BackdropSource,
    private val editStarter: EditStarter,
    private val editSession: EditSession,
    private val editorHostFactory: LockscreenEditorHost.Factory,
    private val falsingManager: FalsingManager,
    private val smartspace: LockscreenSmartspaceController,
    private val zenMode: ZenModeInteractor,
    users: SelectedUserInteractor,
    deviceEntryIconViewModel: DeviceEntryIconViewModel,
    wallpaperRepository: WallpaperRepository,
) : HydratedActivatable(), LockscreenState {
    override val config: LockscreenConfig by configSource.config.hydratedStateOf()

    private var time by mutableStateOf(clockSource.now())
    private var minute by mutableStateOf(time.truncatedTo(ChronoUnit.MINUTES))
    private val doze: Float by clockSource.doze.hydratedStateOf(clockSource.currentDoze())
    private val is24Hour: Boolean by clockSource.is24Hour.hydratedStateOf(clockSource.is24HourNow())
    private val clock24 = clock(is24Hour = true)
    private val clock12 = clock(is24Hour = false)
    override val clocks = clockSource.clocks
    override val clock: ClockState
        get() = if (is24Hour) clock24 else clock12

    private val contents: Map<String, WidgetContent> by widgetSource.contents.hydratedStateOf()
    override val lock: LockState by lockSource.state.hydratedStateOf(lockSource.initial)
    override val ticker = Ticker()

    // They are elements of their own, with what the system wants them to do.
    override val start = null
    override val end = null

    val backdrop: Backdrop? by backdropSource.backdrop.hydratedStateOf()
    /** Whether the always-on display shows the wallpaper. */
    val isDozeWallpaper: Boolean by wallpaperRepository.wallpaperSupportsAmbientMode.hydratedStateOf(false)

    /** In pixels of the window; null: there is no sensor under the display, or it is not known yet. */
    val sensor by deviceEntryIconViewModel.udfpsLocation.hydratedStateOf()

    /** Not null while the lock screen is edited. */
    var editor by mutableStateOf<LockscreenEditorHost?>(null)
        private set

    /** The editor draws everything that can be edited, in the same places. */
    val isEditorShown: Boolean
        get() = editor?.isReady == true

    /** Whether what cannot be edited, such as the notifications, is out of the way. */
    val hidesOthers: Boolean
        get() = editor?.isLeaving == false

    private val isLit: Boolean
        get() = doze < .5f

    /** Only while this is active. */
    private var scope: CoroutineScope? = null

    /** The apps in the widgets are those of the current user. */
    val appContext: Context by users.selectedUser.map(::contextOf).hydratedStateOf(contextOf(users.getSelectedUserId()))

    override fun content(id: String): WidgetContent? = contents[id]

    // On the always-on display a tap only wakes the phone, which the root takes care of.
    fun onLockTap() {
        if (isLit) lockSource.onTap()
    }

    fun onWidgetTap(widget: Widget) {
        if (isLit && !falsingManager.isFalseTap(FalsingManager.LOW_PENALTY)) widgetSource.open(widget)
    }

    /** On the background, where nothing else has taken the touch. */
    fun onLongPress() {
        if (!isLit || falsingManager.isFalseLongTap(FalsingManager.LOW_PENALTY)) return
        if (editStarter.start() == EditStarter.Result.Locked) {
            scope?.launch { ticker.show(context.getString(LockscreenR.string.fundamental_unlock_to_edit)) }
        }
    }

    override suspend fun onActivated() {
        coroutineScope {
            scope = this
            launch { backdropSource.run() }
            launch { widgetSource.run(snapshotFlow { config }) }
            launch(mainImmediate) { keepTime() }
            launch { clockSource.keepClocks() }
            launch(mainImmediate) { keepSmartspace() }
            launch { announceDoNotDisturb() }
            launch { editStarter.run() }
            launch(mainImmediate) { keepEditor() }
        }
    }

    override suspend fun onDeactivated() {
        scope = null
        if (editor != null) editSession.end()
        closeEditor()
    }

    private suspend fun keepEditor() {
        editSession.isEditing.collect { isEditing ->
            closeEditor()
            if (isEditing) editor = editorHostFactory.create(this)
        }
    }

    private fun closeEditor() {
        editor?.close()
        editor = null
    }

    fun onOthersAlpha(alpha: Float) = editSession.setOthersAlpha(alpha)

    private fun contextOf(user: Int): Context = context.createContextAsUser(UserHandle.of(user), 0)

    private suspend fun keepTime() {
        clockSource.time.collect {
            time = it
            minute = it.truncatedTo(ChronoUnit.MINUTES)
            // Otherwise Compose would look for what has changed in a message of its own. While the phone dozes it may
            // be asleep again by then, and the display would be a minute late.
            Snapshot.sendApplyNotifications()
        }
    }

    /**
     * The cards are not shown, but the connection only exists while somebody listens, and through it the system gets
     * the weather for the clocks and the other users of it.
     */
    private suspend fun keepSmartspace() {
        val listener = SmartspaceTargetListener {}
        smartspace.addListener(listener)
        try {
            awaitCancellation()
        } finally {
            smartspace.removeListener(listener)
        }
    }

    private suspend fun announceDoNotDisturb() = coroutineScope {
        zenMode.dndMode.filterNotNull().map { it.isActive }.distinctUntilChanged().drop(1).collect { isOn ->
            // On its own, because the next message ends this one.
            if (isOn && isLit) launch { ticker.show(context.getString(R.string.dnd_is_on)) }
        }
    }

    private fun clock(is24Hour: Boolean) = ClockState({ time }, { minute }, is24Hour, { doze })

    @AssistedFactory
    interface Factory {
        fun create(): FundamentalLockscreenViewModel
    }
}
