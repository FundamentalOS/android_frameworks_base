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
package com.android.systemui.fundamental.editor

import android.app.Dialog
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.RectF
import android.os.UserHandle
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.internal.policy.SystemBarUtils
import com.android.systemui.auth.biometrics.fingerprint.udfps.interactor.DeviceEntryUdfpsInteractor
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.fundamental.ConfigSource
import com.android.systemui.fundamental.FundamentalLockscreenViewModel
import com.android.systemui.fundamental.backdrop.BackdropSource
import com.android.systemui.fundamental.widgets.WidgetApp
import com.android.systemui.fundamental.widgets.WidgetDirectory
import com.android.systemui.fundamental.widgets.WidgetFeed
import com.android.systemui.keyguard.domain.interactor.KeyguardQuickAffordanceInteractor
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.power.domain.interactor.PowerInteractor
import com.android.systemui.res.R
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.shared.keyguard.shared.model.KeyguardQuickAffordanceSlots
import com.android.systemui.statusbar.phone.SystemUIDialog
import com.android.systemui.user.domain.interactor.SelectedUserInteractor
import com.android.systemui.util.time.SystemClock
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.fundamentalos.lockscreen.CornerButton
import org.fundamentalos.lockscreen.config.LockscreenConfig
import org.fundamentalos.lockscreen.config.Widget
import org.fundamentalos.lockscreen.editor.Affordance
import org.fundamentalos.lockscreen.editor.Corners
import org.fundamentalos.lockscreen.editor.EditorHost
import org.fundamentalos.lockscreen.editor.Wallpaper
import org.fundamentalos.lockscreen.editor.WidgetShelf
import org.fundamentalos.lockscreen.editor.readWallpaper
import org.fundamentalos.lockscreen.part.buttonSymbol
import org.fundamentalos.widget.WidgetContent

/**
 * The editor on the lock screen itself. Clock, wallpaper and the rest are those of the [lockscreen], so nothing changes
 * when it opens and when it closes. One for each time, on the main thread.
 */
