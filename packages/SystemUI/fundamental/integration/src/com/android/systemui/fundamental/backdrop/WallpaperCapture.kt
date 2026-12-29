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

import android.graphics.Rect
import android.util.Log
import android.view.SurfaceControl
import android.view.WindowManagerGlobal
import android.window.ScreenCaptureInternal
import android.window.ScreenCaptureInternal.LayerCaptureArgs
import android.window.ScreenCaptureInternal.ScreenCaptureListener
import android.window.ScreenCaptureInternal.ScreenshotHardwareBuffer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Takes small pictures of the wallpaper's layer alone, of whatever kind the wallpaper is. The window manager gives us
 * a mirror of the layer that is on top of the visible wallpapers at that moment. The mirror follows everything that
 * happens inside of it, such as zoom and offset, but not the fading of its parents during a transition. It shows
 * nothing once that wallpaper is hidden or gone; [release] it then to get another one.
 *
 * Not for the main thread.
 */
class WallpaperCapture(private val displayId: Int) {
    private var mirror: SurfaceControl? = null

    /** The display from its top left corner to [width], [height], as a picture of [w] x [h]. The caller closes it. */
    suspend fun take(width: Int, height: Int, w: Int, h: Int): ScreenshotHardwareBuffer? {
        val layer = mirror ?: mirror()?.also { mirror = it } ?: return null
        val args =
            LayerCaptureArgs.Builder(layer)
                .setSourceCrop(Rect(0, 0, width, height))
                // SurfaceFlinger rounds down.
                .setFrameScale((w + .01f) / width, (h + .01f) / height)
                .build()
        val result = CompletableDeferred<ScreenshotHardwareBuffer?>()
        val listener = ScreenCaptureListener { buffer, status ->
            if (!result.complete(buffer.takeIf { status == 0 })) buffer?.close()
        }
        if (ScreenCaptureInternal.captureLayers(args, listener) != 0) return null
        try {
            return withTimeoutOrNull(TIMEOUT) { result.await() }
        } finally {
            // Too late then: the listener closes it.
            result.cancel()
        }
    }

    fun release() {
        mirror?.release()
        mirror = null
    }

    private fun mirror(): SurfaceControl? {
        val layer = WindowManagerGlobal.getInstance().mirrorWallpaperSurface(displayId)
        if (layer == null || !layer.isValid) {
            Log.i(TAG, "no visible wallpaper")
            return null
        }
        // SurfaceFlinger does not find a new layer before the next transaction.
        SurfaceControl.Transaction().use { it.setLayer(layer, 0).apply(/* sync= */ true) }
        return layer
    }

    private companion object {
        const val TAG = "FundamentalBackdrop"
        const val TIMEOUT = 500L
    }
}
