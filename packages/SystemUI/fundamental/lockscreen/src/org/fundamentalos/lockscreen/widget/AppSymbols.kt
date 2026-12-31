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

package org.fundamentalos.lockscreen.widget

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.PatternMatcher
import android.util.LruCache
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.drawscope.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.fundamentalos.lockscreen.config.LockscreenConfig

/**
 * Whose apps the widgets show: a context of the user who is looking at them. Null: that of the composition, which
 * in SystemUI always belongs to the first user.
 */
val LocalAppContext = staticCompositionLocalOf<Context?> { null }

/** [scale] is the size of the drawable in relation to the disc. */
internal class AppSymbol(val drawable: Drawable, val scale: Float, val label: String, val updated: Long)

/** The symbols of the apps in the widgets. They are loaded in the background and kept, so that they are there at once the next time. */
internal object AppSymbols {
    /** Most apps only count as there once the phone has been unlocked after it was started. The lock screen comes before that. */
    private const val LOCKED_TOO = PackageManager.MATCH_DIRECT_BOOT_AWARE or PackageManager.MATCH_DIRECT_BOOT_UNAWARE

    /** The longer side of a symbol, as a part of the disc. */
    private const val LONGEST = 34f / 58

    /** Twice as many as fit into a row, for two users. */
    private val cache = LruCache<String, AppSymbol>(2 * LockscreenConfig.COLUMNS)

    fun known(context: Context, component: String): AppSymbol? = cache[key(context, component)]

    /** Null if there is no such app. Follows its updates while it is collected, and catches up on those before. */
    fun of(context: Context, component: String): Flow<AppSymbol?> = changes(context, component).conflate()
        .map { load(context, component) }.flowOn(Dispatchers.IO)

    private fun key(context: Context, component: String) = "${context.applicationInfo.uid} $component"

    private fun changes(context: Context, component: String) = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(Unit)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
            addDataSchemeSpecificPart(component.substringBefore('/'), PatternMatcher.PATTERN_LITERAL)
        }
        val registered = try {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            true
        } catch (_: RuntimeException) {  // the user is just being removed, for example; the symbol then stays as it is
            false
        }
        send(Unit)
        awaitClose { if (registered) context.unregisterReceiver(receiver) }
    }

    private fun load(context: Context, component: String): AppSymbol? {
        val key = key(context, component)
        val app = try {
            val name = ComponentName.unflattenFromString(component)!!
            val pm = context.packageManager
            val updated = pm.getPackageInfo(name.packageName, LOCKED_TOO).lastUpdateTime
            val activity = pm.getActivityInfo(name, LOCKED_TOO)
            cache[key]?.takeIf { it.updated == updated } ?: activity.loadIcon(pm).let { icon ->
                val symbol = (icon as? AdaptiveIconDrawable)?.let { it.monochrome ?: it.foreground }
                val drawable = (symbol ?: icon).mutate()
                // An adaptive icon's layers are half as large again as what is visible of them.
                val scale = minOf(LONGEST / (runCatching { extent(drawable) }.getOrNull() ?: 1f), if (symbol != null) 1.5f else 1f)
                AppSymbol(drawable, scale, activity.loadLabel(pm).toString(), updated)
            }
        } catch (_: Exception) {  // not installed, disabled, or its resources are broken
            null
        }
        if (app != null) cache.put(key, app) else cache.remove(key)
        return app
    }

    /** How much of its width or height what [drawable] shows takes up, whichever is more. Every app leaves another margin. */
    private fun extent(drawable: Drawable): Float {
        val n = 96
        val pixels = IntArray(n * n)
        val bitmap = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, n, n)
        drawable.draw(Canvas(bitmap))
        bitmap.getPixels(pixels, 0, n, 0, 0, n, n)
        bitmap.recycle()
        val seen = pixels.indices.filter { Color.alpha(pixels[it]) > 100 } // without shadows
        if (seen.isEmpty()) return 1f
        val x = seen.maxOf { it % n } - seen.minOf { it % n } + 1
        val y = seen.last() / n - seen.first() / n + 1
        return maxOf(x, y) / n.toFloat()
    }
}
