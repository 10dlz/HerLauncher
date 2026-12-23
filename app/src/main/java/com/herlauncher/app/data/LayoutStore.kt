package com.herlauncher.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.herlauncher.app.model.AiProvider
import com.herlauncher.app.model.AiQwenPresets
import com.herlauncher.app.model.AiVoiceReplyMode
import com.herlauncher.app.model.AiVoiceStyle
import com.herlauncher.app.model.AppAnimationStyle
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.BuiltInWidgetType
import com.herlauncher.app.model.DoubleTapAction
import com.herlauncher.app.model.FolderPreviewStyle
import com.herlauncher.app.model.GlassDockSettings
import com.herlauncher.app.model.GlassStyle
import com.herlauncher.app.model.HomeHeaderStyle
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.IconShape
import com.herlauncher.app.model.IconThemeMode
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.MonetPresets
import com.herlauncher.app.model.PageTransitionStyle
import com.herlauncher.app.model.PaletteSource
import com.herlauncher.app.model.PaletteStyle
import com.herlauncher.app.model.SwipeDownAction
import com.herlauncher.app.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "her_launcher_prefs")

class LayoutStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DARK_START_HOUR = intPreferencesKey("dark_start_hour")
        val DARK_END_HOUR = intPreferencesKey("dark_end_hour")
        val PALETTE_SOURCE = stringPreferencesKey("palette_source")
        val PALETTE_STYLE = stringPreferencesKey("palette_style")
        val SEED_COLOR = intPreferencesKey("seed_color")
        val ICON_SHAPE = stringPreferencesKey("icon_shape")
        val ICON_THEME_MODE = stringPreferencesKey("icon_theme_mode")
        val ICON_SCALE = floatPreferencesKey("icon_scale")
        val ACTIVE_ICON_PACK = stringPreferencesKey("active_icon_pack")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val GRID_ROWS = intPreferencesKey("grid_rows")
        val DRAWER_COLUMNS = intPreferencesKey("drawer_columns")
        val HOME_MAIN_PAGE = intPreferencesKey("home_main_page")
        val LOCK_HOME_LAYOUT = booleanPreferencesKey("lock_home_layout")
        val SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        val SHOW_DRAWER_LABELS = booleanPreferencesKey("show_drawer_labels")
        val SHOW_AT_A_GLANCE = booleanPreferencesKey("show_at_a_glance")
        val HOME_HEADER_STYLE = stringPreferencesKey("home_header_style")
        val SHOW_WEATHER = booleanPreferencesKey("show_weather")
        val SHOW_MEDIA_IN_HEADER = booleanPreferencesKey("show_media_in_header")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val ENABLE_SMART_FEED = booleanPreferencesKey("enable_smart_feed")
        val SMART_FEED_MEDIA = booleanPreferencesKey("smart_feed_media")
        val SMART_FEED_CONTROLS = booleanPreferencesKey("smart_feed_controls")
        val SMART_FEED_NOTE = booleanPreferencesKey("smart_feed_note")
        val SHOW_SEARCH_IN_DOCK = booleanPreferencesKey("show_search_in_dock")
        val SHOW_SUGGESTED_DRAWER = booleanPreferencesKey("show_suggested_drawer")
        val SHOW_DRAWER_CATEGORIES = booleanPreferencesKey("show_drawer_categories")
        val HIDE_HIDDEN_TAB = booleanPreferencesKey("hide_hidden_tab")
        val LOCK_HIDDEN_BIOMETRICS = booleanPreferencesKey("lock_hidden_biometrics")
        val SEARCH_CONTACTS = booleanPreferencesKey("search_contacts")
        val SEARCH_SETTINGS = booleanPreferencesKey("search_settings")
        val ENTER_LAUNCHES_FIRST = booleanPreferencesKey("enter_launches_first")
        val HIDE_KB_SCROLL = booleanPreferencesKey("hide_kb_scroll")
        val SWIPE_DOWN_NOTIFS = booleanPreferencesKey("swipe_down_notifs")
        val SWIPE_DOWN_ACTION = stringPreferencesKey("swipe_down_action")
        val DOUBLE_TAP_LOCK = booleanPreferencesKey("double_tap_lock")
        val DOUBLE_TAP_ACTION = stringPreferencesKey("double_tap_action")
        val SHOW_NOTIF_DOTS = booleanPreferencesKey("show_notif_dots")
        val FOLDER_PREVIEW_STYLE = stringPreferencesKey("folder_preview_style")
        val APP_ANIM_STYLE = stringPreferencesKey("app_anim_style")
        val PAGE_TRANSITION_STYLE = stringPreferencesKey("page_transition_style")
        val ANIM_SPEED = floatPreferencesKey("anim_speed")
        val WALLPAPER_ZOOM_LAUNCH = booleanPreferencesKey("wallpaper_zoom_launch")
        val WALLPAPER_PARALLAX = floatPreferencesKey("wallpaper_parallax")
        val DIM_WALLPAPER_DARK = booleanPreferencesKey("dim_wallpaper_dark")
        val HIDE_STATUS_BAR = booleanPreferencesKey("hide_status_bar")
        val GLASS_WIDGETS = booleanPreferencesKey("glass_widgets")
        val GLASS_ENABLED = booleanPreferencesKey("glass_enabled")
        val GLASS_STYLE = stringPreferencesKey("glass_style")
        val GLASS_OPACITY = floatPreferencesKey("glass_opacity")
        val GLASS_BLUR = floatPreferencesKey("glass_blur")
        val GLASS_CORNER = floatPreferencesKey("glass_corner")
        val GLASS_BORDER_GLOW = booleanPreferencesKey("glass_border_glow")
        val GLASS_TINT = floatPreferencesKey("glass_tint")
        val GLASS_REFRACTION = floatPreferencesKey("glass_refraction")
        val GLASS_TWO_GLASS = booleanPreferencesKey("glass_two_glass")
        val GLASS_CHROMATIC = floatPreferencesKey("glass_chromatic")
        val HIDDEN_APPS = stringSetPreferencesKey("hidden_apps")
        val CUSTOM_LABELS_JSON = stringPreferencesKey("custom_labels_json")
        val CUSTOM_ICONS_JSON = stringPreferencesKey("custom_icons_json")
        val CUSTOM_SWIPE_UP_JSON = stringPreferencesKey("custom_swipe_up_json")
        val CUSTOM_WALLPAPER_PATH = stringPreferencesKey("custom_wallpaper_path")
        val USE_CUSTOM_WALLPAPER_BG = booleanPreferencesKey("use_custom_wallpaper_bg")
        val DEBUG_CHECKERBOARD = booleanPreferencesKey("debug_checkerboard")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_TRIAL_USED = intPreferencesKey("ai_trial_used")
        val AI_TRIAL_MAX = intPreferencesKey("ai_trial_max")
        val AI_TRIAL_RESETS_AT = longPreferencesKey("ai_trial_resets_at")
        val AI_CAT_MOOD_AUTO = booleanPreferencesKey("ai_cat_mood_auto")
        val AI_CAT_SOUND = booleanPreferencesKey("ai_cat_sound")
        val AI_SPEAK_REPLIES = booleanPreferencesKey("ai_speak_replies")
        val AI_VOICE_STYLE = stringPreferencesKey("ai_voice_style")
        val AI_VOICE_REPLY_MODE = stringPreferencesKey("ai_voice_reply_mode")
        val AI_VOICE_SPEED = floatPreferencesKey("ai_voice_speed")
        val AI_LIVE_VOICE_LOOP = booleanPreferencesKey("ai_live_voice_loop")
    }

    private val layoutFile = File(context.filesDir, "her_layout.json")
    private val saveMutex = Mutex()
    private val _layout = MutableStateFlow<LauncherLayout?>(null)
    val layout: StateFlow<LauncherLayout?> = _layout.asStateFlow()

    private fun decodeSettings(prefs: Preferences): LauncherSettings {
        val swipeAction = prefs[Keys.SWIPE_DOWN_ACTION]
            ?.let { runCatching { SwipeDownAction.valueOf(it) }.getOrNull() }
            ?: if (prefs[Keys.SWIPE_DOWN_NOTIFS] ?: true) SwipeDownAction.NOTIFICATIONS else SwipeDownAction.NONE
        val doubleTapAction = prefs[Keys.DOUBLE_TAP_ACTION]
            ?.let { runCatching { DoubleTapAction.valueOf(it) }.getOrNull() }
            ?: if (prefs[Keys.DOUBLE_TAP_LOCK] == true) DoubleTapAction.LOCK_SCREEN else DoubleTapAction.NONE

        return LauncherSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            darkScheduleStartHour = prefs[Keys.DARK_START_HOUR] ?: 21,
            darkScheduleEndHour = prefs[Keys.DARK_END_HOUR] ?: 7,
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
            drawerColumns = prefs[Keys.DRAWER_COLUMNS] ?: 4,
            homeMainPage = prefs[Keys.HOME_MAIN_PAGE] ?: 0,
            lockHomeLayout = prefs[Keys.LOCK_HOME_LAYOUT] ?: false,
            showHomeLabels = prefs[Keys.SHOW_HOME_LABELS] ?: true,
            showDrawerLabels = prefs[Keys.SHOW_DRAWER_LABELS] ?: true,
            showAtAGlance = prefs[Keys.SHOW_AT_A_GLANCE] ?: true,
            homeHeaderStyle = prefs[Keys.HOME_HEADER_STYLE]
                ?.let { runCatching { HomeHeaderStyle.valueOf(it) }.getOrNull() }
                ?: HomeHeaderStyle.EXPRESSIVE_CLOCK,
            showWeatherInAtAGlance = prefs[Keys.SHOW_WEATHER] ?: true,
            showMediaInHeader = prefs[Keys.SHOW_MEDIA_IN_HEADER] ?: true,
            weatherCity = prefs[Keys.WEATHER_CITY] ?: "",
            enableSmartFeedPage = prefs[Keys.ENABLE_SMART_FEED] ?: true,
            smartFeedShowMedia = prefs[Keys.SMART_FEED_MEDIA] ?: true,
            smartFeedShowControls = prefs[Keys.SMART_FEED_CONTROLS] ?: true,
            smartFeedShowNote = prefs[Keys.SMART_FEED_NOTE] ?: true,
            showSearchInDock = prefs[Keys.SHOW_SEARCH_IN_DOCK] ?: true,
            showSuggestedAppsInDrawer = prefs[Keys.SHOW_SUGGESTED_DRAWER] ?: true,
            showDrawerCategories = prefs[Keys.SHOW_DRAWER_CATEGORIES] ?: true,
            hideHiddenTabCompletely = prefs[Keys.HIDE_HIDDEN_TAB] ?: false,
            lockHiddenWithBiometrics = prefs[Keys.LOCK_HIDDEN_BIOMETRICS] ?: false,
            searchContactsEnabled = prefs[Keys.SEARCH_CONTACTS] ?: false,
            searchSettingsEnabled = prefs[Keys.SEARCH_SETTINGS] ?: true,
            enterLaunchesFirstResult = prefs[Keys.ENTER_LAUNCHES_FIRST] ?: true,
            hideKeyboardOnScroll = prefs[Keys.HIDE_KB_SCROLL] ?: true,
            swipeDownAction = swipeAction,
            doubleTapAction = doubleTapAction,
            showNotificationDots = prefs[Keys.SHOW_NOTIF_DOTS] ?: true,
            folderPreviewStyle = prefs[Keys.FOLDER_PREVIEW_STYLE]
                ?.let { runCatching { FolderPreviewStyle.valueOf(it) }.getOrNull() }
                ?: FolderPreviewStyle.GRID_2X2,
            appAnimationStyle = prefs[Keys.APP_ANIM_STYLE]
                ?.let { runCatching { AppAnimationStyle.valueOf(it) }.getOrNull() }
                ?: AppAnimationStyle.PIXEL_SPRING,
            pageTransitionStyle = prefs[Keys.PAGE_TRANSITION_STYLE]
                ?.let { runCatching { PageTransitionStyle.valueOf(it) }.getOrNull() }
                ?: PageTransitionStyle.DEPTH,
            animationSpeed = prefs[Keys.ANIM_SPEED] ?: 1.0f,
            wallpaperZoomOnLaunch = prefs[Keys.WALLPAPER_ZOOM_LAUNCH] ?: true,
            wallpaperParallax = prefs[Keys.WALLPAPER_PARALLAX] ?: 0.45f,
            dimWallpaperInDark = prefs[Keys.DIM_WALLPAPER_DARK] ?: true,
            hideStatusBar = prefs[Keys.HIDE_STATUS_BAR] ?: false,
            glassWidgets = prefs[Keys.GLASS_WIDGETS] ?: true,
            glassDock = GlassDockSettings(
                enabled = prefs[Keys.GLASS_ENABLED] ?: true,
                style = prefs[Keys.GLASS_STYLE]?.let { runCatching { GlassStyle.valueOf(it) }.getOrNull() }
                    ?: GlassStyle.LIQUID,
                opacity = prefs[Keys.GLASS_OPACITY] ?: 0.24f,
                blurRadiusDp = prefs[Keys.GLASS_BLUR] ?: 16f,
                cornerRadiusDp = prefs[Keys.GLASS_CORNER] ?: 30f,
                borderGlow = prefs[Keys.GLASS_BORDER_GLOW] ?: true,
                tintStrength = prefs[Keys.GLASS_TINT] ?: 0.16f,
                refractionStrength = prefs[Keys.GLASS_REFRACTION] ?: 0.85f,
                twoGlassEnabled = prefs[Keys.GLASS_TWO_GLASS] ?: true,
                chromaticDispersion = prefs[Keys.GLASS_CHROMATIC] ?: 0.85f
            ),
            hiddenAppKeys = prefs[Keys.HIDDEN_APPS] ?: emptySet(),
            customLabels = decodeStringMap(prefs[Keys.CUSTOM_LABELS_JSON]),
            customIconUriByKey = decodeStringMap(prefs[Keys.CUSTOM_ICONS_JSON]),
            customSwipeUpByKey = decodeStringMap(prefs[Keys.CUSTOM_SWIPE_UP_JSON]),
            customWallpaperPath = prefs[Keys.CUSTOM_WALLPAPER_PATH]?.takeIf { it.isNotBlank() },
            useCustomWallpaperBackground = prefs[Keys.USE_CUSTOM_WALLPAPER_BG] ?: false,
            debugCheckerboard = prefs[Keys.DEBUG_CHECKERBOARD] ?: false,
            aiEnabled = prefs[Keys.AI_ENABLED] ?: true,
            aiProvider = prefs[Keys.AI_PROVIDER]?.let { runCatching { AiProvider.valueOf(it) }.getOrNull() }
                ?: AiProvider.OPENROUTER,
            aiModel = prefs[Keys.AI_MODEL]?.takeIf { it.isNotBlank() } ?: AiQwenPresets.DEFAULT_MODEL_ID,
            aiApiKey = prefs[Keys.AI_API_KEY] ?: "",
            aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: "",
            aiTrialUsedCount = (prefs[Keys.AI_TRIAL_USED] ?: 0).coerceAtLeast(0),
            aiTrialMaxCount = (prefs[Keys.AI_TRIAL_MAX] ?: 150).coerceAtLeast(1),
            aiTrialResetsAtMs = prefs[Keys.AI_TRIAL_RESETS_AT] ?: 0L,
            aiCatMoodAuto = prefs[Keys.AI_CAT_MOOD_AUTO] ?: true,
            aiCatSoundEnabled = prefs[Keys.AI_CAT_SOUND] ?: true,
            aiSpeakReplies = prefs[Keys.AI_SPEAK_REPLIES] ?: false,
            aiVoiceStyle = prefs[Keys.AI_VOICE_STYLE]?.let { runCatching { AiVoiceStyle.valueOf(it) }.getOrNull() }
                ?: AiVoiceStyle.KORE,
            aiVoiceReplyMode = prefs[Keys.AI_VOICE_REPLY_MODE]?.let { runCatching { AiVoiceReplyMode.valueOf(it) }.getOrNull() }
                ?: if (prefs[Keys.AI_SPEAK_REPLIES] == true) AiVoiceReplyMode.ALWAYS else AiVoiceReplyMode.VOICE_ONLY,
            aiVoiceSpeed = (prefs[Keys.AI_VOICE_SPEED] ?: 1.0f).coerceIn(0.85f, 1.4f)
        )
    }

    val settingsFlow: Flow<LauncherSettings> = context.dataStore.data.map(::decodeSettings)

    suspend fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        context.dataStore.edit { prefs ->
            val current = decodeSettings(prefs)
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.DARK_START_HOUR] = updated.darkScheduleStartHour
            prefs[Keys.DARK_END_HOUR] = updated.darkScheduleEndHour
            prefs[Keys.PALETTE_SOURCE] = updated.paletteSource.name
            prefs[Keys.PALETTE_STYLE] = updated.paletteStyle.name
            prefs[Keys.SEED_COLOR] = updated.seedColorArgb
            prefs[Keys.ICON_SHAPE] = updated.iconShape.name
            prefs[Keys.ICON_THEME_MODE] = updated.iconThemeMode.name
            prefs[Keys.ICON_SCALE] = updated.iconScale
            prefs[Keys.ACTIVE_ICON_PACK] = updated.activeIconPackPackage.orEmpty()
            prefs[Keys.GRID_COLUMNS] = updated.gridColumns
            prefs[Keys.GRID_ROWS] = updated.gridRows
            prefs[Keys.DRAWER_COLUMNS] = updated.drawerColumns
            prefs[Keys.HOME_MAIN_PAGE] = updated.homeMainPage
            prefs[Keys.LOCK_HOME_LAYOUT] = updated.lockHomeLayout
            prefs[Keys.SHOW_HOME_LABELS] = updated.showHomeLabels
            prefs[Keys.SHOW_DRAWER_LABELS] = updated.showDrawerLabels
            prefs[Keys.SHOW_AT_A_GLANCE] = updated.showAtAGlance
            prefs[Keys.HOME_HEADER_STYLE] = updated.homeHeaderStyle.name
            prefs[Keys.SHOW_WEATHER] = updated.showWeatherInAtAGlance
            prefs[Keys.SHOW_MEDIA_IN_HEADER] = updated.showMediaInHeader
            prefs[Keys.WEATHER_CITY] = updated.weatherCity
            prefs[Keys.ENABLE_SMART_FEED] = updated.enableSmartFeedPage
            prefs[Keys.SMART_FEED_MEDIA] = updated.smartFeedShowMedia
            prefs[Keys.SMART_FEED_CONTROLS] = updated.smartFeedShowControls
            prefs[Keys.SMART_FEED_NOTE] = updated.smartFeedShowNote
            prefs[Keys.SHOW_SEARCH_IN_DOCK] = updated.showSearchInDock
            prefs[Keys.SHOW_SUGGESTED_DRAWER] = updated.showSuggestedAppsInDrawer
            prefs[Keys.SHOW_DRAWER_CATEGORIES] = updated.showDrawerCategories
            prefs[Keys.HIDE_HIDDEN_TAB] = updated.hideHiddenTabCompletely
            prefs[Keys.LOCK_HIDDEN_BIOMETRICS] = updated.lockHiddenWithBiometrics
            prefs[Keys.SEARCH_CONTACTS] = updated.searchContactsEnabled
            prefs[Keys.SEARCH_SETTINGS] = updated.searchSettingsEnabled
            prefs[Keys.ENTER_LAUNCHES_FIRST] = updated.enterLaunchesFirstResult
            prefs[Keys.HIDE_KB_SCROLL] = updated.hideKeyboardOnScroll
            prefs[Keys.SWIPE_DOWN_NOTIFS] = updated.swipeDownForNotifications
            prefs[Keys.SWIPE_DOWN_ACTION] = updated.swipeDownAction.name
            prefs[Keys.DOUBLE_TAP_LOCK] = updated.doubleTapToLock
            prefs[Keys.DOUBLE_TAP_ACTION] = updated.doubleTapAction.name
            prefs[Keys.SHOW_NOTIF_DOTS] = updated.showNotificationDots
            prefs[Keys.FOLDER_PREVIEW_STYLE] = updated.folderPreviewStyle.name
            prefs[Keys.APP_ANIM_STYLE] = updated.appAnimationStyle.name
            prefs[Keys.PAGE_TRANSITION_STYLE] = updated.pageTransitionStyle.name
            prefs[Keys.ANIM_SPEED] = updated.animationSpeed
            prefs[Keys.WALLPAPER_ZOOM_LAUNCH] = updated.wallpaperZoomOnLaunch
            prefs[Keys.WALLPAPER_PARALLAX] = updated.wallpaperParallax
            prefs[Keys.DIM_WALLPAPER_DARK] = updated.dimWallpaperInDark
            prefs[Keys.HIDE_STATUS_BAR] = updated.hideStatusBar
            prefs[Keys.GLASS_WIDGETS] = updated.glassWidgets
            prefs[Keys.GLASS_ENABLED] = updated.glassDock.enabled
            prefs[Keys.GLASS_STYLE] = updated.glassDock.style.name
            prefs[Keys.GLASS_OPACITY] = updated.glassDock.opacity
            prefs[Keys.GLASS_BLUR] = updated.glassDock.blurRadiusDp
            prefs[Keys.GLASS_CORNER] = updated.glassDock.cornerRadiusDp
            prefs[Keys.GLASS_BORDER_GLOW] = updated.glassDock.borderGlow
            prefs[Keys.GLASS_TINT] = updated.glassDock.tintStrength
            prefs[Keys.GLASS_REFRACTION] = updated.glassDock.refractionStrength
            prefs[Keys.GLASS_TWO_GLASS] = updated.glassDock.twoGlassEnabled
            prefs[Keys.GLASS_CHROMATIC] = updated.glassDock.chromaticDispersion
            prefs[Keys.HIDDEN_APPS] = updated.hiddenAppKeys
            prefs[Keys.CUSTOM_LABELS_JSON] = encodeStringMap(updated.customLabels)
            prefs[Keys.CUSTOM_ICONS_JSON] = encodeStringMap(updated.customIconUriByKey)
            prefs[Keys.CUSTOM_SWIPE_UP_JSON] = encodeStringMap(updated.customSwipeUpByKey)
            prefs[Keys.CUSTOM_WALLPAPER_PATH] = updated.customWallpaperPath.orEmpty()
            prefs[Keys.USE_CUSTOM_WALLPAPER_BG] = updated.useCustomWallpaperBackground
            prefs[Keys.DEBUG_CHECKERBOARD] = updated.debugCheckerboard
            prefs[Keys.AI_ENABLED] = updated.aiEnabled
            prefs[Keys.AI_PROVIDER] = updated.aiProvider.name
            prefs[Keys.AI_MODEL] = updated.aiModel.ifBlank { AiQwenPresets.DEFAULT_MODEL_ID }
            prefs[Keys.AI_API_KEY] = updated.aiApiKey
            prefs[Keys.AI_BASE_URL] = updated.aiBaseUrl
            prefs[Keys.AI_TRIAL_USED] = updated.aiTrialUsedCount.coerceAtLeast(0)
            prefs[Keys.AI_TRIAL_MAX] = updated.aiTrialMaxCount.coerceAtLeast(1)
            prefs[Keys.AI_TRIAL_RESETS_AT] = updated.aiTrialResetsAtMs
            prefs[Keys.AI_CAT_MOOD_AUTO] = updated.aiCatMoodAuto
            prefs[Keys.AI_CAT_SOUND] = updated.aiCatSoundEnabled
            prefs[Keys.AI_SPEAK_REPLIES] = updated.aiVoiceReplyMode == AiVoiceReplyMode.ALWAYS
            prefs[Keys.AI_VOICE_STYLE] = updated.aiVoiceStyle.name
            prefs[Keys.AI_VOICE_REPLY_MODE] = updated.aiVoiceReplyMode.name
            prefs[Keys.AI_VOICE_SPEED] = updated.aiVoiceSpeed.coerceIn(0.85f, 1.4f)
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

    suspend fun reloadLayoutFromDisk(): LauncherLayout? = withContext(Dispatchers.IO) {
        if (!layoutFile.exists()) return@withContext _layout.value
        val parsed = runCatching { decodeLayout(layoutFile.readText()) }.getOrNull() ?: return@withContext _layout.value
        _layout.value = parsed
        parsed
    }

    fun updateMemoryLayout(newLayout: LauncherLayout) {
        _layout.value = newLayout
    }

    suspend fun flushLayoutToDisk() = withContext(Dispatchers.IO + NonCancellable) {
        saveMutex.withLock {
            val snapshot = _layout.value ?: return@withLock
            saveLayoutInternal(snapshot)
        }
    }

    suspend fun saveLayout(newLayout: LauncherLayout) {
        _layout.value = newLayout
        withContext(Dispatchers.IO + NonCancellable) {
            saveMutex.withLock {
                saveLayoutInternal(_layout.value ?: newLayout)
            }
        }
    }

    suspend fun resetLayout(availableApps: List<AppInfo>): LauncherLayout = withContext(Dispatchers.IO) {
        val fresh = createDefaultPixelLayout(availableApps)
        _layout.value = fresh
        saveLayoutInternal(fresh)
        fresh
    }

    suspend fun appendPinnedShortcut(
        packageName: String,
        shortcutId: String,
        label: String,
        iconPath: String?,
        cols: Int,
        rows: Int
    ) = withContext(Dispatchers.IO) {
        val base = (if (layoutFile.exists()) runCatching { decodeLayout(layoutFile.readText()) }.getOrNull() else null)
            ?: _layout.value
            ?: LauncherLayout()

        var targetPage = base.pageCount
        var targetRow = 0
        var targetCol = 0
        outer@ for (p in 0 until base.pageCount) {
            val pageItems = base.items.filter { it.page == p }
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val occupied = pageItems.any { r in it.row until (it.row + it.spanY) && c in it.col until (it.col + it.spanX) }
                    if (!occupied) {
                        targetPage = p
                        targetRow = r
                        targetCol = c
                        break@outer
                    }
                }
            }
        }
        val item = HomeItem.PinnedShortcut(
            id = UUID.randomUUID().toString(),
            page = targetPage,
            row = targetRow,
            col = targetCol,
            packageName = packageName,
            shortcutId = shortcutId,
            label = label,
            iconPath = iconPath
        )
        val updated = base.copy(
            pageCount = maxOf(base.pageCount, targetPage + 1),
            items = base.items + item
        )
        saveLayout(updated)
        externalReloadTick.value++
    }

    suspend fun exportFullBackupJson(): String = withContext(Dispatchers.IO) {
        val layoutObj = _layout.value?.let { JSONObject(encodeLayout(it)) } ?: JSONObject()
        val settings = settingsFlow.first()
        val root = JSONObject()
        root.put("herLauncherBackupVersion", 2)
        root.put("layout", layoutObj)
        root.put("settings", encodeSettingsJson(settings))
        root.toString(2)
    }

    fun exportLayoutJson(): String {
        val current = _layout.value ?: return "{}"
        return encodeLayout(current)
    }

    suspend fun importLayoutJson(rawJson: String): Boolean = withContext(Dispatchers.IO) {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return@withContext false
        if (root.has("layout") && root.optJSONObject("layout") != null) {
            val layoutObj = root.optJSONObject("layout") ?: return@withContext false
            val parsedLayout = runCatching { decodeLayout(layoutObj.toString()) }.getOrNull() ?: return@withContext false
            _layout.value = parsedLayout
            saveLayoutInternal(parsedLayout)
            root.optJSONObject("settings")?.let { settingsObj ->
                runCatching { applySettingsJson(settingsObj) }
            }
            return@withContext true
        }
        val parsed = runCatching { decodeLayout(rawJson) }.getOrNull() ?: return@withContext false
        _layout.value = parsed
        saveLayoutInternal(parsed)
        true
    }

    private fun encodeSettingsJson(s: LauncherSettings): JSONObject = JSONObject().apply {
        put("themeMode", s.themeMode.name)
        put("darkScheduleStartHour", s.darkScheduleStartHour)
        put("darkScheduleEndHour", s.darkScheduleEndHour)
        put("paletteSource", s.paletteSource.name)
        put("paletteStyle", s.paletteStyle.name)
        put("seedColorArgb", s.seedColorArgb)
        put("iconShape", s.iconShape.name)
        put("iconThemeMode", s.iconThemeMode.name)
        put("iconScale", s.iconScale.toDouble())
        put("gridColumns", s.gridColumns)
        put("gridRows", s.gridRows)
        put("drawerColumns", s.drawerColumns)
        put("homeMainPage", s.homeMainPage)
        put("lockHomeLayout", s.lockHomeLayout)
        put("showHomeLabels", s.showHomeLabels)
        put("showDrawerLabels", s.showDrawerLabels)
        put("showAtAGlance", s.showAtAGlance)
        put("homeHeaderStyle", s.homeHeaderStyle.name)
        put("showWeatherInAtAGlance", s.showWeatherInAtAGlance)
        put("showMediaInHeader", s.showMediaInHeader)
        put("weatherCity", s.weatherCity)
        put("enableSmartFeedPage", s.enableSmartFeedPage)
        put("smartFeedShowMedia", s.smartFeedShowMedia)
        put("smartFeedShowControls", s.smartFeedShowControls)
        put("smartFeedShowNote", s.smartFeedShowNote)
        put("showSearchInDock", s.showSearchInDock)
        put("showSuggestedAppsInDrawer", s.showSuggestedAppsInDrawer)
        put("showDrawerCategories", s.showDrawerCategories)
        put("swipeDownAction", s.swipeDownAction.name)
        put("doubleTapAction", s.doubleTapAction.name)
        put("doubleTapToLock", s.doubleTapToLock)
        put("showNotificationDots", s.showNotificationDots)
        put("folderPreviewStyle", s.folderPreviewStyle.name)
        put("appAnimationStyle", s.appAnimationStyle.name)
        put("pageTransitionStyle", s.pageTransitionStyle.name)
        put("animationSpeed", s.animationSpeed.toDouble())
        put("wallpaperZoomOnLaunch", s.wallpaperZoomOnLaunch)
        put("wallpaperParallax", s.wallpaperParallax.toDouble())
        put("dimWallpaperInDark", s.dimWallpaperInDark)
        put("hideStatusBar", s.hideStatusBar)
        put("glassWidgets", s.glassWidgets)
        put("debugCheckerboard", s.debugCheckerboard)
        put("aiEnabled", s.aiEnabled)
        put("aiProvider", s.aiProvider.name)
        put("aiModel", s.aiModel)
        put("aiBaseUrl", s.aiBaseUrl)
        put("aiCatMoodAuto", s.aiCatMoodAuto)
        put("aiCatSoundEnabled", s.aiCatSoundEnabled)
        put("aiSpeakReplies", s.aiSpeakReplies)
        put("glassDock", JSONObject().apply {
            put("enabled", s.glassDock.enabled)
            put("style", s.glassDock.style.name)
            put("opacity", s.glassDock.opacity.toDouble())
            put("blurRadiusDp", s.glassDock.blurRadiusDp.toDouble())
            put("cornerRadiusDp", s.glassDock.cornerRadiusDp.toDouble())
            put("borderGlow", s.glassDock.borderGlow)
            put("tintStrength", s.glassDock.tintStrength.toDouble())
            put("refractionStrength", s.glassDock.refractionStrength.toDouble())
            put("twoGlassEnabled", s.glassDock.twoGlassEnabled)
            put("chromaticDispersion", s.glassDock.chromaticDispersion.toDouble())
        })
    }

    private suspend fun applySettingsJson(obj: JSONObject) {
        updateSettings { cur ->
            val g = obj.optJSONObject("glassDock")
            cur.copy(
                themeMode = runCatching { ThemeMode.valueOf(obj.optString("themeMode")) }.getOrDefault(cur.themeMode),
                darkScheduleStartHour = obj.optInt("darkScheduleStartHour", cur.darkScheduleStartHour),
                darkScheduleEndHour = obj.optInt("darkScheduleEndHour", cur.darkScheduleEndHour),
                paletteSource = runCatching { PaletteSource.valueOf(obj.optString("paletteSource")) }.getOrDefault(cur.paletteSource),
                paletteStyle = runCatching { PaletteStyle.valueOf(obj.optString("paletteStyle")) }.getOrDefault(cur.paletteStyle),
                seedColorArgb = obj.optInt("seedColorArgb", cur.seedColorArgb),
                iconShape = runCatching { IconShape.valueOf(obj.optString("iconShape")) }.getOrDefault(cur.iconShape),
                iconThemeMode = runCatching { IconThemeMode.valueOf(obj.optString("iconThemeMode")) }.getOrDefault(cur.iconThemeMode),
                iconScale = obj.optDouble("iconScale", cur.iconScale.toDouble()).toFloat(),
                gridColumns = obj.optInt("gridColumns", cur.gridColumns),
                gridRows = obj.optInt("gridRows", cur.gridRows),
                drawerColumns = obj.optInt("drawerColumns", cur.drawerColumns),
                homeMainPage = obj.optInt("homeMainPage", cur.homeMainPage),
                lockHomeLayout = obj.optBoolean("lockHomeLayout", cur.lockHomeLayout),
                showHomeLabels = obj.optBoolean("showHomeLabels", cur.showHomeLabels),
                showDrawerLabels = obj.optBoolean("showDrawerLabels", cur.showDrawerLabels),
                showAtAGlance = obj.optBoolean("showAtAGlance", cur.showAtAGlance),
                homeHeaderStyle = runCatching { HomeHeaderStyle.valueOf(obj.optString("homeHeaderStyle")) }.getOrDefault(cur.homeHeaderStyle),
                showWeatherInAtAGlance = obj.optBoolean("showWeatherInAtAGlance", cur.showWeatherInAtAGlance),
                showMediaInHeader = obj.optBoolean("showMediaInHeader", cur.showMediaInHeader),
                weatherCity = obj.optString("weatherCity", cur.weatherCity),
                enableSmartFeedPage = obj.optBoolean("enableSmartFeedPage", cur.enableSmartFeedPage),
                smartFeedShowMedia = obj.optBoolean("smartFeedShowMedia", cur.smartFeedShowMedia),
                smartFeedShowControls = obj.optBoolean("smartFeedShowControls", cur.smartFeedShowControls),
                smartFeedShowNote = obj.optBoolean("smartFeedShowNote", cur.smartFeedShowNote),
                showSearchInDock = obj.optBoolean("showSearchInDock", cur.showSearchInDock),
                showSuggestedAppsInDrawer = obj.optBoolean("showSuggestedAppsInDrawer", cur.showSuggestedAppsInDrawer),
                showDrawerCategories = obj.optBoolean("showDrawerCategories", cur.showDrawerCategories),
                swipeDownAction = runCatching { SwipeDownAction.valueOf(obj.optString("swipeDownAction")) }.getOrDefault(cur.swipeDownAction),
                doubleTapAction = runCatching { DoubleTapAction.valueOf(obj.optString("doubleTapAction")) }
                    .getOrElse {
                        if (obj.has("doubleTapToLock")) {
                            if (obj.optBoolean("doubleTapToLock", false)) DoubleTapAction.LOCK_SCREEN else DoubleTapAction.NONE
                        } else cur.doubleTapAction
                    },
                showNotificationDots = obj.optBoolean("showNotificationDots", cur.showNotificationDots),
                folderPreviewStyle = runCatching { FolderPreviewStyle.valueOf(obj.optString("folderPreviewStyle")) }.getOrDefault(cur.folderPreviewStyle),
                appAnimationStyle = runCatching { AppAnimationStyle.valueOf(obj.optString("appAnimationStyle")) }.getOrDefault(cur.appAnimationStyle),
                pageTransitionStyle = runCatching { PageTransitionStyle.valueOf(obj.optString("pageTransitionStyle")) }.getOrDefault(cur.pageTransitionStyle),
                animationSpeed = obj.optDouble("animationSpeed", cur.animationSpeed.toDouble()).toFloat(),
                wallpaperZoomOnLaunch = obj.optBoolean("wallpaperZoomOnLaunch", cur.wallpaperZoomOnLaunch),
                wallpaperParallax = obj.optDouble("wallpaperParallax", cur.wallpaperParallax.toDouble()).toFloat(),
                dimWallpaperInDark = obj.optBoolean("dimWallpaperInDark", cur.dimWallpaperInDark),
                hideStatusBar = obj.optBoolean("hideStatusBar", cur.hideStatusBar),
                glassWidgets = obj.optBoolean("glassWidgets", cur.glassWidgets),
                debugCheckerboard = obj.optBoolean("debugCheckerboard", cur.debugCheckerboard),
                aiEnabled = obj.optBoolean("aiEnabled", cur.aiEnabled),
                aiProvider = runCatching { AiProvider.valueOf(obj.optString("aiProvider")) }.getOrDefault(cur.aiProvider),
                aiModel = obj.optString("aiModel").takeIf { it.isNotBlank() } ?: cur.aiModel,
                aiBaseUrl = obj.optString("aiBaseUrl", cur.aiBaseUrl),
                aiCatMoodAuto = obj.optBoolean("aiCatMoodAuto", cur.aiCatMoodAuto),
                aiCatSoundEnabled = obj.optBoolean("aiCatSoundEnabled", cur.aiCatSoundEnabled),
                aiSpeakReplies = obj.optBoolean("aiSpeakReplies", cur.aiSpeakReplies),
                glassDock = if (g != null) cur.glassDock.copy(
                    enabled = g.optBoolean("enabled", cur.glassDock.enabled),
                    style = runCatching { GlassStyle.valueOf(g.optString("style")) }.getOrDefault(cur.glassDock.style),
                    opacity = g.optDouble("opacity", cur.glassDock.opacity.toDouble()).toFloat(),
                    blurRadiusDp = g.optDouble("blurRadiusDp", cur.glassDock.blurRadiusDp.toDouble()).toFloat(),
                    cornerRadiusDp = g.optDouble("cornerRadiusDp", cur.glassDock.cornerRadiusDp.toDouble()).toFloat(),
                    borderGlow = g.optBoolean("borderGlow", cur.glassDock.borderGlow),
                    tintStrength = g.optDouble("tintStrength", cur.glassDock.tintStrength.toDouble()).toFloat(),
                    refractionStrength = g.optDouble("refractionStrength", cur.glassDock.refractionStrength.toDouble()).toFloat(),
                    twoGlassEnabled = g.optBoolean("twoGlassEnabled", cur.glassDock.twoGlassEnabled),
                    chromaticDispersion = g.optDouble("chromaticDispersion", cur.glassDock.chromaticDispersion.toDouble()).toFloat()
                ) else cur.glassDock
            )
        }
    }

    private fun saveLayoutInternal(layout: LauncherLayout) {
        runCatching {
            val bytes = encodeLayout(layout).toByteArray(Charsets.UTF_8)
            context.filesDir.mkdirs()
            val tmp = File(context.filesDir, "her_layout.tmp")
            FileOutputStream(tmp).use { fos ->
                fos.write(bytes)
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            if (!tmp.renameTo(layoutFile)) {
                FileOutputStream(layoutFile).use { fos ->
                    fos.write(bytes)
                    fos.flush()
                    runCatching { fos.fd.sync() }
                }
                tmp.delete()
            }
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

        var cursor = 0
        for (col in 0..3) {
            if (col == 3) {
                val folderKeys = apps.filter { it.key !in used }.take(4).map { it.key }
                if (folderKeys.isNotEmpty()) {
                    used.addAll(folderKeys)
                    items += HomeItem.FolderItem(
                        id = UUID.randomUUID().toString(),
                        page = 0,
                        row = 4,
                        col = col,
                        title = "Приложения",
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
                        row = 4,
                        col = col,
                        componentKey = app.key
                    )
                }
            }
        }

        items += HomeItem.BuiltInWidget(
            id = UUID.randomUUID().toString(),
            page = 1,
            row = 0,
            col = 0,
            spanX = 2,
            spanY = 2,
            widgetType = BuiltInWidgetType.CLOCK_ANALOG
        )
        items += HomeItem.BuiltInWidget(
            id = UUID.randomUUID().toString(),
            page = 1,
            row = 0,
            col = 2,
            spanX = 2,
            spanY = 2,
            widgetType = BuiltInWidgetType.CALENDAR_COMPACT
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
        root.put("smartFeedNote", layout.smartFeedNote)

        val dockArray = JSONArray()
        layout.dockKeys.forEach { dockArray.put(it) }
        root.put("dockKeys", dockArray)

        val dockFoldersObj = JSONObject()
        layout.dockFolders.forEach { (key, folder) ->
            val fObj = JSONObject()
            fObj.put("id", folder.id)
            fObj.put("title", folder.title)
            val arr = JSONArray()
            folder.appKeys.forEach { arr.put(it) }
            fObj.put("appKeys", arr)
            dockFoldersObj.put(key, fObj)
        }
        root.put("dockFolders", dockFoldersObj)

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
                is HomeItem.PinnedShortcut -> {
                    obj.put("type", "pinned_shortcut")
                    obj.put("packageName", item.packageName)
                    obj.put("shortcutId", item.shortcutId)
                    obj.put("label", item.label)
                    obj.put("iconPath", item.iconPath.orEmpty())
                }
                is HomeItem.FolderItem -> {
                    obj.put("type", "folder")
                    obj.put("title", item.title)
                    obj.put("isLarge", item.isLarge)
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
                is HomeItem.SystemWidget -> {
                    obj.put("type", "system_widget")
                    obj.put("spanX", item.spanX)
                    obj.put("spanY", item.spanY)
                    obj.put("appWidgetId", item.appWidgetId)
                    obj.put("providerClass", item.providerClass)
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
        val smartFeedNote = root.optString("smartFeedNote", "")

        val dockKeys = mutableListOf<String>()
        val dockArr = root.optJSONArray("dockKeys")
        if (dockArr != null) {
            for (i in 0 until dockArr.length()) {
                dockArr.optString(i).takeIf { it.isNotBlank() }?.let { dockKeys += it }
            }
        }

        val dockFolders = mutableMapOf<String, HomeItem.FolderItem>()
        val dockFoldersObj = root.optJSONObject("dockFolders")
        if (dockFoldersObj != null) {
            dockFoldersObj.keys().forEach { key ->
                val fObj = dockFoldersObj.optJSONObject(key) ?: return@forEach
                val id = fObj.optString("id").ifBlank { LauncherLayout.extractDockFolderId(key) }
                val title = fObj.optString("title", "Папка")
                val fArr = fObj.optJSONArray("appKeys")
                val fKeys = mutableListOf<String>()
                if (fArr != null) {
                    for (j in 0 until fArr.length()) {
                        fArr.optString(j).takeIf { it.isNotBlank() }?.let { fKeys += it }
                    }
                }
                if (fKeys.isNotEmpty()) {
                    dockFolders[key] = HomeItem.FolderItem(id, 0, 0, 0, title, fKeys)
                }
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
                    "pinned_shortcut" -> {
                        val pkg = obj.optString("packageName")
                        val scId = obj.optString("shortcutId")
                        val label = obj.optString("label", scId)
                        val iconPath = obj.optString("iconPath").takeIf { it.isNotBlank() }
                        if (pkg.isNotBlank() && scId.isNotBlank()) {
                            items += HomeItem.PinnedShortcut(id, page, row, col, pkg, scId, label, iconPath)
                        }
                    }
                    "folder" -> {
                        val title = obj.optString("title", "Папка")
                        val isLarge = obj.optBoolean("isLarge", false)
                        val fArr = obj.optJSONArray("appKeys")
                        val fKeys = mutableListOf<String>()
                        if (fArr != null) {
                            for (j in 0 until fArr.length()) {
                                fArr.optString(j).takeIf { it.isNotBlank() }?.let { fKeys += it }
                            }
                        }
                        items += HomeItem.FolderItem(id, page, row, col, title, fKeys, isLarge = isLarge)
                    }
                    "widget" -> {
                        val wType = runCatching {
                            BuiltInWidgetType.valueOf(obj.optString("widgetType"))
                        }.getOrNull() ?: continue
                        val spanX = obj.optInt("spanX", wType.defaultSpanX)
                        val spanY = obj.optInt("spanY", wType.defaultSpanY)
                        val note = obj.optString("noteText", "")
                        items += HomeItem.BuiltInWidget(id, page, row, col, spanX, spanY, wType, note)
                    }
                    "system_widget" -> {
                        val widgetId = obj.optInt("appWidgetId", -1)
                        if (widgetId > 0) {
                            val spanX = obj.optInt("spanX", 2).coerceAtLeast(1)
                            val spanY = obj.optInt("spanY", 2).coerceAtLeast(1)
                            val prov = obj.optString("providerClass", "")
                            items += HomeItem.SystemWidget(id, page, row, col, spanX, spanY, widgetId, prov)
                        }
                    }
                }
            }
        }

        return LauncherLayout(
            pageCount = pageCount,
            items = items,
            dockKeys = dockKeys,
            dockFolders = dockFolders,
            appLaunchCounts = launchCounts,
            recentAppKeys = recentKeys,
            smartFeedNote = smartFeedNote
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

    companion object {
        val externalReloadTick = MutableStateFlow(0)
    }
}