class LockscreenEditorHost
@AssistedInject
constructor(
    @Assisted private val lockscreen: FundamentalLockscreenViewModel,
    @ShadeDisplayAware private val context: Context,
    // A dialog is a window of another type than the one of the lock screen, which its own context does not allow.
    @Application override val dialogContext: Context,
    @Background private val background: CoroutineContext,
    private val session: EditSession,
    private val configSource: ConfigSource,
    private val backdropSource: BackdropSource,
    private val affordances: KeyguardQuickAffordanceInteractor,
    private val directory: WidgetDirectory,
    private val feed: WidgetFeed,
    private val activityStarter: ActivityStarter,
    private val power: PowerInteractor,
    private val users: SelectedUserInteractor,
    private val clockSource: SystemClock,
    private val udfps: DeviceEntryUdfpsInteractor,
) : EditorHost {
    override val saved: LockscreenConfig = lockscreen.config
    override var isReady by mutableStateOf(false)
        private set

    override val isOverWallpaper
        get() = true

    override var lockWallpaper by mutableStateOf<Wallpaper?>(null)
        private set

    override var homeWallpaper by mutableStateOf<Wallpaper?>(null)
        private set

    override val dim
        get() = context.resources.getFloat(R.dimen.lockscreen_behind_scrim_alpha)

    override val clocks
        get() = lockscreen.clocks

    override val clock
        get() = lockscreen.clock

    override val lock
        get() = lockscreen.lock

    override var corners by mutableStateOf<Corners?>(null)
        private set

    override val widgets = WidgetShelf()

    /** The system's own line is there while nothing is edited. */
    override val charging = null
    override val statusBar: Dp
        get() = (SystemBarUtils.getStatusBarHeight(context) / context.resources.displayMetrics.density).dp

    override val sensor: RectF?
        get() = lockscreen.sensor?.run { RectF(centerX - radius, centerY - radius, centerX + radius, centerY + radius) }

    override var isSensorShown by mutableStateOf(false)
        private set

    override val dialogTheme
        get() = SystemUIDialog.DEFAULT_THEME

    /** It is on its way back to the lock screen, and what is not edited may appear again. */
    var isLeaving by mutableStateOf(false)
        private set

    init {
        // Until the apps have answered the editor, what they show on the lock screen.
        for (w in saved.widgets.filterIsInstance<Widget.Provided>())
            lockscreen.content(w.id)?.let { widgets.put(w.id, listOf(it)) }
    }

    private var lastTouch = clockSource.elapsedRealtime()
    private var dialog: Dialog? = null

    override suspend fun run(onLockscreen: Flow<List<Widget>>) {
        val user = users.getSelectedUserId()
        coroutineScope {
            launch { udfps.isUdfpsEnrolledAndEnabled.collect { isSensorShown = it } }
            launch { prepare() }
            launch { stayAwake() }
            widgets.all = withContext(background) { directory.apps(UserHandle.of(user)).flatMap(WidgetApp::widgets) }
            val listener =
                object : WidgetFeed.Listener {
                    override fun onContent(app: WidgetApp, id: String, timeline: List<WidgetContent>) =
                        widgets.put(id, timeline)

                    override fun onGone(packageName: String) =
                        widgets.all.orEmpty().filter { it.id.startsWith("$packageName/") }
                            .forEach { widgets.put(it.id, emptyList()) }
                }
            feed.observe(user, onLockscreen.map(widgets::wanted), isLit = flowOf(true), isOn = flowOf(true), listener)
        }
    }

    private suspend fun prepare() = coroutineScope {
        val corners = async(background) { readCorners() }
        val home = async(background) { readHome() }
        val picture = backdropSource.hold(this@LockscreenEditorHost)
        val backdrop = backdropSource.backdrop.value
        lockWallpaper = Wallpaper(picture, backdrop)
        // Nothing may keep the user waiting: the lock screen takes no touches meanwhile.
        this@LockscreenEditorHost.corners = withTimeoutOrNull(CORNERS_MILLIS) { corners.await() }
        // It is only seen on the card next to this one, so a slow one may come later.
        homeWallpaper = withTimeoutOrNull(HOME_MILLIS) { home.await() }
        isReady = true
        this@LockscreenEditorHost.corners = corners.await()
        homeWallpaper = home.await()
    }

    /** Null if both screens share one. */
    private fun readHome(): Wallpaper? {
        val context = lockscreen.appContext
        val manager = context.getSystemService(WallpaperManager::class.java) ?: return null
        if (manager.getWallpaperId(WallpaperManager.FLAG_LOCK) < 0) return null
        val bounds = context.resources.configuration.windowConfiguration.maxBounds
        return try {
            readWallpaper(context, WallpaperManager.FLAG_SYSTEM, bounds.width(), bounds.height())
        } catch (e: RuntimeException) {
            Log.e(TAG, "no wallpaper of the home screen", e)
            null
        }
    }

    private suspend fun readCorners(): Corners =
        try {
            corners()
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            Log.e(TAG, "no corner buttons", e)
            Corners(emptyList(), null, null)
        }

    private suspend fun corners(): Corners {
        val slots = affordances.getSlotPickerRepresentations().map { it.id }
        val selected = affordances.getSelections().mapValues { (_, all) -> all.firstOrNull()?.id }
        // Without them a device policy or the like keeps the corners as they are.
        if (START !in slots || END !in slots || START !in selected) return Corners(emptyList(), null, null)
        val all =
            affordances.getAffordancePickerRepresentations().map {
                val symbol = buttonSymbol(it.id)
                val icon = if (symbol != null) null else iconOf(it.iconPackageName, it.iconResourceId)
                Affordance(
                    CornerButton(it.id, it.name, symbol, icon),
                    it.isEnabled,
                    it.enablementTitle,
                    it.enablementExplanation,
                    it.enablementActionText,
                    it.enablementActionIntent,
                )
            }
        return Corners(all, selected[START], selected[END])
    }

    private fun iconOf(owner: String?, id: Int) =
        try {
            val from = if (owner == null || owner == context.packageName) context else context.createPackageContext(owner, 0)
            from.getDrawable(id)
        } catch (e: Exception) {
            Log.w(TAG, "no icon from $owner", e)
            null
        }

    override suspend fun save(config: LockscreenConfig, start: String?, end: String?): Boolean =
        withContext(background + NonCancellable) {
            try {
                configSource.save(config)
                val isStartSaved = start == null || select(START, start)
                val isEndSaved = end == null || select(END, end)
                // The lock screen behind the editor has to look like it before that goes.
                withTimeoutOrNull(SAVED_MILLIS) { configSource.config.first { it == config } }
                isStartSaved && isEndSaved
            } catch (e: RuntimeException) {
                Log.e(TAG, "not saved", e)
                false
            }
        }

    private suspend fun select(slot: String, id: String): Boolean {
        if (id.isNotEmpty()) return affordances.select(slot, id)
        affordances.unselect(slot, null) // false if it was empty already
        return true
    }

    override fun onFullSize(isLeaving: Boolean) {
        backdropSource.letGo(this)
        if (isLeaving) this.isLeaving = true
    }

    override fun onClosed() = session.end()

    override fun chooseWallpaper(): Boolean {
        val intent = Intent(Intent.ACTION_SET_WALLPAPER)
        val packages = lockscreen.appContext.packageManager
        // The system's own; any other only if that is missing.
        val found =
            listOf(Intent(intent).setPackage(WALLPAPER_PACKAGE), intent).find {
                packages.resolveActivity(it, 0) != null
            } ?: return false
        open(found)
        return true
    }

    /** That leaves the lock screen, which ends this. */
    override fun open(intent: Intent) =
        activityStarter.postStartActivityDismissingKeyguard(intent, /* delay= */ 0)

    override fun show(dialog: Dialog) {
        this.dialog?.dismiss()
        this.dialog = dialog
        // Any other type would be behind the lock screen.
        dialog.window?.setType(SystemUIDialog.DIALOG_WINDOW_TYPE)
        SystemUIDialog.setShowForAllUsers(dialog, true)
        dialog.show()
    }

    fun onTouch() {
        lastTouch = clockSource.elapsedRealtime()
    }

    /** The lock screen turns off the display much sooner than anybody can choose a clock. */
    private suspend fun stayAwake() {
        while (true) {
            delay(AWAKE_STEP)
            if (clockSource.elapsedRealtime() - lastTouch < AWAKE_MILLIS) power.onUserTouch()
        }
    }

    /** However it has ended. */
    fun close() {
        dialog?.dismiss()
        backdropSource.release(this)
    }

    @AssistedFactory
    interface Factory {
        fun create(lockscreen: FundamentalLockscreenViewModel): LockscreenEditorHost
    }

    private companion object {
        const val TAG = "LockscreenEditor"
        const val START = KeyguardQuickAffordanceSlots.SLOT_ID_BOTTOM_START
        const val END = KeyguardQuickAffordanceSlots.SLOT_ID_BOTTOM_END
        const val WALLPAPER_PACKAGE = "com.android.wallpaper"
        const val CORNERS_MILLIS = 700L
        const val HOME_MILLIS = 400L
        const val SAVED_MILLIS = 1_000L
        const val AWAKE_STEP = 4_000L
        /** After the last touch. */
        const val AWAKE_MILLIS = 60_000L
    }
}
