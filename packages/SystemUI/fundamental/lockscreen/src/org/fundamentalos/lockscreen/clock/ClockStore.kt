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

package org.fundamentalos.lockscreen.clock

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.RectF
import android.util.Log
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidPath
import dalvik.system.PathClassLoader
import org.fundamentalos.clock.ClockFace
import org.fundamentalos.clock.ClockHost
import org.fundamentalos.ui.foundation.continuousPath

/** The clocks that are installed. A clock is only loaded once somebody asks for it. */
@Stable
class ClockStore(private val context: Context) {
    private val host = object : ClockHost {
        override fun roundRect(bounds: RectF, radius: Float) =
            continuousPath(Size(bounds.width(), bounds.height()), radius).asAndroidPath().apply { offset(bounds.left, bounds.top) }
    }
    private val plain by lazy { PlainClock(context, host) }
    private val builtIn by lazy { Clock("plain", plain) }
    private var installed by mutableStateOf(find())

    /** In the order in which to offer them; never empty. */
    val all: List<Clock> get() = installed.mapNotNull { it.clock }.ifEmpty { listOf(builtIn) }

    /** The built-in one, if there is no such clock. */
    fun byId(id: String): Clock = installed.find { it.id == id }?.clock ?: builtIn

    /** To be called when an app has been installed, updated or removed. Clocks that are still the same stay loaded. */
    fun refresh() {
        val known = installed
        val found = find().map { new -> known.find { it.source == new.source } ?: new }
        if (found != known) installed = found
    }

    private data class Source(val name: ComponentName, val id: String, /** Another one after every update. */ val file: String)

    private inner class Installed(val source: Source) {
        val id get() = source.id
        val clock by lazy { load(source)?.let { Clock(id, it, plain) } }
    }

    private fun find(): List<Installed> = try {
        val packages = context.packageManager
        // Those that are not needed before the first unlock are not found before it otherwise.
        val flags = PackageManager.GET_META_DATA or PackageManager.MATCH_DIRECT_BOOT_AWARE or PackageManager.MATCH_DIRECT_BOOT_UNAWARE
        packages.queryIntentServices(Intent(ClockFace.ACTION), flags).map { it.serviceInfo }
            // Their code gets all the rights of this process.
            .filter { packages.checkSignatures(context.packageName, it.packageName) == PackageManager.SIGNATURE_MATCH }
            .filter { it.metaData?.getInt(ClockFace.META_VERSION) == ClockFace.VERSION }
            .mapNotNull { s ->
                val id = s.metaData.getString(ClockFace.META_ID) ?: return@mapNotNull null
                Installed(Source(ComponentName(s.packageName, s.name), id, s.applicationInfo.sourceDir))
            }.distinctBy { it.id }
    } catch (e: RuntimeException) { // the system is going down
        Log.e(TAG, "cannot look for clocks", e)
        emptyList()
    }

    private fun load(source: Source): ClockFace? = try {
        PathClassLoader(source.file, SharedClasses).loadClass(source.name.className)
            .getConstructor(Context::class.java, ClockHost::class.java)
            .newInstance(context.createPackageContext(source.name.packageName, 0), host) as ClockFace
    } catch (e: Exception) {
        Log.e(TAG, "cannot load ${source.name}", e)
        null
    } catch (e: LinkageError) {
        Log.e(TAG, "cannot load ${source.name}", e)
        null
    }
}

/** What a clock sees of the classes around it: the framework and the interface to us. */
private object SharedClasses : ClassLoader(Context::class.java.classLoader) {
    private val PACKAGE = ClockFace::class.java.name.substringBeforeLast('.') + "."

    override fun findClass(name: String): Class<*> =
        if (name.startsWith(PACKAGE)) ClockFace::class.java.classLoader!!.loadClass(name) else super.findClass(name)
}
