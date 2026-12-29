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

package com.android.systemui.fundamental.backdrop

import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.app.WallpaperManager.OnColorsChangedListener
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.Handler
import android.os.SystemClock
import android.os.UserHandle
import android.util.Log
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.android.app.tracing.TraceUtils.traceAsync
import com.android.compose.animation.scene.ObservableTransitionState
import com.android.systemui.broadcast.BroadcastDispatcher
import com.android.systemui.common.ui.domain.interactor.ConfigurationInteractor
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.keyguard.domain.interactor.KeyguardInteractor
import com.android.systemui.keyguard.domain.interactor.KeyguardOcclusionInteractor
import com.android.systemui.power.domain.interactor.PowerInteractor
import com.android.systemui.power.shared.model.ScreenPowerState
import com.android.systemui.scene.domain.interactor.LegacySceneInteractor
import com.android.systemui.scene.shared.model.Scenes
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.user.domain.interactor.SelectedUserInteractor
import com.android.systemui.wallpapers.data.repository.WallpaperRepository
import javax.inject.Inject
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.fundamentalos.ui.material.Backdrop
import org.fundamentalos.ui.material.Material

/**
 * The wallpaper of the lock screen, for the material.
 *
 * What is taken is the wallpaper's own layer. All that lies on top of it, such as the shade over the top, the scrim
 * of the always-on display and the blur behind the bouncer, is not in it; the material has its own part of those.
 * A live wallpaper is followed while the display is lit, a still one is looked at once each time.
 */
