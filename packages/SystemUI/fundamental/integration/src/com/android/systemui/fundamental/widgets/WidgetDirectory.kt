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
package com.android.systemui.fundamental.widgets

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Resources
import android.os.UserHandle
import android.util.Log
import com.android.systemui.dagger.qualifiers.Application
import javax.inject.Inject
import org.fundamentalos.lockscreen.widget.WidgetInfo
import org.fundamentalos.widget.WidgetContract
import org.fundamentalos.widget.WidgetLayout
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

/** An app that supplies widgets. */
class WidgetApp(
    val component: ComponentName,
    val uid: Int,
    /** Comes with the system and is signed like it. */
    val isTrusted: Boolean,
    /** In the order in which the app names them. */
    val widgets: List<WidgetInfo>,
) {
    val packageName: String
        get() = component.packageName

    /** Those that would like to be seen on a locked phone. */
    val public: Set<String> = widgets.filter { it.asksPublic }.map { it.id }.toSet()
}

/** Reads what the apps declare. No app is started for that. Blocks, so only for the background. */
class WidgetDirectory @Inject constructor(@Application private val context: Context) {
    /** Our own come first. */
    fun apps(user: UserHandle): List<WidgetApp> =
        query(user, Intent(WidgetContract.ACTION_PROVIDE)).sortedByDescending { it.isTrusted }

    fun app(user: UserHandle, packageName: String): WidgetApp? =
        query(user, Intent(WidgetContract.ACTION_PROVIDE).setPackage(packageName)).firstOrNull()

    private fun query(user: UserHandle, intent: Intent): List<WidgetApp> {
        val packages = context.createContextAsUser(user, 0).packageManager
        return packages
            .queryIntentServices(intent, PackageManager.GET_META_DATA)
            .mapNotNull { it.serviceInfo }
            // One service for each app is enough, and the ids would not be unique otherwise.
            .distinctBy { it.packageName }
            .mapNotNull { read(packages, it) }
    }

    private fun read(packages: PackageManager, service: ServiceInfo): WidgetApp? {
        val name = service.packageName
        val problem =
            when {
                !service.exported -> "is not exported"
                // Otherwise every app could ask for the data.
                service.permission != WidgetContract.PERMISSION_BIND -> "is not guarded by the permission"
                packages.checkPermission(WidgetContract.PERMISSION_PROVIDE, name) !=
                    PackageManager.PERMISSION_GRANTED -> "belongs to an app without the permission"
                else -> null
            }
        if (problem != null) {
            Log.w(TAG, "${service.componentName.flattenToShortString()} $problem")
            return null
        }
        val app = service.applicationInfo
        val isTrusted = app.isSystemApp && app.isSignedWithPlatformKey
        val widgets =
            try {
                parse(packages, service, isTrusted)
            } catch (e: XmlPullParserException) {
                Log.w(TAG, "the widgets of $name cannot be read", e)
                emptyList()
            } catch (e: Exception) {
                // The resources are those of the app, and can be broken in every way.
                Log.w(TAG, "the widgets of $name cannot be loaded", e)
                emptyList()
            }
        if (widgets.isEmpty()) return null
        return WidgetApp(service.componentName, app.uid, isTrusted, widgets)
    }

    private fun parse(packages: PackageManager, service: ServiceInfo, isTrusted: Boolean): List<WidgetInfo> {
        val app = service.applicationInfo
        val resources = packages.getResourcesForApplication(app)
        val appName = app.loadLabel(packages).short()
        val widgets = mutableListOf<WidgetInfo>()
        (service.loadXmlMetaData(packages, WidgetContract.META_DATA) ?: return emptyList()).use { xml ->
            var steps = 0
            var room = MAX_PREVIEWS
            while (xml.next() != XmlPullParser.END_DOCUMENT && widgets.size < MAX_WIDGETS && ++steps < MAX_STEPS) {
                if (xml.eventType != XmlPullParser.START_TAG || xml.name != "widget") continue
                val id = xml.getAttributeValue(null, "id")
                if (id == null || !ID.matches(id)) {
                    Log.w(TAG, "${service.packageName}: a widget without a proper id")
                    continue
                }
                val label = xml.getAttributeResourceValue(null, "label", 0)
                widgets +=
                    WidgetInfo().apply {
                        this.id = "${service.packageName}/$id"
                        name = if (label != 0) resources.getText(label).short() else appName
                        columns = xml.getAttributeIntValue(null, "columns", 1).coerceIn(1, 2)
                        this.app = appName
                        this.isTrusted = isTrusted
                        asksPublic = xml.getAttributeBooleanValue(null, "public", false)
                        preview = resources.preview(xml.getAttributeResourceValue(null, "preview", 0), room)
                        room -= preview?.length ?: 0
                    }
            }
        }
        return widgets.distinctBy { it.id }
    }

    /** Null as well if this version could not draw it, or if it takes more than [room]. */
    private fun Resources.preview(id: Int, room: Int): String? {
        if (id == 0) return null
        val text =
            openRawResource(id).use { stream ->
                stream.readNBytes(room + 1).toString(Charsets.UTF_8)
            }
        return text.takeIf { it.length <= room && WidgetLayout.fromJson(it) != null }
    }

    private fun CharSequence.short() = toString().trim().take(MAX_NAME)

    private companion object {
        const val TAG = "FundamentalWidgets"
        const val MAX_WIDGETS = 16
        const val MAX_NAME = 60
        /** Of the XML. */
        const val MAX_STEPS = 500
        /** The previews of one app together, in characters: the editor gets all apps in one answer. */
        const val MAX_PREVIEWS = 16_384
        val ID = Regex("[A-Za-z0-9_.-]{1,64}")
    }
}
