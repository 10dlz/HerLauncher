package com.herlauncher.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.BuiltInWidgetType
import com.herlauncher.app.model.GlassDockSettings
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.IconShape
import com.herlauncher.app.model.IconThemeMode
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.MonetPresets
import com.herlauncher.app.model.PaletteSource
import com.herlauncher.app.model.PaletteStyle
import com.herlauncher.app.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "her_launcher_prefs")

class LayoutStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PALETTE_SOURCE = stringPreferencesKey("palette_source")
        val PALETTE_STYLE = stringPreferencesKey("palette_style")
        val SEED_COLOR = intPreferencesKey("seed_color")
        val ICON_SHAPE = stringPreferencesKey("icon_shape")
        val ICON_THEME_MODE = stringPreferencesKey("icon_theme_mode")
        val ICON_SCALE = floatPreferencesKey("icon_scale")
        val ACTIVE_ICON_PACK = stringPreferencesKey("active_icon_pack")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val GRID_ROWS = intPreferencesKey("grid_rows")
        val SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        val SHOW_DRAWER_LABELS = booleanPreferencesKey("show_drawer_labels")
        val SHOW_AT_A_GLANCE = booleanPreferencesKey("show_at_a_glance")
        val SHOW_WEATHER = booleanPreferencesKey("show_weather")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val SHOW_SEARCH_IN_DOCK = booleanPreferencesKey("show_search_in_dock")
        val SHOW_SUGGESTED_DRAWER = booleanPreferencesKey("show_suggested_drawer")
        val SWIPE_DOWN_NOTIFS = booleanPreferencesKey("swipe_down_notifs")
        val GLASS_ENABLED = booleanPreferencesKey("glass_enabled")
        val GLASS_OPACITY = floatPreferencesKey("glass_opacity")
        val GLASS_BLUR = floatPreferencesKey("glass_blur")
        val GLASS_CORNER = floatPreferencesKey("glass_corner")
        val GLASS_BORDER_GLOW = booleanPreferencesKey("glass_border_glow")
        val GLASS_TINT = floatPreferencesKey("glass_tint")
        val HIDDEN_APPS = stringSetPreferencesKey("hidden_apps")
        val CUSTOM_LABELS_JSON = stringPreferencesKey("custom_labels_json")
        val CUSTOM_ICONS_JSON = stringPreferencesKey("custom_icons_json")
        val CUSTOM_WALLPAPER_PATH = stringPreferencesKey("custom_wallpaper_path")
        val USE_CUSTOM_WALLPAPER_BG = booleanPreferencesKey("use_custom_wallpaper_bg")
    }

    private val layoutFile = File(context.filesDir, "her_layout.json")
    private val _layout = MutableStateFlow<LauncherLayout?>(null)
    val layout: StateFlow<LauncherLayout?> = _layout.asStateFlow()

    val settingsFlow: Flow<LauncherSettings> = context.dataStore.data.map { prefs ->
        LauncherSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            paletteSource = prefs[Keys.PALETTE_SOURCE]?.let { runCatching { PaletteSource.valueOf(it) }.getOrNull() }
                ?: PaletteSource.WALLPAPER_SYSTEM,
            paletteStyle = prefs[Keys.PALETTE_STYLE]?.let { runCatching { PaletteStyle.valueOf(it) }.getOrNull() }
                ?: PaletteStyle.TONAL_SPOT,
            seedColorArgb = prefs[Keys.SEED_COLOR] ?: MonetPresets.list.first().seedArgb,
            iconShape = prefs[Keys.ICON_SHAPE]?.let { runCatching { IconShape.valueOf(it) }.getOrNull() }
                ?: IconShape.CIRCLE,
            iconThemeMode = prefs[Keys.ICON_THEME_MODE]?.let { runCatching { IconThemeMode.valueOf(it) }.getOrNull() }
                ?: IconThemeMode.FORCE_MATERIAL_YOU,
            iconScale = prefs[Keys.ICON_SCALE] ?: 1.0f,
            activeIconPackPackage = prefs[Keys.ACTIVE_ICON_PACK]?.takeIf { it.isNotBlank() },
            gridColumns = prefs[Keys.GRID_COLUMNS] ?: 4,
            gridRows = prefs[Keys.GRID_ROWS] ?: 5,
            showHomeLabels = prefs[Keys.SHOW_HOME_LABELS] ?: true,
            showDrawerLabels = prefs[Keys.SHOW_DRAWER_LABELS] ?: true,
            showAtAGlance = prefs[Keys.SHOW_AT_A_GLANCE] ?: true,
            showWeatherInAtAGlance = prefs[Keys.SHOW_WEATHER] ?: true,
            weatherCity = prefs[Keys.WEATHER_CITY] ?: "",
            showSearchInDock = prefs[Keys.SHOW_SEARCH_IN_DOCK] ?: true,
            showSuggestedAppsInDrawer = prefs[Keys.SHOW_SUGGESTED_DRAWER] ?: true,
            swipeDownForNotifications = prefs[Keys.SWIPE_DOWN_NOTIFS] ?: true,
            glassDock = GlassDockSettings(
                enabled = prefs[Keys.GLASS_ENABLED] ?: true,
                opacity = prefs[Keys.GLASS_OPACITY] ?: 0.42f,
                blurRadiusDp = prefs[Keys.GLASS_BLUR] ?: 22f,
                cornerRadiusDp = prefs[Keys.GLASS_CORNER] ?: 28f,
                borderGlow = prefs[Keys.GLASS_BORDER_GLOW] ?: true,
                tintStrength = prefs[Keys.GLASS_TINT] ?: 0.35f
            ),
            hiddenAppKeys = prefs[Keys.HIDDEN_APPS] ?: emptySet(),
            customLabels = decodeStringMap(prefs[Keys.CUSTOM_LABELS_JSON]),
            customIconUriByKey = decodeStringMap(prefs[Keys.CUSTOM_ICONS_JSON]),
            customWallpaperPath = prefs[Keys.CUSTOM_WALLPAPER_PATH]?.takeIf { it.isNotBlank() },
            useCustomWallpaperBackground = prefs[Keys.USE_CUSTOM_WALLPAPER_BG] ?: false
        )
    }

    suspend fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        context.dataStore.edit { prefs ->
            val current = LauncherSettings(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.SYSTEM,
                paletteSource = prefs[Keys.PALETTE_SOURCE]?.let { runCatching { PaletteSource.valueOf(it) }.getOrNull() }
                    ?: PaletteSource.WALLPAPER_SYSTEM,
                paletteStyle = prefs[Keys.PALETTE_STYLE]?.let { runCatching { PaletteStyle.valueOf(it) }.getOrNull() }
                    ?: PaletteStyle.TONAL_SPOT,
                seedColorArgb = prefs[Keys.SEED_COLOR] ?: MonetPresets.list.first().seedArgb,
                iconShape = prefs[Keys.ICON_SHAPE]?.let { runCatching { IconShape.valueOf(it) }.getOrNull() }
                    ?: IconShape.CIRCLE,
                iconThemeMode = prefs[Keys.ICON_THEME_MODE]?.let { runCatching { IconThemeMode.valueOf(it) }.getOrNull() }
                    ?: IconThemeMode.FORCE_MATERIAL_YOU,
                iconScale = prefs[Keys.ICON_SCALE] ?: 1.0f,
                activeIconPackPackage = prefs[Keys.ACTIVE_ICON_PACK]?.takeIf { it.isNotBlank() },
                gridColumns = prefs[Keys.GRID_COLUMNS] ?: 4,
                gridRows = prefs[Keys.GRID_ROWS] ?: 5,
                showHomeLabels = prefs[Keys.SHOW_HOME_LABELS] ?: true,
                showDrawerLabels = prefs[Keys.SHOW_DRAWER_LABELS] ?: true,
                showAtAGlance = prefs[Keys.SHOW_AT_A_GLANCE] ?: true,
                showWeatherInAtAGlance = prefs[Keys.SHOW_WEATHER] ?: true,
                weatherCity = prefs[Keys.WEATHER_CITY] ?: "",
                showSearchInDock = prefs[Keys.SHOW_SEARCH_IN_DOCK] ?: true,
                showSuggestedAppsInDrawer = prefs[Keys.SHOW_SUGGESTED_DRAWER] ?: true,
                swipeDownForNotifications = prefs[Keys.SWIPE_DOWN_NOTIFS] ?: true,
                glassDock = GlassDockSettings(
                    enabled = prefs[Keys.GLASS_ENABLED] ?: true,
                    opacity = prefs[Keys.GLASS_OPACITY] ?: 0.42f,
                    blurRadiusDp = prefs[Keys.GLASS_BLUR] ?: 22f,
                    cornerRadiusDp = prefs[Keys.GLASS_CORNER] ?: 28f,
                    borderGlow = prefs[Keys.GLASS_BORDER_GLOW] ?: true,
                    tintStrength = prefs[Keys.GLASS_TINT] ?: 0.35f
                ),
                hiddenAppKeys = prefs[Keys.HIDDEN_APPS] ?: emptySet(),
                customLabels = decodeStringMap(prefs[Keys.CUSTOM_LABELS_JSON]),
                customIconUriByKey = decodeStringMap(prefs[Keys.CUSTOM_ICONS_JSON]),
                customWallpaperPath = prefs[Keys.CUSTOM_WALLPAPER_PATH]?.takeIf { it.isNotBlank() },
                useCustomWallpaperBackground = prefs[Keys.USE_CUSTOM_WALLPAPER_BG] ?: false
            )
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.PALETTE_SOURCE] = updated.paletteSource.name
            prefs[Keys.PALETTE_STYLE] = updated.paletteStyle.name
            prefs[Keys.SEED_COLOR] = updated.seedColorArgb
            prefs[Keys.ICON_SHAPE] = updated.iconShape.name
            prefs[Keys.ICON_THEME_MODE] = updated.iconThemeMode.name
            prefs[Keys.ICON_SCALE] = updated.iconScale
            prefs[Keys.ACTIVE_ICON_PACK] = updated.activeIconPackPackage.orEmpty()
            prefs[Keys.GRID_COLUMNS] = updated.gridColumns
            prefs[Keys.GRID_ROWS] = updated.gridRows
            prefs[Keys.SHOW_HOME_LABELS] = updated.showHomeLabels
            prefs[Keys.SHOW_DRAWER_LABELS] = updated.showDrawerLabels
            prefs[Keys.SHOW_AT_A_GLANCE] = updated.showAtAGlance
            prefs[Keys.SHOW_WEATHER] = updated.showWeatherInAtAGlance
            prefs[Keys.WEATHER_CITY] = updated.weatherCity
            prefs[Keys.SHOW_SEARCH_IN_DOCK] = updated.showSearchInDock
            prefs[Keys.SHOW_SUGGESTED_DRAWER] = updated.showSuggestedAppsInDrawer
            prefs[Keys.SWIPE_DOWN_NOTIFS] = updated.swipeDownForNotifications
            prefs[Keys.GLASS_ENABLED] = updated.glassDock.enabled
            prefs[Keys.GLASS_OPACITY] = updated.glassDock.opacity
            prefs[Keys.GLASS_BLUR] = updated.glassDock.blurRadiusDp
            prefs[Keys.GLASS_CORNER] = updated.glassDock.cornerRadiusDp
            prefs[Keys.GLASS_BORDER_GLOW] = updated.glassDock.borderGlow
            prefs[Keys.GLASS_TINT] = updated.glassDock.tintStrength
            prefs[Keys.HIDDEN_APPS] = updated.hiddenAppKeys
            prefs[Keys.CUSTOM_LABELS_JSON] = encodeStringMap(updated.customLabels)
            prefs[Keys.CUSTOM_ICONS_JSON] = encodeStringMap(updated.customIconUriByKey)
            prefs[Keys.CUSTOM_WALLPAPER_PATH] = updated.customWallpaperPath.orEmpty()
            prefs[Keys.USE_CUSTOM_WALLPAPER_BG] = updated.useCustomWallpaperBackground
        }
    }

    suspend fun loadOrInitLayout(availableApps: List<AppInfo>): LauncherLayout = withContext(Dispatchers.IO) {
        val current = _layout.value
        if (current != null) return@withContext current

        val parsed = if (layoutFile.exists()) {
            runCatching { decodeLayout(layoutFile.readText()) }.getOrNull()
        } else {
            null
        }

        val resolved = parsed ?: createDefaultPixelLayout(availableApps).also {
            saveLayoutInternal(it)
        }
        _layout.value = resolved
        resolved
    }

    suspend fun saveLayout(newLayout: LauncherLayout) = withContext(Dispatchers.IO) {
        _layout.value = newLayout
        saveLayoutInternal(newLayout)
    }

    suspend fun resetLayout(availableApps: List<AppInfo>): LauncherLayout = withContext(Dispatchers.IO) {
        val fresh = createDefaultPixelLayout(availableApps)
        _layout.value = fresh
        saveLayoutInternal(fresh)
        fresh
    }

    fun exportLayoutJson(): String {
        val current = _layout.value ?: return "{}"
        return encodeLayout(current)
    }

    suspend fun importLayoutJson(rawJson: String): Boolean = withContext(Dispatchers.IO) {
        val parsed = runCatching { decodeLayout(rawJson) }.getOrNull() ?: return@withContext false
        _layout.value = parsed
        saveLayoutInternal(parsed)
        true
    }

    private fun saveLayoutInternal(layout: LauncherLayout) {
        runCatching {
            val tmp = File(context.filesDir, "her_layout.tmp")
            tmp.writeText(encodeLayout(layout))
            tmp.renameTo(layoutFile)
        }
    }

    private fun createDefaultPixelLayout(apps: List<AppInfo>): LauncherLayout {
        if (apps.isEmpty()) return LauncherLayout()

        fun findApp(vararg hints: String, excluding: Set<String> = emptySet()): AppInfo? {
            for (hint in hints) {
                val match = apps.firstOrNull { app ->
                    app.key !in excluding && (
                        app.packageName.contains(hint, ignoreCase = true) ||
                            app.label.contains(hint, ignoreCase = true)
                        )
                }
                if (match != null) return match
            }
            return null
        }

        val used = mutableSetOf<String>()
        val dockApps = mutableListOf<String>()
        val dockCandidates = listOf(
            arrayOf("dialer", "telecom", "phone", "телефон"),
            arrayOf("messaging", "mms", "messages", "сообщения", "telegram", "whatsapp"),
            arrayOf("chrome", "browser", "firefox", "opera", "браузер"),
            arrayOf("camera", "камера"),
            arrayOf("photos", "gallery", "галерея", "music", "spotify")
        )
        for (hints in dockCandidates) {
            val match = findApp(*hints, excluding = used)
            if (match != null) {
                dockApps += match.key
                used += match.key
            }
        }
        while (dockApps.size < 4) {
            val fallback = apps.firstOrNull { it.key !in used } ?: break
            dockApps += fallback.key
            used += fallback.key
        }

        val items = mutableListOf<HomeItem>()
        // Page 0: Pixel-style Analog Clock + Compact Calendar at the top, followed by 1 clean row of apps + folder
        items += HomeItem.BuiltInWidget(
            id = UUID.randomUUID().toString(),
            page = 0,
            row = 0,
            col = 0,
            spanX = 2,
            spanY = 2,
            widgetType = BuiltInWidgetType.CLOCK_ANALOG
        )
        items += HomeItem.BuiltInWidget(
            id = UUID.randomUUID().toString(),
            page = 0,
            row = 0,
            col = 2,
            spanX = 2,
            spanY = 2,
            widgetType = BuiltInWidgetType.CALENDAR_COMPACT
        )

        val homeCandidates = listOf(
            arrayOf("vending", "play", "palmstore"),
            arrayOf("settings", "настройки"),
            arrayOf("youtube", "video", "музыка", "music"),
            arrayOf("clock", "deskclock", "часы"),
            arrayOf("calculator", "калькулятор"),
            arrayOf("maps", "карты", "gmail", "mail")
        )
        val pickedHome = mutableListOf<AppInfo>()
        for (hints in homeCandidates) {
            val match = findApp(*hints, excluding = used)
            if (match != null) {
                pickedHome += match
                used += match.key
            }
        }

        // Fill bottom two rows of page 0 neatly (row 3 and row 4)
        var cursor = 0
        for (row in 3..4) {
            for (col in 0..3) {
                if (row == 4 && col == 3) {
                    // Put a starter Google/Tools folder in the last slot
                    val folderKeys = apps.filter { it.key !in used }.take(4).map { it.key }
                    if (folderKeys.isNotEmpty()) {
                        used.addAll(folderKeys)
                        items += HomeItem.FolderItem(
                            id = UUID.randomUUID().toString(),
                            page = 0,
                            row = row,
                            col = col,
                            title = "Сервисы",
                            appKeys = folderKeys
                        )
                    }
                } else {
                    val app = pickedHome.getOrNull(cursor++)
                        ?: apps.firstOrNull { it.key !in used }?.also { used += it.key }
                    if (app != null) {
                        items += HomeItem.AppShortcut(
                            id = UUID.randomUUID().toString(),
                            page = 0,
                            row = row,
                            col = col,
                            componentKey = app.key
                        )
                    }
                }
            }
        }

        // Page 1: Digital Pixel Clock + Battery + Note widget
        items += HomeItem.BuiltInWidget(
            id = UUID.randomUUID().toString(),
            page = 1,
            row = 0,
            col = 0,
            spanX = 4,
            spanY = 2,
            widgetType = BuiltInWidgetType.CLOCK_DIGITAL
        )
        items += HomeItem.BuiltInWidget(
            id = UUID.randomUUID().toString(),
            page = 1,
            row = 2,
            col = 0,
            spanX = 2,
            spanY = 1,
            widgetType = BuiltInWidgetType.BATTERY_DEVICE
        )
        items += HomeItem.BuiltInWidget(
            id = UUID.randomUUID().toString(),
            page = 1,
            row = 3,
            col = 0,
            spanX = 4,
            spanY = 1,
            widgetType = BuiltInWidgetType.QUICK_NOTE,
            noteText = "HerLauncher • Material You & Pixel 13"
        )

        return LauncherLayout(
            pageCount = 2,
            items = items,
            dockKeys = dockApps
        )
    }

    private fun encodeLayout(layout: LauncherLayout): String {
        val root = JSONObject()
        root.put("pageCount", layout.pageCount)

        val dockArray = JSONArray()
        layout.dockKeys.forEach { dockArray.put(it) }
        root.put("dockKeys", dockArray)

        val recentArray = JSONArray()
        layout.recentAppKeys.forEach { recentArray.put(it) }
        root.put("recentAppKeys", recentArray)

        val countsObj = JSONObject()
        layout.appLaunchCounts.forEach { (k, v) -> countsObj.put(k, v) }
        root.put("appLaunchCounts", countsObj)

        val itemsArray = JSONArray()
        for (item in layout.items) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("page", item.page)
            obj.put("row", item.row)
            obj.put("col", item.col)
            when (item) {
                is HomeItem.AppShortcut -> {
                    obj.put("type", "app")
                    obj.put("componentKey", item.componentKey)
                }
                is HomeItem.FolderItem -> {
                    obj.put("type", "folder")
                    obj.put("title", item.title)
                    val arr = JSONArray()
                    item.appKeys.forEach { arr.put(it) }
                    obj.put("appKeys", arr)
                }
                is HomeItem.BuiltInWidget -> {
                    obj.put("type", "widget")
                    obj.put("spanX", item.spanX)
                    obj.put("spanY", item.spanY)
                    obj.put("widgetType", item.widgetType.name)
                    obj.put("noteText", item.noteText)
                }
            }
            itemsArray.put(obj)
        }
        root.put("items", itemsArray)
        return root.toString(2)
    }

    private fun decodeLayout(raw: String): LauncherLayout {
        val root = JSONObject(raw)
        val pageCount = root.optInt("pageCount", 2).coerceAtLeast(1)

        val dockKeys = mutableListOf<String>()
        val dockArr = root.optJSONArray("dockKeys")
        if (dockArr != null) {
            for (i in 0 until dockArr.length()) {
                dockArr.optString(i).takeIf { it.isNotBlank() }?.let { dockKeys += it }
            }
        }

        val recentKeys = mutableListOf<String>()
        val recentArr = root.optJSONArray("recentAppKeys")
        if (recentArr != null) {
            for (i in 0 until recentArr.length()) {
                recentArr.optString(i).takeIf { it.isNotBlank() }?.let { recentKeys += it }
            }
        }

        val launchCounts = mutableMapOf<String, Int>()
        val countsObj = root.optJSONObject("appLaunchCounts")
        if (countsObj != null) {
            countsObj.keys().forEach { key ->
                launchCounts[key] = countsObj.optInt(key, 0)
            }
        }

        val items = mutableListOf<HomeItem>()
        val itemsArr = root.optJSONArray("items")
        if (itemsArr != null) {
            for (i in 0 until itemsArr.length()) {
                val obj = itemsArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val page = obj.optInt("page", 0)
                val row = obj.optInt("row", 0)
                val col = obj.optInt("col", 0)
                when (obj.optString("type")) {
                    "app" -> {
                        val key = obj.optString("componentKey")
                        if (key.isNotBlank()) {
                            items += HomeItem.AppShortcut(id, page, row, col, key)
                        }
                    }
                    "folder" -> {
                        val title = obj.optString("title", "Папка")
                        val fArr = obj.optJSONArray("appKeys")
                        val fKeys = mutableListOf<String>()
                        if (fArr != null) {
                            for (j in 0 until fArr.length()) {
                                fArr.optString(j).takeIf { it.isNotBlank() }?.let { fKeys += it }
                            }
                        }
                        items += HomeItem.FolderItem(id, page, row, col, title, fKeys)
                    }
                    "widget" -> {
                        val wType = runCatching {
                            BuiltInWidgetType.valueOf(obj.optString("widgetType"))
                        }.getOrNull() ?: continue
                        val spanX = obj.optInt("spanX", wType.defaultSpanX)
                        val spanY = obj.optInt("spanY", wType.defaultSpanY)
                        val note = obj.optString("noteText", "Быстрая заметка...")
                        items += HomeItem.BuiltInWidget(id, page, row, col, spanX, spanY, wType, note)
                    }
                }
            }
        }

        return LauncherLayout(
            pageCount = pageCount,
            items = items,
            dockKeys = dockKeys,
            appLaunchCounts = launchCounts,
            recentAppKeys = recentKeys
        )
    }

    private fun encodeStringMap(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun decodeStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, obj.optString(k)) }
            }
        }.getOrDefault(emptyMap())
    }
}