@SysUISingleton
class BackdropSource
@Inject
constructor(
    @ShadeDisplayAware context: Context,
    @ShadeDisplayAware configuration: ConfigurationInteractor,
    @Main private val main: CoroutineDispatcher,
    @Background private val background: CoroutineDispatcher,
    @Background private val handler: Handler,
    private val keyguard: KeyguardInteractor,
    occlusion: KeyguardOcclusionInteractor,
    power: PowerInteractor,
    scenes: LegacySceneInteractor,
    private val users: SelectedUserInteractor,
    wallpapers: WallpaperRepository,
    private val wallpaperManager: WallpaperManager,
    broadcasts: BroadcastDispatcher,
    private val dozeScrim: DozeScrim,
) {
    private enum class Mode { Off, Doze, Lit }

    private enum class Outcome { Changed, Same, Failed }

    private data class Screen(val width: Int, val height: Int, val density: Float) {
        val w = ceil(width / SHRINK.toFloat()).toInt()
        val h = ceil(height / SHRINK.toFloat()).toInt()
    }

    private data class Situation(
        val mode: Mode,
        /** The home screen's wallpaper may still be on top of that of the lock screen. */
        val isLeavingHome: Boolean,
        val screen: Screen,
        val isLive: Boolean,
        val user: Int,
        /** Only counts how often something has happened to the wallpaper. */
        val changes: Int,
        val held: Held?,
    )

    /** One moment of the wallpaper. */
    private class Held(
        /** As large as the display. */
        val picture: ImageBitmap,
        /** What the material is made from. */
        val small: Bitmap,
    )

    /** Which wallpaper the pictures are of. The id is a new one whenever a wallpaper is set. */
    private data class Key(val screen: Screen, val user: Int, val home: Int, val lock: Int) {
        val isSeparate = lock >= 0
    }

    private val live = LiveBackdrop()
    private val _backdrop = MutableStateFlow<Backdrop?>(null)

    /** Null until there is one; everything is plain white then. It is always the same object. */
    val backdrop: StateFlow<Backdrop?> = _backdrop.asStateFlow()

    private val held = MutableStateFlow<Held?>(null)
    private var holder: Any? = null
    private val displayId = context.displayId
    private val capture = WallpaperCapture(displayId)
    private var renderer: MaterialRenderer? = null
    private val running = Mutex()

    // Everything below is only used while running, by one coroutine at a time.
    private var key: Key? = null
    /** Whether the pictures have been compared with what is on the display since it was last out of sight. */
    private var isCurrent = false
    private var readings: Readings? = null
    private var goal: Readings? = null
    private var pixels = IntArray(0)
    private var lastPixels = IntArray(0)
    /** Whether [lastPixels] are those of the picture that is shown: not every one is measured. */
    private var isLastShown = false
    /** Whether [readings] are on their way to [goal]. */
    private var isMoving = false
    private var failures = 0

    private val mode: Flow<Mode> =
        combine(
            occlusion.isKeyguardOccluded,
            // Behind the bouncer and the shade nothing of the lock screen can be seen.
            scenes.transitionStateFlow.map { it is ObservableTransitionState.Idle && it.currentOverlays.isNotEmpty() },
            keyguard.isDozing,
            power.screenPowerState,
            wallpapers.wallpaperSupportsAmbientMode,
        ) { isOccluded, isCovered, isDozing, screen, isDozeWallpaper ->
            when {
                isOccluded || isCovered || screen == ScreenPowerState.SCREEN_OFF -> Mode.Off
                !isDozing -> Mode.Lit
                isDozeWallpaper -> Mode.Doze
                else -> Mode.Off
            }
        }

    private val screen: Flow<Screen> =
        configuration.configurationValues.map {
            val bounds = it.windowConfiguration.maxBounds
            Screen(bounds.width(), bounds.height(), it.densityDpi / 160f)
        }

    private val colours: Flow<Unit> = callbackFlow {
        val listener = OnColorsChangedListener { _, _ -> trySend(Unit) }
        wallpaperManager.addOnColorsChangedListener(listener, handler, UserHandle.USER_ALL)
        awaitClose { wallpaperManager.removeOnColorsChangedListener(listener) }
    }

    /** The colours come late, when the new wallpaper is there, and also after the system has dimmed it. */
    private val changes: Flow<Int> =
        merge(broadcasts.broadcastFlow(IntentFilter(Intent.ACTION_WALLPAPER_CHANGED), UserHandle.ALL), colours)
            .conflate()
            .runningFold(0) { n, _ -> n + 1 }

    private val situation: Flow<Situation> =
        combine(
                combine(mode, scenes.transitionStateFlow.map { it.isTransitioning(from = Scenes.Gone) }, ::Pair),
                screen,
                wallpapers.lockscreenWallpaperInfo.map { it != null },
                users.selectedUser,
                changes,
            ) { (mode, isLeavingHome), screen, isLive, user, changes ->
                Situation(mode, isLeavingHome, screen, isLive, user, changes, held = null)
            }
            .combine(held) { situation, held -> situation.copy(held = held) }
            .distinctUntilChanged()

    /** Keeps it up to date for as long as the lock screen is composed. */
    suspend fun run(): Nothing {
        // One lock screen may be composed a moment before the other one is gone.
        running.withLock {
            withContext(background) {
                try {
                    guard { situation.collectLatest { s -> guard { follow(s) } } }
                    awaitCancellation()
                } finally {
                    isCurrent = false
                    capture.release()
                    renderer?.close()
                    renderer = null
                }
            }
        }
    }

    /**
     * Stops at this moment of the wallpaper until [letGo], with every material of it at hand, and returns that as a
     * picture as large as the display. Null if there is none; then nothing stops. Only one [holder] at a time: the last.
     * On the main thread, like the two below.
     */
    suspend fun hold(holder: Any): ImageBitmap? {
        this.holder = holder
        val now =
            withContext(background) {
                // The other one belongs to run().
                val capture = WallpaperCapture(displayId)
                try {
                    val screen = screen.first()
                    val picture = capture.bitmap(screen.width, screen.height, screen.width, screen.height)
                    val small = capture.bitmap(screen.width, screen.height, screen.w, screen.h)
                    if (picture != null && small != null) Held(picture.asImageBitmap(), small) else null
                } catch (e: RuntimeException) {
                    if (e is CancellationException) throw e
                    Log.e(TAG, "no picture of the wallpaper", e)
                    null
                } finally {
                    capture.release()
                }
            }
        if (this.holder !== holder) return now?.picture
        live.want(Material.presets)
        held.value = now
        withTimeoutOrNull(HOLD_LIMIT) { snapshotFlow { live.lacks(Material.presets.toSet()) }.first { !it } }
        return now?.picture
    }

    /** Follows the wallpaper again. */
    fun letGo(holder: Any) {
        if (this.holder === holder) held.value = null
    }

    /** As [letGo], and from now on only the materials of the lock screen itself are made. */
    fun release(holder: Any) {
        if (this.holder !== holder) return
        letGo(holder)
        live.want(null)
        this.holder = null
    }

    /** Null as well if a part of it may not be shown. */
    private suspend fun WallpaperCapture.bitmap(width: Int, height: Int, w: Int, h: Int): Bitmap? {
        val shot = take(width, height, w, h) ?: return null
        return try {
            // The bitmap keeps the buffer.
            if (shot.containsSecureLayers()) null else Bitmap.wrapHardwareBuffer(shot.hardwareBuffer, shot.colorSpace)
        } finally {
            shot.close()
        }
    }

    /** Nothing that goes wrong with a wallpaper may be more than a plain lock screen. */
    private suspend fun guard(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            Log.e(TAG, "no backdrop", e)
            blank()
        }
    }

    private suspend fun follow(s: Situation) {
        // The one on top may be another one by now.
        capture.release()
        if (s.mode == Mode.Off) {
            isCurrent = false
            return
        }
        val new =
            Key(
                s.screen,
                s.user,
                wallpaperManager.getWallpaperIdForUser(FLAG_SYSTEM, s.user),
                wallpaperManager.getWallpaperIdForUser(FLAG_LOCK, s.user),
            )
        if (new != key) {
            // While it is looked at, the old wallpaper is there until the new one is.
            if (!isCurrent || new.screen != key?.screen || new.user != key?.user) blank()
            if (new.screen != key?.screen) {
                renderer?.close()
                renderer = null
            }
            key = new
            lastPixels = IntArray(0)
            readings = null
            goal = null
        }
        if (s.isLeavingHome && new.isSeparate) return
        failures = 0
        when {
            !s.isLive || s.held != null -> settle(s)
            s.mode == Mode.Lit -> followLive(s)
            else -> followDozing(s)
        }
    }

    /** Until two pictures in a row are the same. After that only a material that is new in use needs another one. */
    private suspend fun settle(s: Situation) {
        while (true) {
            when (update(s, isMeasured = true)) {
                Outcome.Same -> live.wanted.first { live.lacks(it) }
                Outcome.Changed -> delay(SETTLE)
                Outcome.Failed -> if (failures > MAX_TRIES) return else delay(retryDelay())
            }
        }
    }

    private suspend fun followLive(s: Situation) {
        val start = SystemClock.elapsedRealtime()
        var measured = 0L
        var changed = start
        while (true) {
            val now = SystemClock.elapsedRealtime()
            // At first every picture is measured: the mirror may be of a wallpaper that is just being hidden.
            val isMeasured = now - start < MEASURE_INTERVAL || now - measured >= MEASURE_INTERVAL
            if (isMeasured) measured = now
            when (update(s, isMeasured)) {
                Outcome.Changed -> if (isMeasured) changed = now
                Outcome.Same -> {}
                Outcome.Failed -> if (failures > MAX_TRIES) return else delay(retryDelay())
            }
            // A live wallpaper that stands still is only looked at.
            val interval = if (now - changed > STANDSTILL) MEASURE_INTERVAL else INTERVAL
            val rest = (now + interval - SystemClock.elapsedRealtime()).coerceAtLeast(MIN_PAUSE)
            if (failures == 0) withTimeoutOrNull(rest) { live.wanted.first { live.lacks(it) } } else delay(rest)
        }
    }

    /**
     * Only when the clock wakes the device up anyway. A wake lock is not worth it: a picture may come a minute late.
     */
    private suspend fun followDozing(s: Situation) {
        if (live.isBlank) update(s, isMeasured = true)
        // Until the wallpaper has turned into that of the always-on display.
        delay(DOZE_SETTLE)
        update(s, isMeasured = true)
        capture.release()
        var last = SystemClock.elapsedRealtime()
        keyguard.dozeTimeTick.drop(1).conflate().collect {
            val now = SystemClock.elapsedRealtime()
            if (now - last < DOZE_INTERVAL) return@collect
            last = now
            update(s, isMeasured = true)
            capture.release()
        }
    }

    private suspend fun update(s: Situation, isMeasured: Boolean): Outcome =
        traceAsync("FundamentalBackdrop#update") {
            if (s.held != null) return@traceAsync update(s, isMeasured, s.held.small)
            val screen = s.screen
            val shot = capture.take(screen.width, screen.height, screen.w, screen.h) ?: return@traceAsync failed()
            try {
                // Its place is black in the picture.
                if (shot.containsSecureLayers()) return@traceAsync failed(isWrong = true)
                val source =
                    Bitmap.wrapHardwareBuffer(shot.hardwareBuffer, shot.colorSpace) ?: return@traceAsync failed()
                try {
                    update(s, isMeasured, source)
                } finally {
                    source.recycle()
                }
            } finally {
                shot.close()
            }
        }

    private suspend fun update(s: Situation, isMeasured: Boolean, source: Bitmap): Outcome {
        var isSame = false
        if (isMeasured) {
            val measured = measure(source) ?: return failed(isWrong = true)
            isSame = pixels.contentEquals(lastPixels)
            if (isSame && isLastShown && !isMoving && !live.lacks(live.wanted.value)) {
                failures = 0
                isCurrent = true
                return Outcome.Same
            }
            if (!isSame) {
                // The always-on display's own, darker picture must not make its scrim lighter.
                if (s.mode == Mode.Lit || goal == null) goal = measured
                pixels = lastPixels.also { lastPixels = pixels }
                isLastShown = false
            }
        }
        val to = goal ?: return failed()
        val next = next(to, isSudden = !s.isLive || live.isBlank, isHeld = s.held != null)
        val pictures = render(source, s.screen, next.dim, next.opacity) ?: return failed()
        withContext(main) {
            live.show(pictures, next.dim, next.behind, next.dozeScrim)
            dozeScrim.set(next.dozeScrim)
            _backdrop.value = live
        }
        readings = next
        isLastShown = isMeasured
        failures = 0
        isCurrent = true
        return if (isSame) Outcome.Same else Outcome.Changed
    }

    private fun next(to: Readings, isSudden: Boolean, isHeld: Boolean): Readings {
        val from = readings
        if (isSudden || isHeld || from == null) {
            isMoving = false
            // While it is held nothing may change, not even slowly.
            return if (isHeld && from != null) from else to
        }
        val next = from.towards(to, isMoving)
        isMoving = next !== from && (next.behind != to.behind || next.dim != to.dim)
        return next
    }

    /** Reads the picture back. That takes the render thread a moment, so it is not done for every one. */
    private suspend fun measure(source: Bitmap): Readings? {
        val copy = source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        val w = copy.width
        val h = copy.height
        if (pixels.size != w * h) pixels = IntArray(w * h)
        copy.getPixels(pixels, 0, w, 0, 0, w, h)
        copy.recycle()
        currentCoroutineContext().ensureActive()
        return Readings.of(pixels, w, h)
    }

    private suspend fun render(source: Bitmap, screen: Screen, dim: Float, opacity: Float): Map<Material, ImageBitmap>? {
        val renderer = renderer ?: MaterialRenderer(screen.w, screen.h, screen.density / SHRINK).also { renderer = it }
        return live.wanted.value.associateWith {
            (renderer.render(source, dim, opacity, it, live::isInUse) ?: return null).asImageBitmap()
        }
    }

    /**
     * The pictures of the same wallpaper stay for a few more tries. They go at once if what has come [isWrong]: then
     * the wallpaper is not what it was.
     */
    private suspend fun failed(isWrong: Boolean = false): Outcome {
        capture.release()
        failures++
        if (failures >= MAX_FAILURES || isWrong && failures > 1) blank()
        return Outcome.Failed
    }

    /** The first time at once, because most likely only the mirror was of the wrong wallpaper. */
    private fun retryDelay() = if (failures <= 1) MIN_PAUSE else SETTLE shl failures.coerceAtMost(4)

    private suspend fun blank() {
        lastPixels = IntArray(0)
        if (!live.isBlank) withContext(main) { live.blank() }
    }

    private companion object {
        const val TAG = "FundamentalBackdrop"
        /** The pictures are this much smaller than the display. */
        const val SHRINK = 8
        /** Between two pictures of a live wallpaper, in milliseconds like all of these. */
        const val INTERVAL = 100L
        const val MIN_PAUSE = 30L
        const val MEASURE_INTERVAL = 1_000L
        /** After this long without a change a live wallpaper counts as still. */
        const val STANDSTILL = 3_000L
        const val SETTLE = 250L
        const val HOLD_LIMIT = 500L
        const val DOZE_SETTLE = 1_500L
        const val DOZE_INTERVAL = 55_000L
        const val MAX_FAILURES = 3
        const val MAX_TRIES = 8
    }
}
