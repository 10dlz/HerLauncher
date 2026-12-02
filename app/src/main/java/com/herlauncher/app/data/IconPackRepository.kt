package com.herlauncher.app.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import com.herlauncher.app.model.IconPackInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.util.concurrent.ConcurrentHashMap

class IconPackRepository(private val context: Context) {

    private val themeActions = listOf(
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.anddoes.launcher.THEME",
        "com.gau.go.launcherex.theme"
    )

    private val knownMaterialPacks = listOf(
        "app.lawnchair.lawnicons",
        "app.lawnchair.lawnicons.debug",
        "com.pashapuma.pix.material.you.iconpack",
        "com.pashapuma.pix.material.you.dark",
        "com.akbon.myd"
    )

    private val parsedMaps = ConcurrentHashMap<String, Map<String, String>>()

    suspend fun getInstalledIconPacks(): List<IconPackInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val found = linkedMapOf<String, IconPackInfo>()

        for (action in themeActions) {
            val resolved = runCatching {
                pm.queryIntentActivities(Intent(action), PackageManager.GET_META_DATA)
            }.getOrDefault(emptyList())

            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (!found.containsKey(pkg)) {
                    val label = ri.loadLabel(pm)?.toString() ?: pkg
                    found[pkg] = IconPackInfo(packageName = pkg, label = label)
                }
            }
        }

        for (pkg in knownMaterialPacks) {
            if (!found.containsKey(pkg)) {
                runCatching {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    val label = pm.getApplicationLabel(appInfo).toString()
                    found[pkg] = IconPackInfo(packageName = pkg, label = label)
                }
            }
        }

        found.values.sortedBy { it.label.lowercase() }
    }

    fun getDrawableForComponent(
        packPackage: String,
        componentName: ComponentName
    ): Drawable? {
        val map = parsedMaps.getOrPut(packPackage) { parseAppFilter(packPackage) }
        val compKey = "ComponentInfo{${componentName.packageName}/${componentName.className}}"
        val drawableName = map[compKey]
            ?: map["ComponentInfo{${componentName.packageName}/*}"]
            ?: return null

        return runCatching {
            val res = context.packageManager.getResourcesForApplication(packPackage)
            val resId = res.getIdentifier(drawableName, "drawable", packPackage)
            if (resId != 0) res.getDrawable(resId, null) else null
        }.getOrNull()
    }

    private fun parseAppFilter(packPackage: String): Map<String, String> {
        val result = HashMap<String, String>(512)
        val res: Resources = runCatching {
            context.packageManager.getResourcesForApplication(packPackage)
        }.getOrNull() ?: return emptyMap()

        // Try res/xml/appfilter first
        val xmlId = res.getIdentifier("appfilter", "xml", packPackage)
        if (xmlId != 0) {
            runCatching {
                res.getXml(xmlId).use { parser ->
                    readXmlEntries(parser, result)
                }
            }
        }

        // Fallback to assets/appfilter.xml
        if (result.isEmpty()) {
            runCatching {
                res.assets.open("appfilter.xml").use { stream ->
                    val factory = XmlPullParserFactory.newInstance()
                    val parser = factory.newPullParser()
                    parser.setInput(stream, "UTF-8")
                    readXmlEntries(parser, result)
                }
            }
        }

        return result
    }

    private fun readXmlEntries(parser: XmlPullParser, out: MutableMap<String, String>) {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    out[component] = drawable
                }
            }
            event = parser.next()
        }
    }
}
