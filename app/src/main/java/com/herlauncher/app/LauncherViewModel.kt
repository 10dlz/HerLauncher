package com.herlauncher.app

import android.app.Application
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import com.herlauncher.app.data.AiActionType
import com.herlauncher.app.data.AiAssistantRepository
import com.herlauncher.app.data.AiChatMessage
import com.herlauncher.app.data.AiCommandParser
import com.herlauncher.app.data.AiHistoryTurn
import com.herlauncher.app.data.AiParsedReply
import com.herlauncher.app.data.AppRepository
import com.herlauncher.app.data.DeviceHealthSnapshot
import com.herlauncher.app.data.DeviceToolsController
import com.herlauncher.app.data.HerStoreUpdateInfo
import com.herlauncher.app.data.IconPackRepository
import com.herlauncher.app.data.LayoutStore
import com.herlauncher.app.data.MediaControllerManager
import com.herlauncher.app.data.MediaPlaybackState
import com.herlauncher.app.data.SystemWidgetController
import com.herlauncher.app.data.SystemWidgetProviderEntry
import com.herlauncher.app.data.UpdateChecker
import com.herlauncher.app.data.WallpaperHelper
import com.herlauncher.app.data.WeatherRepository
import com.herlauncher.app.data.WeatherState
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AiProvider
import com.herlauncher.app.model.AiVoiceReplyMode
import com.herlauncher.app.model.AiVoiceStyle
import com.herlauncher.app.model.AppAnimationStyle
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.AppShortcutOption
import com.herlauncher.app.model.BuiltInWidgetType
import com.herlauncher.app.model.DoubleTapAction
import com.herlauncher.app.model.FolderPreviewStyle
import com.herlauncher.app.model.GlassDockSettings
import com.herlauncher.app.model.GlassStyle
import com.herlauncher.app.model.HomeHeaderStyle
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.IconPackInfo
import com.herlauncher.app.model.IconShape
import com.herlauncher.app.model.IconThemeMode
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.MonetPresets
import com.herlauncher.app.model.PageTransitionStyle
import com.herlauncher.app.model.PaletteSource
import com.herlauncher.app.model.PaletteStyle
import com.herlauncher.app.model.StylePreset
import com.herlauncher.app.model.SwipeDownAction
import com.herlauncher.app.model.ThemeMode
import com.herlauncher.app.service.AppNotificationBadge
import com.herlauncher.app.service.HerLockAccessibilityService
import com.herlauncher.app.service.HerNotificationListenerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

sealed interface UpdateCheckUiState {
    data object Idle : UpdateCheckUiState
    data object Checking : UpdateCheckUiState
    data class Ready(val info: HerStoreUpdateInfo) : UpdateCheckUiState
    data class Downloading(val info: HerStoreUpdateInfo, val progress: Float) : UpdateCheckUiState
    data class ReadyToInstall(val info: HerStoreUpdateInfo, val apkFile: File) : UpdateCheckUiState
    data class Error(val message: String) : UpdateCheckUiState
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    val appRepository = AppRepository(context)
    val iconPackRepository = IconPackRepository(context)
    val iconEngine = IconEngine(context, iconPackRepository)
    val systemWidgetController = SystemWidgetController(context)
    val mediaControllerManager = MediaControllerManager(context)
    val deviceToolsController = DeviceToolsController(context)
    private val layoutStore = LayoutStore(context)
    private val wallpaperHelper = WallpaperHelper(context)
    private val weatherRepository = WeatherRepository()
    private val updateChecker = UpdateChecker()
    private val aiRepository = AiAssistantRepository(context)

    val notificationBadges: StateFlow<Map<String, AppNotificationBadge>> = HerNotificationListenerService.badges
    val mediaState: StateFlow<MediaPlaybackState> = mediaControllerManager.state
    val torchEnabled: StateFlow<Boolean> = deviceToolsController.torchEnabled
    val torchAvailable: StateFlow<Boolean> = deviceToolsController.torchAvailable

    private val _deviceSnapshot = MutableStateFlow(DeviceHealthSnapshot())
    val deviceSnapshot: StateFlow<DeviceHealthSnapshot> = _deviceSnapshot.asStateFlow()

    private val _installedSystemWidgets = MutableStateFlow<List<SystemWidgetProviderEntry>>(emptyList())
    val installedSystemWidgets: StateFlow<List<SystemWidgetProviderEntry>> = _installedSystemWidgets.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateCheckUiState>(UpdateCheckUiState.Idle)
    val updateState: StateFlow<UpdateCheckUiState> = _updateState.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiIsThinking = MutableStateFlow(false)
    val aiIsThinking: StateFlow<Boolean> = _aiIsThinking.asStateFlow()

    private var aiRequestJob: Job? = null

    val appVersionName: String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.2.0"
    }.getOrDefault("1.2.0")

    val settings: StateFlow<LauncherSettings> = layoutStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, LauncherSettings())

    val allApps: StateFlow<List<AppInfo>> = appRepository.apps
    val appMap: StateFlow<Map<String, AppInfo>> = appRepository.appMap

    private val _layout = MutableStateFlow(LauncherLayout())
    val layout: StateFlow<LauncherLayout> = _layout.asStateFlow()

    private val _wallpaperSeeds = MutableStateFlow<List<Int>>(emptyList())
    val wallpaperSeeds: StateFlow<List<Int>> = _wallpaperSeeds.asStateFlow()

    private val _effectiveSeedArgb = MutableStateFlow(0xFF4C8BF5.toInt())
    val effectiveSeedArgb: StateFlow<Int> = _effectiveSeedArgb.asStateFlow()

    private val _wallpaperBackdropBitmap = MutableStateFlow<ImageBitmap?>(null)
    val wallpaperBackdropBitmap: StateFlow<ImageBitmap?> = _wallpaperBackdropBitmap.asStateFlow()

    private val _opticalBackdropBitmap = MutableStateFlow<ImageBitmap?>(null)
    val opticalBackdropBitmap: StateFlow<ImageBitmap?> = _opticalBackdropBitmap.asStateFlow()

    private val _previewBackdropBitmap = MutableStateFlow<ImageBitmap?>(null)
    val previewBackdropBitmap: StateFlow<ImageBitmap?> = _previewBackdropBitmap.asStateFlow()

    private val _blurredBackdropBitmap = MutableStateFlow<ImageBitmap?>(null)
    val blurredBackdropBitmap: StateFlow<ImageBitmap?> = _blurredBackdropBitmap.asStateFlow()

    private var cachedRawWallpaperBmp: Bitmap? = null
    private var lastLoadedWallpaperPath: String? = "__uninitialized__"
    private var lastBlurRadius: Float = -1f
    private var prewarmJob: Job? = null

    private val _iconPacks = MutableStateFlow<List<IconPackInfo>>(emptyList())
    val iconPacks: StateFlow<List<IconPackInfo>> = _iconPacks.asStateFlow()

    private val _weather = MutableStateFlow<WeatherState?>(null)
    val weather: StateFlow<WeatherState?> = _weather.asStateFlow()

    private val _isDefaultHome = MutableStateFlow(false)
    val isDefaultHome: StateFlow<Boolean> = _isDefaultHome.asStateFlow()

    val visibleDrawerApps: StateFlow<List<AppInfo>> = combine(allApps, settings) { apps, prefs ->
        apps.filter { it.key !in prefs.hiddenAppKeys }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            allApps.collect { apps ->
                if (apps.isNotEmpty()) {
                    val loaded = layoutStore.loadOrInitLayout(apps)
                    _layout.value = loaded
                }
            }
        }
        viewModelScope.launch {
            settings.collect { prefs ->
                refreshPaletteAndWallpaper(prefs)
                if (prefs.showWeatherInAtAGlance && prefs.weatherCity.isNotBlank()) {
                    refreshWeather(prefs.weatherCity)
                }
            }
        }
        viewModelScope.launch {
            LayoutStore.externalReloadTick.collect { tick ->
                if (tick > 0) {
                    layoutStore.reloadLayoutFromDisk()?.let { _layout.value = it }
                }
            }
        }
        mediaControllerManager.start()
        refreshDeviceSnapshot()
        refreshIconPacks()
        refreshDefaultHomeStatus()
        refreshAiTrialStatus()
    }

    fun refreshDeviceSnapshot() {
        viewModelScope.launch(Dispatchers.IO) {
            _deviceSnapshot.value = deviceToolsController.readDeviceSnapshot()
        }
        mediaControllerManager.refreshSessions()
    }

    fun refreshDefaultHomeStatus() {
        val isDefault = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_HOME) == true
        } else {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName == context.packageName
        }
        _isDefaultHome.value = isDefault
    }

    fun openDefaultHomeSelector(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                return rm.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return Intent(Settings.ACTION_HOME_SETTINGS)
    }

    fun refreshIconPacks() {
        viewModelScope.launch {
            _iconPacks.value = iconPackRepository.getInstalledIconPacks()
        }
    }

    fun refreshPaletteAndWallpaper(
        prefs: LauncherSettings = settings.value,
        forceWallpaperReload: Boolean = false
    ) {
        viewModelScope.launch {
            val systemExtracted = wallpaperHelper.getSystemWallpaperSeedColors()
            val hasStaticSystem = wallpaperHelper.hasStaticSystemWallpaper()
            val needsReload = forceWallpaperReload ||
                lastLoadedWallpaperPath != prefs.customWallpaperPath ||
                cachedRawWallpaperBmp == null

            if (needsReload) {
                var customBmp: Bitmap? = null
                if (prefs.customWallpaperPath != null) {
                    customBmp = wallpaperHelper.loadSavedCustomWallpaper(prefs.customWallpaperPath)
                }
                if (customBmp == null && hasStaticSystem) {
                    customBmp = wallpaperHelper.loadSystemWallpaperBitmapIfPermitted()
                }
                cachedRawWallpaperBmp = customBmp
                lastLoadedWallpaperPath = prefs.customWallpaperPath
                _wallpaperBackdropBitmap.value = customBmp?.asImageBitmap()
                lastBlurRadius = -1f
            }

            val rawBmp = cachedRawWallpaperBmp
            val imageSeeds = rawBmp?.let { wallpaperHelper.extractSeedsFromBitmap(it) }
            val candidates = ((imageSeeds?.candidateSeeds ?: emptyList()) + systemExtracted.candidateSeeds)
                .distinct()
                .take(6)
            _wallpaperSeeds.value = candidates

            // Pixel-crop AGSL bending works whenever we have a static wallpaper bitmap (either custom
            // photo picked in HerLauncher or readable Android static system wallpaper).
            val useOwnedBackdrop = rawBmp != null &&
                (prefs.useCustomWallpaperBackground || (hasStaticSystem && prefs.customWallpaperPath == null))
            _opticalBackdropBitmap.value = if (useOwnedBackdrop) _wallpaperBackdropBitmap.value else null

            if (useOwnedBackdrop && rawBmp != null) {
                if (lastBlurRadius != prefs.glassDock.blurRadiusDp || _blurredBackdropBitmap.value == null) {
                    lastBlurRadius = prefs.glassDock.blurRadiusDp
                    _blurredBackdropBitmap.value = wallpaperHelper
                        .createPreBlurredBackdrop(rawBmp, prefs.glassDock.blurRadiusDp)
                        .asImageBitmap()
                }
            } else {
                _blurredBackdropBitmap.value = null
            }

            // Settings Live Preview always has a rich backdrop (real wallpaper if permitted, else Monet silk)
            _previewBackdropBitmap.value = _wallpaperBackdropBitmap.value
                ?: wallpaperHelper.createAmbientSilkBackdrop(
                    seeds = candidates,
                    isDark = prefs.themeMode == ThemeMode.DARK
                ).asImageBitmap()

            _effectiveSeedArgb.value = when (prefs.paletteSource) {
                PaletteSource.WALLPAPER_SYSTEM -> systemExtracted.primarySeed
                PaletteSource.WALLPAPER_IMAGE -> imageSeeds?.primarySeed ?: systemExtracted.primarySeed
                PaletteSource.PRESET -> prefs.seedColorArgb
            }
        }
    }

    fun prewarmAppIcons(colorScheme: ColorScheme, isDark: Boolean) {
        val apps = allApps.value
        val prefs = settings.value
        if (apps.isEmpty()) return
        prewarmJob?.cancel()
        prewarmJob = viewModelScope.launch {
            iconEngine.prewarmIcons(
                apps = apps,
                iconShape = prefs.iconShape,
                iconThemeMode = prefs.iconThemeMode,
                activeIconPack = prefs.activeIconPackPackage,
                customIcons = prefs.customIconUriByKey,
                colorScheme = colorScheme,
                isDark = isDark
            )
        }
    }

    fun refreshWeather(city: String) {
        viewModelScope.launch {
            _weather.value = weatherRepository.fetchWeatherByCity(city)
        }
    }

    fun launchApp(app: AppInfo, hostView: View?, bounds: Rect?) {
        val launched = appRepository.launchApp(app, hostView, bounds, settings.value.appAnimationStyle)
        if (launched) {
            recordAppLaunch(app.key)
        }
    }

    fun refreshSystemWidgets() {
        viewModelScope.launch {
            val prefs = settings.value
            _installedSystemWidgets.value = withContext(Dispatchers.IO) {
                systemWidgetController.getInstalledWidgets(prefs.gridColumns, prefs.gridRows)
            }
        }
    }

    fun addSystemWidget(
        appWidgetId: Int,
        providerClass: String,
        spanX: Int,
        spanY: Int,
        targetPage: Int = 0
    ) {
        viewModelScope.launch {
            val current = _layout.value
            val prefs = settings.value
            val sx = spanX.coerceIn(1, prefs.gridColumns)
            val sy = spanY.coerceIn(1, prefs.gridRows)
            val free = findFreeRectOnPage(current, targetPage, prefs.gridColumns, prefs.gridRows, sx, sy)
            val page = if (free != null) targetPage else current.pageCount
            val (row, col) = free ?: (0 to 0)
            val widget = HomeItem.SystemWidget(
                id = UUID.randomUUID().toString(),
                page = page,
                row = row,
                col = col,
                spanX = sx,
                spanY = sy,
                appWidgetId = appWidgetId,
                providerClass = providerClass
            )
            val updated = current.copy(
                pageCount = maxOf(current.pageCount, page + 1),
                items = current.items + widget
            )
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun resizeWidget(itemId: String, newSpanX: Int, newSpanY: Int) {
        viewModelScope.launch {
            val current = _layout.value
            val prefs = settings.value
            val target = current.items.firstOrNull { it.id == itemId } ?: return@launch
            val sx = newSpanX.coerceIn(1, prefs.gridColumns)
            val sy = newSpanY.coerceIn(1, prefs.gridRows)
            val maxCol = (prefs.gridColumns - sx).coerceAtLeast(0)
            val maxRow = (prefs.gridRows - sy).coerceAtLeast(0)
            val col = target.col.coerceIn(0, maxCol)
            val row = target.row.coerceIn(0, maxRow)

            val updatedItems = current.items.map { item ->
                if (item.id != itemId) item
                else when (item) {
                    is HomeItem.BuiltInWidget -> item.copy(row = row, col = col, spanX = sx, spanY = sy)
                    is HomeItem.SystemWidget -> item.copy(row = row, col = col, spanX = sx, spanY = sy)
                    else -> item
                }
            }
            val updated = current.copy(items = updatedItems)
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun checkForUpdate() {
        viewModelScope.launch {
            _updateState.value = UpdateCheckUiState.Checking
            val res = updateChecker.checkForUpdate(appVersionName)
            _updateState.value = res.fold(
                onSuccess = { UpdateCheckUiState.Ready(it) },
                onFailure = { UpdateCheckUiState.Error("Не удалось подключиться к HerStore") }
            )
        }
    }

    fun downloadAndInstallUpdate(info: HerStoreUpdateInfo) {
        viewModelScope.launch {
            _updateState.value = UpdateCheckUiState.Downloading(info, 0f)
            val res = updateChecker.downloadAndVerifyApk(context, info) { progress ->
                _updateState.value = UpdateCheckUiState.Downloading(info, progress)
            }
            res.fold(
                onSuccess = { apkFile ->
                    _updateState.value = UpdateCheckUiState.ReadyToInstall(info, apkFile)
                    updateChecker.launchApkInstaller(context, apkFile)
                },
                onFailure = { err ->
                    _updateState.value = UpdateCheckUiState.Error(err.message ?: "Ошибка загрузки обновления")
                }
            )
        }
    }

    fun installDownloadedUpdate(apkFile: File) {
        updateChecker.launchApkInstaller(context, apkFile)
    }

    fun lockScreen(): Boolean = HerLockAccessibilityService.lockScreen()

    fun getAppShortcuts(app: AppInfo): List<AppShortcutOption> = appRepository.getAppShortcuts(app)

    fun launchShortcut(option: AppShortcutOption) {
        appRepository.launchShortcut(option)
    }

    fun launchPinnedShortcut(shortcut: HomeItem.PinnedShortcut, bounds: Rect?) {
        appRepository.launchPinnedShortcut(shortcut.packageName, shortcut.shortcutId, bounds)
    }

    fun updateSmartFeedNote(text: String) {
        viewModelScope.launch {
            val current = _layout.value
            val updated = current.copy(smartFeedNote = text)
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun openAppInfo(app: AppInfo) = appRepository.openAppInfo(app)

    fun requestUninstall(app: AppInfo) = appRepository.requestUninstall(app)

    fun getDisplayLabel(app: AppInfo): String {
        return settings.value.customLabels[app.key]?.takeIf { it.isNotBlank() } ?: app.label
    }

    private fun recordAppLaunch(key: String) {
        viewModelScope.launch {
            val current = _layout.value
            val counts = current.appLaunchCounts.toMutableMap()
            counts[key] = (counts[key] ?: 0) + 1
            val recents = (listOf(key) + current.recentAppKeys.filter { it != key }).take(8)
            val updated = current.copy(appLaunchCounts = counts, recentAppKeys = recents)
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun addAppToHome(app: AppInfo, targetPage: Int = 0) {
        viewModelScope.launch {
            val current = _layout.value
            val prefs = settings.value
            val slot = findFirstFreeSlot(current, targetPage, prefs.gridColumns, prefs.gridRows)
            val page = slot?.first ?: current.pageCount
            val row = slot?.second ?: 0
            val col = slot?.third ?: 0
            val newPageCount = maxOf(current.pageCount, page + 1)

            val newItem = HomeItem.AppShortcut(
                id = UUID.randomUUID().toString(),
                page = page,
                row = row,
                col = col,
                componentKey = app.key
            )
            val updated = current.copy(pageCount = newPageCount, items = current.items + newItem)
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun addBuiltInWidget(type: BuiltInWidgetType, targetPage: Int = 0) {
        viewModelScope.launch {
            val current = _layout.value
            val prefs = settings.value
            val spanX = type.defaultSpanX.coerceAtMost(prefs.gridColumns)
            val spanY = type.defaultSpanY.coerceAtMost(prefs.gridRows)

            val freeRowCol = findFreeRectOnPage(current, targetPage, prefs.gridColumns, prefs.gridRows, spanX, spanY)
            val page = if (freeRowCol != null) targetPage else current.pageCount
            val (row, col) = freeRowCol ?: (0 to 0)
            val newPageCount = maxOf(current.pageCount, page + 1)

            val widget = HomeItem.BuiltInWidget(
                id = UUID.randomUUID().toString(),
                page = page,
                row = row,
                col = col,
                spanX = spanX,
                spanY = spanY,
                widgetType = type
            )
            val updated = current.copy(pageCount = newPageCount, items = current.items + widget)
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun removeHomeItem(itemId: String) {
        viewModelScope.launch {
            val current = _layout.value
            val removed = current.items.firstOrNull { it.id == itemId }
            if (removed is HomeItem.SystemWidget) {
                systemWidgetController.deleteWidgetId(removed.appWidgetId)
            }
            val updated = current.copy(items = current.items.filterNot { it.id == itemId })
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun moveHomeItem(itemId: String, newPage: Int, newRow: Int, newCol: Int) {
        viewModelScope.launch {
            val current = _layout.value
            val prefs = settings.value
            val moving = current.items.firstOrNull { it.id == itemId } ?: return@launch
            val clampedRow = newRow.coerceIn(0, (prefs.gridRows - moving.spanY).coerceAtLeast(0))
            val clampedCol = newCol.coerceIn(0, (prefs.gridColumns - moving.spanX).coerceAtLeast(0))

            // Check if dropping a 1x1 app onto another 1x1 app or folder (any cell of 2x2 large folder) -> merge!
            if (moving is HomeItem.AppShortcut) {
                val target = current.items.firstOrNull {
                    it.id != itemId && it.page == newPage &&
                        clampedRow in it.row until (it.row + it.spanY) &&
                        clampedCol in it.col until (it.col + it.spanX)
                }
                if (target is HomeItem.AppShortcut) {
                    val folder = HomeItem.FolderItem(
                        id = UUID.randomUUID().toString(),
                        page = newPage,
                        row = clampedRow,
                        col = clampedCol,
                        title = "Папка",
                        appKeys = listOf(target.componentKey, moving.componentKey)
                    )
                    val remaining = current.items.filterNot { it.id == itemId || it.id == target.id }
                    val updated = current.copy(items = remaining + folder)
                    _layout.value = updated
                    layoutStore.saveLayout(updated)
                    return@launch
                } else if (target is HomeItem.FolderItem) {
                    val updatedFolder = target.copy(appKeys = (target.appKeys + moving.componentKey).distinct())
                    val remaining = current.items.filterNot { it.id == itemId }.map {
                        if (it.id == target.id) updatedFolder else it
                    }
                    val updated = current.copy(items = remaining)
                    _layout.value = updated
                    layoutStore.saveLayout(updated)
                    return@launch
                }
            }

            if (moving.spanX > 1 || moving.spanY > 1) {
                val overlapsOther = current.items.any { other ->
                    other.id != itemId && other.page == newPage &&
                        clampedRow < other.row + other.spanY &&
                        clampedRow + moving.spanY > other.row &&
                        clampedCol < other.col + other.spanX &&
                        clampedCol + moving.spanX > other.col
                }
                val (destRow, destCol) = if (!overlapsOther) {
                    clampedRow to clampedCol
                } else {
                    val layoutWithoutMoving = current.copy(items = current.items.filterNot { it.id == itemId })
                    findFreeRectOnPage(
                        layoutWithoutMoving,
                        newPage,
                        prefs.gridColumns,
                        prefs.gridRows,
                        moving.spanX,
                        moving.spanY
                    ) ?: return@launch
                }
                val updatedItems = current.items.map { item ->
                    if (item.id == itemId) relocateItem(item, newPage, destRow, destCol) else item
                }
                val updated = current.copy(
                    pageCount = maxOf(current.pageCount, newPage + 1),
                    items = updatedItems
                )
                _layout.value = updated
                layoutStore.saveLayout(updated)
                return@launch
            }

            // If target cell is occupied by a single item, swap positions cleanly
            val occupant = current.items.firstOrNull {
                it.id != itemId && it.page == newPage &&
                    clampedRow in it.row until (it.row + it.spanY) &&
                    clampedCol in it.col until (it.col + it.spanX)
            }
            if (occupant != null && (occupant.spanX > 1 || occupant.spanY > 1)) {
                val free = findFreeRectOnPage(current, newPage, prefs.gridColumns, prefs.gridRows, 1, 1)
                    ?: return@launch
                val updatedItems = current.items.map { item ->
                    if (item.id == itemId) relocateItem(item, newPage, free.first, free.second) else item
                }
                val updated = current.copy(
                    pageCount = maxOf(current.pageCount, newPage + 1),
                    items = updatedItems
                )
                _layout.value = updated
                layoutStore.saveLayout(updated)
                return@launch
            }

            val updatedItems = current.items.map { item ->
                when (item.id) {
                    itemId -> relocateItem(item, newPage, clampedRow, clampedCol)
                    occupant?.id -> if (occupant.spanX == 1 && occupant.spanY == 1 && moving.spanX == 1 && moving.spanY == 1) {
                        relocateItem(item, moving.page, moving.row, moving.col)
                    } else {
                        item
                    }
                    else -> item
                }
            }
            val updated = current.copy(
                pageCount = maxOf(current.pageCount, newPage + 1),
                items = updatedItems
            )
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    private fun relocateItem(item: HomeItem, page: Int, row: Int, col: Int): HomeItem = when (item) {
        is HomeItem.AppShortcut -> item.copy(page = page, row = row, col = col)
        is HomeItem.PinnedShortcut -> item.copy(page = page, row = row, col = col)
        is HomeItem.FolderItem -> item.copy(page = page, row = row, col = col)
        is HomeItem.BuiltInWidget -> item.copy(page = page, row = row, col = col)
        is HomeItem.SystemWidget -> item.copy(page = page, row = row, col = col)
    }

    fun renameFolder(folderId: String, newTitle: String) {
        viewModelScope.launch {
            val current = _layout.value
            val safeTitle = newTitle.ifBlank { "Папка" }
            val dockKey = LauncherLayout.dockFolderKey(folderId)
            val updatedDockFolders = if (current.dockFolders.containsKey(dockKey)) {
                current.dockFolders.toMutableMap().apply {
                    this[dockKey]?.let { this[dockKey] = it.copy(title = safeTitle) }
                }
            } else current.dockFolders

            val updated = current.copy(
                items = current.items.map {
                    if (it is HomeItem.FolderItem && it.id == folderId) it.copy(title = safeTitle) else it
                },
                dockFolders = updatedDockFolders
            )
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun toggleFolderLarge(folderId: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val current = _layout.value
            val prefs = settings.value
            val target = current.items.firstOrNull { it.id == folderId } as? HomeItem.FolderItem
            if (target == null) {
                onResult(false)
                return@launch
            }
            if (target.isLarge) {
                val updated = current.copy(
                    items = current.items.map {
                        if (it is HomeItem.FolderItem && it.id == folderId) it.copy(isLarge = false) else it
                    }
                )
                _layout.value = updated
                layoutStore.saveLayout(updated)
                onResult(true)
                return@launch
            }
            if (prefs.gridColumns < 2 || prefs.gridRows < 2) {
                onResult(false)
                return@launch
            }
            val tryRow = target.row.coerceIn(0, prefs.gridRows - 2)
            val tryCol = target.col.coerceIn(0, prefs.gridColumns - 2)
            val othersOnPage = current.items.filter { it.page == target.page && it.id != folderId }
            val fitsInPlace = othersOnPage.none { other ->
                tryRow < other.row + other.spanY &&
                    tryRow + 2 > other.row &&
                    tryCol < other.col + other.spanX &&
                    tryCol + 2 > other.col
            }
            val (destRow, destCol) = if (fitsInPlace) {
                tryRow to tryCol
            } else {
                val temp = current.copy(items = current.items.filterNot { it.id == folderId })
                findFreeRectOnPage(temp, target.page, prefs.gridColumns, prefs.gridRows, 2, 2)
                    ?: run {
                        onResult(false)
                        return@launch
                    }
            }
            val updated = current.copy(
                items = current.items.map {
                    if (it is HomeItem.FolderItem && it.id == folderId) {
                        it.copy(row = destRow, col = destCol, isLarge = true)
                    } else it
                }
            )
            _layout.value = updated
            layoutStore.saveLayout(updated)
            onResult(true)
        }
    }

    fun reorderFolderApp(folderId: String, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            val current = _layout.value
            fun reorderList(keys: List<String>): List<String> {
                if (fromIndex !in keys.indices || toIndex !in keys.indices || fromIndex == toIndex) return keys
                return keys.toMutableList().apply {
                    val moved = removeAt(fromIndex)
                    add(toIndex, moved)
                }
            }

            val dockKey = LauncherLayout.dockFolderKey(folderId)
            val updatedDockFolders = if (current.dockFolders.containsKey(dockKey)) {
                current.dockFolders.toMutableMap().apply {
                    this[dockKey]?.let { this[dockKey] = it.copy(appKeys = reorderList(it.appKeys)) }
                }
            } else current.dockFolders

            val updated = current.copy(
                items = current.items.map {
                    if (it is HomeItem.FolderItem && it.id == folderId) it.copy(appKeys = reorderList(it.appKeys)) else it
                },
                dockFolders = updatedDockFolders
            )
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun removeAppFromFolder(folderId: String, appKey: String) {
        viewModelScope.launch {
            val current = _layout.value
            val dockKey = LauncherLayout.dockFolderKey(folderId)
            if (current.dockFolders.containsKey(dockKey)) {
                val folder = current.dockFolders[dockKey] ?: return@launch
                val remaining = folder.appKeys.filterNot { it == appKey }
                val nextDockFolders = current.dockFolders.toMutableMap()
                val nextDockKeys = current.dockKeys.toMutableList()
                when {
                    remaining.isEmpty() -> {
                        nextDockFolders.remove(dockKey)
                        nextDockKeys.remove(dockKey)
                    }
                    remaining.size == 1 -> {
                        nextDockFolders.remove(dockKey)
                        val idx = nextDockKeys.indexOf(dockKey)
                        if (idx >= 0) nextDockKeys[idx] = remaining.first()
                    }
                    else -> {
                        nextDockFolders[dockKey] = folder.copy(appKeys = remaining)
                    }
                }
                val updated = current.copy(dockKeys = nextDockKeys, dockFolders = nextDockFolders)
                _layout.value = updated
                layoutStore.saveLayout(updated)
                return@launch
            }

            val newItems = mutableListOf<HomeItem>()
            for (item in current.items) {
                if (item is HomeItem.FolderItem && item.id == folderId) {
                    val remaining = item.appKeys.filterNot { it == appKey }
                    if (remaining.size == 1) {
                        newItems += HomeItem.AppShortcut(
                            id = UUID.randomUUID().toString(),
                            page = item.page,
                            row = item.row,
                            col = item.col,
                            componentKey = remaining.first()
                        )
                    } else if (remaining.isNotEmpty()) {
                        newItems += item.copy(appKeys = remaining)
                    }
                } else {
                    newItems += item
                }
            }
            val updated = current.copy(items = newItems)
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun addAppToFolder(folderId: String, appKey: String) {
        viewModelScope.launch {
            val current = _layout.value
            val dockKey = LauncherLayout.dockFolderKey(folderId)
            val updatedDockFolders = if (current.dockFolders.containsKey(dockKey)) {
                current.dockFolders.toMutableMap().apply {
                    this[dockKey]?.let { this[dockKey] = it.copy(appKeys = (it.appKeys + appKey).distinct()) }
                }
            } else current.dockFolders

            val updated = current.copy(
                items = current.items.map {
                    if (it is HomeItem.FolderItem && it.id == folderId) {
                        it.copy(appKeys = (it.appKeys + appKey).distinct())
                    } else it
                },
                dockFolders = updatedDockFolders
            )
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun updateQuickNote(widgetId: String, text: String) {
        viewModelScope.launch {
            val current = _layout.value
            val updated = current.copy(
                items = current.items.map {
                    if (it is HomeItem.BuiltInWidget && it.id == widgetId) it.copy(noteText = text) else it
                }
            )
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun dropDrawerAppOnHome(appKey: String, page: Int, row: Int, col: Int, mergeTargetId: String?, addToFolderId: String?) {
        viewModelScope.launch {
            val current = _layout.value
            val prefs = settings.value
            val clampedRow = row.coerceIn(0, (prefs.gridRows - 1).coerceAtLeast(0))
            val clampedCol = col.coerceIn(0, (prefs.gridColumns - 1).coerceAtLeast(0))

            if (addToFolderId != null) {
                val updatedItems = current.items.map { item ->
                    if (item is HomeItem.FolderItem && item.id == addToFolderId) {
                        item.copy(appKeys = (item.appKeys + appKey).distinct())
                    } else item
                }
                val updated = current.copy(items = updatedItems)
                _layout.value = updated
                layoutStore.saveLayout(updated)
                return@launch
            }

            if (mergeTargetId != null) {
                val target = current.items.firstOrNull { it.id == mergeTargetId } as? HomeItem.AppShortcut
                if (target != null && target.componentKey != appKey) {
                    val folder = HomeItem.FolderItem(
                        id = UUID.randomUUID().toString(),
                        page = target.page,
                        row = target.row,
                        col = target.col,
                        title = "Папка",
                        appKeys = listOf(target.componentKey, appKey)
                    )
                    val updated = current.copy(items = current.items.filterNot { it.id == target.id } + folder)
                    _layout.value = updated
                    layoutStore.saveLayout(updated)
                    return@launch
                }
            }

            // Find exact cell if free, otherwise nearest free slot on page
            val occupied = current.items.any {
                it.page == page &&
                    clampedRow in it.row until (it.row + it.spanY) &&
                    clampedCol in it.col until (it.col + it.spanX)
            }
            val (targetRow, targetCol) = if (!occupied) {
                clampedRow to clampedCol
            } else {
                findFreeRectOnPage(current, page, prefs.gridColumns, prefs.gridRows, 1, 1) ?: return@launch
            }

            val newItem = HomeItem.AppShortcut(
                id = UUID.randomUUID().toString(),
                page = page,
                row = targetRow,
                col = targetCol,
                componentKey = appKey
            )
            val updated = current.copy(
                pageCount = maxOf(current.pageCount, page + 1),
                items = current.items + newItem
            )
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun dropFolderAppOnHome(
        folderId: String,
        appKey: String,
        page: Int,
        row: Int,
        col: Int,
        mergeTargetId: String?,
        addToFolderId: String?
    ) {
        viewModelScope.launch {
            val current = _layout.value
            val prefs = settings.value
            val clampedRow = row.coerceIn(0, (prefs.gridRows - 1).coerceAtLeast(0))
            val clampedCol = col.coerceIn(0, (prefs.gridColumns - 1).coerceAtLeast(0))

            if (addToFolderId == folderId) return@launch

            val dockKey = LauncherLayout.dockFolderKey(folderId)
            var nextDockKeys = current.dockKeys
            var nextDockFolders = current.dockFolders
            val withoutFromFolder = if (current.dockFolders.containsKey(dockKey)) {
                val folder = current.dockFolders[dockKey]
                if (folder != null) {
                    val rem = folder.appKeys.filterNot { it == appKey }
                    val df = current.dockFolders.toMutableMap()
                    val dk = current.dockKeys.toMutableList()
                    when {
                        rem.isEmpty() -> {
                            df.remove(dockKey)
                            dk.remove(dockKey)
                        }
                        rem.size == 1 -> {
                            df.remove(dockKey)
                            val idx = dk.indexOf(dockKey)
                            if (idx >= 0) dk[idx] = rem.first()
                        }
                        else -> df[dockKey] = folder.copy(appKeys = rem)
                    }
                    nextDockKeys = dk
                    nextDockFolders = df
                }
                current.items.toMutableList()
            } else {
                mutableListOf<HomeItem>().apply {
                    for (item in current.items) {
                        if (item is HomeItem.FolderItem && item.id == folderId) {
                            val remaining = item.appKeys.filterNot { it == appKey }
                            if (remaining.size == 1) {
                                add(
                                    HomeItem.AppShortcut(
                                        id = UUID.randomUUID().toString(),
                                        page = item.page,
                                        row = item.row,
                                        col = item.col,
                                        componentKey = remaining.first()
                                    )
                                )
                            } else if (remaining.isNotEmpty()) {
                                add(item.copy(appKeys = remaining))
                            }
                        } else {
                            add(item)
                        }
                    }
                }
            }

            val temp = current.copy(items = withoutFromFolder, dockKeys = nextDockKeys, dockFolders = nextDockFolders)
            if (addToFolderId != null) {
                val updatedItems = withoutFromFolder.map { item ->
                    if (item is HomeItem.FolderItem && item.id == addToFolderId) {
                        item.copy(appKeys = (item.appKeys + appKey).distinct())
                    } else item
                }
                val updated = temp.copy(items = updatedItems)
                _layout.value = updated
                layoutStore.saveLayout(updated)
                return@launch
            }

            if (mergeTargetId != null) {
                val target = withoutFromFolder.firstOrNull { it.id == mergeTargetId } as? HomeItem.AppShortcut
                if (target != null) {
                    val folder = HomeItem.FolderItem(
                        id = UUID.randomUUID().toString(),
                        page = target.page,
                        row = target.row,
                        col = target.col,
                        title = "Папка",
                        appKeys = listOf(target.componentKey, appKey).distinct()
                    )
                    val updated = temp.copy(items = withoutFromFolder.filterNot { it.id == target.id } + folder)
                    _layout.value = updated
                    layoutStore.saveLayout(updated)
                    return@launch
                }
            }

            val occupied = withoutFromFolder.any {
                it.page == page &&
                    clampedRow in it.row until (it.row + it.spanY) &&
                    clampedCol in it.col until (it.col + it.spanX)
            }
            val (targetRow, targetCol) = if (!occupied) {
                clampedRow to clampedCol
            } else {
                findFreeRectOnPage(temp, page, prefs.gridColumns, prefs.gridRows, 1, 1) ?: return@launch
            }

            val newItem = HomeItem.AppShortcut(
                id = UUID.randomUUID().toString(),
                page = page,
                row = targetRow,
                col = targetCol,
                componentKey = appKey
            )
            val updated = temp.copy(
                pageCount = maxOf(temp.pageCount, page + 1),
                items = withoutFromFolder + newItem
            )
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun dropDockAppOnHome(
        dockIndex: Int,
        page: Int,
        row: Int,
        col: Int,
        mergeTargetId: String?,
        addToFolderId: String?
    ) {
        viewModelScope.launch {
            val current = _layout.value
            val appKey = current.dockKeys.getOrNull(dockIndex) ?: return@launch
            val prefs = settings.value
            val clampedRow = row.coerceIn(0, (prefs.gridRows - 1).coerceAtLeast(0))
            val clampedCol = col.coerceIn(0, (prefs.gridColumns - 1).coerceAtLeast(0))

            val nextDock = current.dockKeys.toMutableList().apply { removeAt(dockIndex) }
            val base = current.copy(dockKeys = nextDock)

            if (addToFolderId != null) {
                val updatedItems = base.items.map { item ->
                    if (item is HomeItem.FolderItem && item.id == addToFolderId) {
                        item.copy(appKeys = (item.appKeys + appKey).distinct())
                    } else item
                }
                val updated = base.copy(items = updatedItems)
                _layout.value = updated
                layoutStore.saveLayout(updated)
                return@launch
            }

            if (mergeTargetId != null) {
                val target = base.items.firstOrNull { it.id == mergeTargetId } as? HomeItem.AppShortcut
                if (target != null) {
                    val folder = HomeItem.FolderItem(
                        id = UUID.randomUUID().toString(),
                        page = target.page,
                        row = target.row,
                        col = target.col,
                        title = "Папка",
                        appKeys = listOf(target.componentKey, appKey).distinct()
                    )
                    val updated = base.copy(items = base.items.filterNot { it.id == target.id } + folder)
                    _layout.value = updated
                    layoutStore.saveLayout(updated)
                    return@launch
                }
            }

            val occupied = base.items.any {
                it.page == page &&
                    clampedRow in it.row until (it.row + it.spanY) &&
                    clampedCol in it.col until (it.col + it.spanX)
            }
            val (targetRow, targetCol) = if (!occupied) {
                clampedRow to clampedCol
            } else {
                findFreeRectOnPage(base, page, prefs.gridColumns, prefs.gridRows, 1, 1) ?: return@launch
            }
            val newItem = HomeItem.AppShortcut(
                id = UUID.randomUUID().toString(),
                page = page,
                row = targetRow,
                col = targetCol,
                componentKey = appKey
            )
            val updated = base.copy(
                pageCount = maxOf(base.pageCount, page + 1),
                items = base.items + newItem
            )
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun dropAppInDock(
        appKey: String,
        targetSlot: Int,
        fromHomeItemId: String? = null,
        fromDockIndex: Int? = null,
        fromFolderId: String? = null
    ) {
        viewModelScope.launch {
            val current = _layout.value
            val dock = current.dockKeys.toMutableList()
            var items = current.items

            if (fromDockIndex != null && fromDockIndex in dock.indices) {
                val moved = dock.removeAt(fromDockIndex)
                val dest = targetSlot.coerceIn(0, dock.size)
                dock.add(dest, moved)
            } else {
                val existingIdx = dock.indexOf(appKey)
                if (existingIdx >= 0) dock.removeAt(existingIdx)
                val dest = targetSlot.coerceIn(0, dock.size)
                if (dock.size >= 5) {
                    // Replace slot if dock full
                    val replaceIdx = targetSlot.coerceIn(0, dock.lastIndex)
                    dock[replaceIdx] = appKey
                } else {
                    dock.add(dest, appKey)
                }

                if (fromHomeItemId != null) {
                    items = items.filterNot { it.id == fromHomeItemId }
                } else if (fromFolderId != null) {
                    val nextItems = mutableListOf<HomeItem>()
                    for (item in items) {
                        if (item is HomeItem.FolderItem && item.id == fromFolderId) {
                            val rem = item.appKeys.filterNot { it == appKey }
                            if (rem.size == 1) {
                                nextItems += HomeItem.AppShortcut(
                                    id = UUID.randomUUID().toString(),
                                    page = item.page,
                                    row = item.row,
                                    col = item.col,
                                    componentKey = rem.first()
                                )
                            } else if (rem.isNotEmpty()) {
                                nextItems += item.copy(appKeys = rem)
                            }
                        } else {
                            nextItems += item
                        }
                    }
                    items = nextItems
                }
            }

            val updated = current.copy(items = items, dockKeys = dock.take(5))
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun dropFolderInDock(
        folder: HomeItem.FolderItem,
        targetSlot: Int,
        fromHomeItemId: String? = null,
        fromDockIndex: Int? = null
    ) {
        viewModelScope.launch {
            val current = _layout.value
            val dock = current.dockKeys.toMutableList()
            val dockFolders = current.dockFolders.toMutableMap()
            var items = current.items
            val dockKey = LauncherLayout.dockFolderKey(folder.id)

            if (fromDockIndex != null && fromDockIndex in dock.indices) {
                val moved = dock.removeAt(fromDockIndex)
                val dest = targetSlot.coerceIn(0, dock.size)
                dock.add(dest, moved)
            } else {
                dockFolders[dockKey] = folder.copy(isLarge = false)
                dock.remove(dockKey)
                val dest = targetSlot.coerceIn(0, dock.size)
                if (dock.size >= 5) {
                    val replaced = dock[targetSlot.coerceIn(0, dock.lastIndex)]
                    if (LauncherLayout.isDockFolderKey(replaced)) dockFolders.remove(replaced)
                    dock[targetSlot.coerceIn(0, dock.lastIndex)] = dockKey
                } else {
                    dock.add(dest, dockKey)
                }
                if (fromHomeItemId != null) {
                    items = items.filterNot { it.id == fromHomeItemId }
                }
            }

            val updated = current.copy(items = items, dockKeys = dock.take(5), dockFolders = dockFolders)
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun dropDockFolderOnHome(dockIndex: Int, page: Int, row: Int, col: Int) {
        viewModelScope.launch {
            val current = _layout.value
            val key = current.dockKeys.getOrNull(dockIndex) ?: return@launch
            val folder = current.dockFolders[key] ?: return@launch
            val prefs = settings.value
            val clampedRow = row.coerceIn(0, (prefs.gridRows - 1).coerceAtLeast(0))
            val clampedCol = col.coerceIn(0, (prefs.gridColumns - 1).coerceAtLeast(0))

            val nextDock = current.dockKeys.toMutableList().apply { removeAt(dockIndex) }
            val nextDockFolders = current.dockFolders.toMutableMap().apply { remove(key) }
            val base = current.copy(dockKeys = nextDock, dockFolders = nextDockFolders)

            val occupied = base.items.any {
                it.page == page &&
                    clampedRow in it.row until (it.row + it.spanY) &&
                    clampedCol in it.col until (it.col + it.spanX)
            }
            val (targetRow, targetCol) = if (!occupied) {
                clampedRow to clampedCol
            } else {
                findFreeRectOnPage(base, page, prefs.gridColumns, prefs.gridRows, 1, 1) ?: return@launch
            }
            val placed = folder.copy(page = page, row = targetRow, col = targetCol)
            val updated = base.copy(
                pageCount = maxOf(base.pageCount, page + 1),
                items = base.items + placed
            )
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun removeFromDockAt(index: Int) {
        viewModelScope.launch {
            val current = _layout.value
            if (index !in current.dockKeys.indices) return@launch
            val dock = current.dockKeys.toMutableList()
            val removedKey = dock.removeAt(index)
            val nextFolders = if (LauncherLayout.isDockFolderKey(removedKey)) {
                current.dockFolders.toMutableMap().apply { remove(removedKey) }
            } else current.dockFolders
            val updated = current.copy(dockKeys = dock, dockFolders = nextFolders)
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun toggleDockApp(appKey: String) {
        viewModelScope.launch {
            val current = _layout.value
            val dock = current.dockKeys.toMutableList()
            if (appKey in dock) {
                dock.remove(appKey)
            } else {
                if (dock.size >= 5) dock.removeAt(dock.lastIndex)
                dock.add(appKey)
            }
            val updated = current.copy(dockKeys = dock)
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun addPage() {
        viewModelScope.launch {
            val current = _layout.value
            val updated = current.copy(pageCount = (current.pageCount + 1).coerceAtMost(6))
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun canRemovePage(pageIndex: Int): Boolean {
        val cur = _layout.value
        if (cur.pageCount <= 1 || pageIndex !in 0 until cur.pageCount) return false
        return cur.items.none { it.page == pageIndex }
    }

    fun removeEmptyPage(pageIndex: Int) {
        viewModelScope.launch {
            val cur = _layout.value
            if (!canRemovePage(pageIndex)) return@launch
            val shiftedItems = cur.items.map { item ->
                if (item.page > pageIndex) relocateItem(item, item.page - 1, item.row, item.col) else item
            }
            val newPageCount = (cur.pageCount - 1).coerceAtLeast(1)
            val updated = cur.copy(pageCount = newPageCount, items = shiftedItems)
            _layout.value = updated
            layoutStore.saveLayout(updated)
            val curMain = settings.value.homeMainPage
            if (curMain >= newPageCount || curMain > pageIndex) {
                setHomeMainPage((curMain - 1).coerceIn(0, newPageCount - 1))
            }
        }
    }

    fun resetHomeLayout() {
        viewModelScope.launch {
            _layout.value = layoutStore.resetLayout(allApps.value)
        }
    }

    fun exportLayoutJson(): String = layoutStore.exportLayoutJson()

    fun exportFullBackupJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            onReady(layoutStore.exportFullBackupJson())
        }
    }

    fun importLayoutJson(json: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = layoutStore.importLayoutJson(json)
            layoutStore.layout.value?.let { _layout.value = it }
            onResult(ok)
        }
    }

    fun setThemeMode(mode: ThemeMode) = updatePrefs { it.copy(themeMode = mode) }
    fun setPaletteSource(source: PaletteSource) = updatePrefs { it.copy(paletteSource = source) }
    fun setPaletteStyle(style: PaletteStyle) = updatePrefs { it.copy(paletteStyle = style) }
    fun setSeedColor(argb: Int) = updatePrefs { it.copy(seedColorArgb = argb, paletteSource = PaletteSource.PRESET) }
    fun setIconShape(shape: IconShape) = updatePrefs { it.copy(iconShape = shape) }
    fun setIconThemeMode(mode: IconThemeMode) = updatePrefs { it.copy(iconThemeMode = mode) }
    fun setIconScale(scale: Float) = updatePrefs { it.copy(iconScale = scale.coerceIn(0.75f, 1.25f)) }
    fun setActiveIconPack(pkg: String?) = updatePrefs { it.copy(activeIconPackPackage = pkg) }
    fun setGridSize(cols: Int, rows: Int) {
        updatePrefs { it.copy(gridColumns = cols, gridRows = rows) }
        viewModelScope.launch {
            val current = _layout.value
            var changed = false
            val adjusted = mutableListOf<HomeItem>()
            for (item in current.items) {
                val safeSpanX = item.spanX.coerceAtMost(cols)
                val safeSpanY = item.spanY.coerceAtMost(rows)
                val fits = item.row + safeSpanY <= rows && item.col + safeSpanX <= cols
                if (fits) {
                    val norm = when {
                        item is HomeItem.BuiltInWidget && (safeSpanX != item.spanX || safeSpanY != item.spanY) -> {
                            changed = true
                            item.copy(spanX = safeSpanX, spanY = safeSpanY)
                        }
                        item is HomeItem.FolderItem && item.isLarge && (cols < 2 || rows < 2) -> {
                            changed = true
                            item.copy(isLarge = false)
                        }
                        item is HomeItem.SystemWidget && (safeSpanX != item.spanX || safeSpanY != item.spanY) -> {
                            changed = true
                            item.copy(spanX = safeSpanX, spanY = safeSpanY)
                        }
                        else -> item
                    }
                    adjusted += norm
                } else {
                    changed = true
                    val tempLayout = current.copy(items = adjusted)
                    val free = findFreeRectOnPage(tempLayout, item.page, cols, rows, safeSpanX, safeSpanY)
                        ?: findFreeRectOnPage(tempLayout, current.pageCount, cols, rows, safeSpanX, safeSpanY)
                    val targetPage = if (findFreeRectOnPage(tempLayout, item.page, cols, rows, safeSpanX, safeSpanY) != null) {
                        item.page
                    } else {
                        current.pageCount
                    }
                    val (r, c) = free ?: (0 to 0)
                    adjusted += when (item) {
                        is HomeItem.AppShortcut -> item.copy(page = targetPage, row = r, col = c)
                        is HomeItem.PinnedShortcut -> item.copy(page = targetPage, row = r, col = c)
                        is HomeItem.FolderItem -> item.copy(
                            page = targetPage,
                            row = r,
                            col = c,
                            isLarge = item.isLarge && cols >= 2 && rows >= 2
                        )
                        is HomeItem.BuiltInWidget -> item.copy(page = targetPage, row = r, col = c, spanX = safeSpanX, spanY = safeSpanY)
                        is HomeItem.SystemWidget -> item.copy(page = targetPage, row = r, col = c, spanX = safeSpanX, spanY = safeSpanY)
                    }
                }
            }
            if (changed) {
                val maxPage = adjusted.maxOfOrNull { it.page } ?: 0
                val updated = current.copy(pageCount = maxOf(current.pageCount, maxPage + 1), items = adjusted)
                _layout.value = updated
                layoutStore.saveLayout(updated)
            }
        }
    }
    fun setShowHomeLabels(show: Boolean) = updatePrefs { it.copy(showHomeLabels = show) }
    fun setShowDrawerLabels(show: Boolean) = updatePrefs { it.copy(showDrawerLabels = show) }
    fun setShowAtAGlance(show: Boolean) = updatePrefs { it.copy(showAtAGlance = show) }
    fun setShowWeather(show: Boolean) = updatePrefs { it.copy(showWeatherInAtAGlance = show) }
    fun setWeatherCity(city: String) {
        updatePrefs { it.copy(weatherCity = city) }
        if (city.isNotBlank()) refreshWeather(city)
    }

    fun setShowSearchInDock(show: Boolean) = updatePrefs { it.copy(showSearchInDock = show) }
    fun setShowSuggestedApps(show: Boolean) = updatePrefs { it.copy(showSuggestedAppsInDrawer = show) }
    fun setSwipeDownAction(action: SwipeDownAction) = updatePrefs { it.copy(swipeDownAction = action) }
    fun setDoubleTapAction(action: DoubleTapAction) = updatePrefs { it.copy(doubleTapAction = action) }
    fun setShowNotificationDots(show: Boolean) = updatePrefs { it.copy(showNotificationDots = show) }
    fun setFolderPreviewStyle(style: FolderPreviewStyle) = updatePrefs { it.copy(folderPreviewStyle = style) }
    fun setAppAnimationStyle(style: AppAnimationStyle) = updatePrefs { it.copy(appAnimationStyle = style) }
    fun setPageTransitionStyle(style: PageTransitionStyle) = updatePrefs { it.copy(pageTransitionStyle = style) }
    fun setAnimationSpeed(speed: Float) = updatePrefs { it.copy(animationSpeed = speed.coerceIn(0.5f, 1.6f)) }
    fun setWallpaperZoomOnLaunch(enabled: Boolean) = updatePrefs { it.copy(wallpaperZoomOnLaunch = enabled) }
    fun setWallpaperParallax(value: Float) = updatePrefs { it.copy(wallpaperParallax = value.coerceIn(0f, 1f)) }
    fun setDimWallpaperInDark(enabled: Boolean) = updatePrefs { it.copy(dimWallpaperInDark = enabled) }
    fun setDebugCheckerboard(enabled: Boolean) = updatePrefs { it.copy(debugCheckerboard = enabled) }
    fun setHideStatusBar(hide: Boolean) = updatePrefs { it.copy(hideStatusBar = hide) }
    fun setGlassWidgets(enabled: Boolean) = updatePrefs { it.copy(glassWidgets = enabled) }
    fun setDrawerColumns(cols: Int) = updatePrefs { it.copy(drawerColumns = cols.coerceIn(4, 5)) }
    fun setDarkScheduleHours(start: Int, end: Int) = updatePrefs {
        it.copy(darkScheduleStartHour = start.coerceIn(0, 23), darkScheduleEndHour = end.coerceIn(0, 23))
    }
    fun setHomeMainPage(page: Int) = updatePrefs { it.copy(homeMainPage = page.coerceAtLeast(0)) }
    fun setLockHomeLayout(locked: Boolean) = updatePrefs { it.copy(lockHomeLayout = locked) }
    fun setHomeHeaderStyle(style: HomeHeaderStyle) = updatePrefs { it.copy(homeHeaderStyle = style) }
    fun setShowMediaInHeader(show: Boolean) = updatePrefs { it.copy(showMediaInHeader = show) }
    fun setEnableSmartFeedPage(enabled: Boolean) = updatePrefs { it.copy(enableSmartFeedPage = enabled) }
    fun setSmartFeedShowMedia(show: Boolean) = updatePrefs { it.copy(smartFeedShowMedia = show) }
    fun setSmartFeedShowControls(show: Boolean) = updatePrefs { it.copy(smartFeedShowControls = show) }
    fun setSmartFeedShowNote(show: Boolean) = updatePrefs { it.copy(smartFeedShowNote = show) }
    fun setShowDrawerCategories(show: Boolean) = updatePrefs { it.copy(showDrawerCategories = show) }
    fun setHideHiddenTabCompletely(hide: Boolean) = updatePrefs { it.copy(hideHiddenTabCompletely = hide) }
    fun setLockHiddenWithBiometrics(lock: Boolean) = updatePrefs { it.copy(lockHiddenWithBiometrics = lock) }
    fun setSearchContactsEnabled(enabled: Boolean) = updatePrefs { it.copy(searchContactsEnabled = enabled) }
    fun setSearchSettingsEnabled(enabled: Boolean) = updatePrefs { it.copy(searchSettingsEnabled = enabled) }
    fun setEnterLaunchesFirstResult(enabled: Boolean) = updatePrefs { it.copy(enterLaunchesFirstResult = enabled) }
    fun setHideKeyboardOnScroll(enabled: Boolean) = updatePrefs { it.copy(hideKeyboardOnScroll = enabled) }

    fun setAiEnabled(enabled: Boolean) = updatePrefs { it.copy(aiEnabled = enabled) }
    fun setAiProvider(provider: AiProvider) = updatePrefs { cur ->
        val nextModel = if (cur.aiModel.isBlank() || cur.aiModel == cur.aiProvider.defaultModel) {
            provider.defaultModel
        } else {
            cur.aiModel
        }
        cur.copy(aiProvider = provider, aiModel = nextModel)
    }
    fun setAiModel(model: String) = updatePrefs { it.copy(aiModel = model.trim()) }
    fun setAiApiKey(apiKey: String) = updatePrefs { it.copy(aiApiKey = apiKey.trim()) }
    fun setAiBaseUrl(baseUrl: String) = updatePrefs { it.copy(aiBaseUrl = baseUrl.trim()) }
    fun setAiCatMoodAuto(enabled: Boolean) = updatePrefs { it.copy(aiCatMoodAuto = enabled) }
    fun setAiCatSoundEnabled(enabled: Boolean) = updatePrefs { it.copy(aiCatSoundEnabled = enabled) }
    fun setAiSpeakReplies(enabled: Boolean) = updatePrefs {
        it.copy(
            aiSpeakReplies = enabled,
            aiVoiceReplyMode = if (enabled) AiVoiceReplyMode.ALWAYS else AiVoiceReplyMode.VOICE_ONLY
        )
    }
    fun setAiVoiceStyle(style: AiVoiceStyle) = updatePrefs { it.copy(aiVoiceStyle = style) }
    fun setAiVoiceReplyMode(mode: AiVoiceReplyMode) = updatePrefs {
        it.copy(aiVoiceReplyMode = mode, aiSpeakReplies = mode == AiVoiceReplyMode.ALWAYS)
    }
    fun setAiVoiceSpeed(speed: Float) = updatePrefs { it.copy(aiVoiceSpeed = speed.coerceIn(0.85f, 1.4f)) }

    fun refreshAiTrialStatus() {
        viewModelScope.launch {
            val status = aiRepository.fetchTrialStatus() ?: return@launch
            layoutStore.updateSettings { cur ->
                cur.copy(
                    aiTrialUsedCount = status.used,
                    aiTrialMaxCount = status.max,
                    aiTrialResetsAtMs = status.resetsAtMs
                )
            }
        }
    }

    fun sendAiMessage(
        prompt: String,
        onActionExecuted: (AiParsedReply, AppInfo?) -> Unit
    ) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _aiIsThinking.value) return

        val history = _aiMessages.value
            .filter { !it.isError }
            .takeLast(14)
            .map { AiHistoryTurn(isUser = it.isUser, text = it.text) }

        val userMsg = AiChatMessage(isUser = true, text = clean)
        _aiMessages.value = _aiMessages.value + userMsg
        _aiIsThinking.value = true

        aiRequestJob?.cancel()
        aiRequestJob = viewModelScope.launch {
            try {
                val curSettings = settings.value
                val curApps = allApps.value
                val curLayout = _layout.value
                val reply = aiRepository.askAssistant(
                    prompt = clean,
                    history = history,
                    settings = curSettings,
                    allApps = curApps,
                    getDisplayLabel = ::getDisplayLabel,
                    recentKeys = curLayout.recentAppKeys,
                    launchCounts = curLayout.appLaunchCounts,
                    appVersionName = appVersionName
                )

                reply.trialStatus?.let { status ->
                    layoutStore.updateSettings { prefs ->
                        prefs.copy(
                            aiTrialUsedCount = status.used,
                            aiTrialMaxCount = status.max,
                            aiTrialResetsAtMs = status.resetsAtMs
                        )
                    }
                }

                val matchedApp = if (reply.action == AiActionType.OPEN_APP) {
                    AiCommandParser.resolveAppMatch(
                        packageName = reply.packageName,
                        appLabel = reply.appLabel,
                        apps = curApps,
                        getDisplayLabel = ::getDisplayLabel
                    )
                } else null

                val actionBadge = when (reply.action) {
                    AiActionType.TOGGLE_TORCH -> {
                        deviceToolsController.toggleTorch()
                        if (deviceToolsController.torchEnabled.value) "Фонарик включён" else "Фонарик переключён"
                    }
                    AiActionType.OPEN_INTERNET -> {
                        deviceToolsController.openInternetPanel()
                        "Панель Wi-Fi / Интернета"
                    }
                    AiActionType.OPEN_BLUETOOTH -> {
                        deviceToolsController.openBluetoothSettings()
                        "Настройки Bluetooth"
                    }
                    AiActionType.OPEN_VOLUME -> {
                        deviceToolsController.openVolumePanel()
                        "Панель громкости"
                    }
                    AiActionType.OPEN_SETTINGS -> "Настройки HerLauncher"
                    AiActionType.OPEN_STYLE -> "Обои и стиль"
                    AiActionType.SET_THEME_DARK -> {
                        setThemeMode(ThemeMode.DARK)
                        "Включена тёмная тема"
                    }
                    AiActionType.SET_THEME_LIGHT -> {
                        setThemeMode(ThemeMode.LIGHT)
                        "Включена светлая тема"
                    }
                    AiActionType.SET_TIMER -> {
                        if (reply.timerSeconds > 0) "Таймер: ${reply.timerSeconds} сек" else "Открыт таймер"
                    }
                    AiActionType.SET_ALARM -> {
                        if (reply.alarmHour in 0..23 && reply.alarmMinute in 0..59) {
                            String.format(java.util.Locale.US, "Будильник: %02d:%02d", reply.alarmHour, reply.alarmMinute)
                        } else {
                            "Будильники"
                        }
                    }
                    AiActionType.WEB_SEARCH -> {
                        val q = reply.searchQuery.ifBlank { clean }
                        "Поиск: ${q.take(36)}"
                    }
                    else -> null
                }

                val assistantMsg = AiChatMessage(
                    isUser = false,
                    text = if (reply.action == AiActionType.OPEN_APP && matchedApp == null && !reply.isError) {
                        "${reply.reply}\n(Приложение не найдено среди установленных)"
                    } else reply.reply,
                    launchedApp = matchedApp,
                    executedActionLabel = actionBadge,
                    usedModelLabel = reply.usedModel,
                    isError = reply.isError,
                    copyText = reply.copyText,
                    suggestions = reply.suggestions,
                    promptText = clean,
                    webSearchQuery = if (reply.action == AiActionType.WEB_SEARCH) reply.searchQuery.ifBlank { clean } else null
                )
                _aiMessages.value = _aiMessages.value + assistantMsg
                onActionExecuted(reply, matchedApp)
            } finally {
                _aiIsThinking.value = false
            }
        }
    }

    fun regenerateLastAiMessage(
        onActionExecuted: (AiParsedReply, AppInfo?) -> Unit
    ) {
        if (_aiIsThinking.value) return
        val current = _aiMessages.value
        val lastUserIdx = current.indexOfLast { it.isUser }
        if (lastUserIdx < 0) return
        val lastPrompt = current[lastUserIdx].text
        _aiMessages.value = current.take(lastUserIdx)
        sendAiMessage(lastPrompt, onActionExecuted)
    }

    fun cancelAiRequest() {
        aiRequestJob?.cancel()
        aiRequestJob = null
        aiRepository.cancelActiveRequest()
        _aiIsThinking.value = false
    }

    fun clearAiChat() {
        cancelAiRequest()
        _aiMessages.value = emptyList()
    }

    fun setCustomSwipeUpApp(appKey: String, targetKey: String?) {
        updatePrefs { prefs ->
            val next = prefs.customSwipeUpByKey.toMutableMap()
            if (targetKey.isNullOrBlank()) next.remove(appKey) else next[appKey] = targetKey
            prefs.copy(customSwipeUpByKey = next)
        }
    }

    fun applyStylePreset(preset: StylePreset) {
        updatePrefs { current ->
            when (preset) {
                StylePreset.PIXEL_13 -> current.copy(
                    paletteSource = PaletteSource.WALLPAPER_SYSTEM,
                    paletteStyle = PaletteStyle.TONAL_SPOT,
                    iconShape = IconShape.CIRCLE,
                    iconThemeMode = IconThemeMode.ANDROID_13_THEMED,
                    iconScale = 1.0f,
                    showHomeLabels = true,
                    showAtAGlance = true,
                    showSearchInDock = true,
                    folderPreviewStyle = FolderPreviewStyle.GRID_2X2,
                    appAnimationStyle = AppAnimationStyle.PIXEL_SPRING,
                    glassDock = GlassDockSettings(
                        enabled = true,
                        style = GlassStyle.FROSTED,
                        opacity = 0.36f,
                        blurRadiusDp = 18f,
                        cornerRadiusDp = 28f,
                        borderGlow = true,
                        tintStrength = 0.25f,
                        refractionStrength = 0.55f
                    )
                )
                StylePreset.LIQUID_GLASS -> current.copy(
                    paletteStyle = PaletteStyle.VIBRANT,
                    iconShape = IconShape.SQUIRCLE,
                    iconThemeMode = IconThemeMode.FORCE_MATERIAL_YOU,
                    iconScale = 1.02f,
                    showHomeLabels = true,
                    showSearchInDock = true,
                    folderPreviewStyle = FolderPreviewStyle.COVER,
                    appAnimationStyle = AppAnimationStyle.FLUID_ZOOM,
                    glassDock = GlassDockSettings(
                        enabled = true,
                        style = GlassStyle.LIQUID,
                        opacity = 0.22f,
                        blurRadiusDp = 16f,
                        cornerRadiusDp = 30f,
                        borderGlow = true,
                        tintStrength = 0.16f,
                        refractionStrength = 0.92f,
                        twoGlassEnabled = true,
                        chromaticDispersion = 0.90f
                    )
                )
                StylePreset.MINIMAL -> current.copy(
                    paletteStyle = PaletteStyle.MONOCHROME,
                    iconShape = IconShape.CIRCLE,
                    iconThemeMode = IconThemeMode.FORCE_MATERIAL_YOU,
                    iconScale = 0.94f,
                    showHomeLabels = false,
                    showDrawerLabels = true,
                    showSearchInDock = false,
                    folderPreviewStyle = FolderPreviewStyle.GRID_2X2,
                    appAnimationStyle = AppAnimationStyle.SNAPPY,
                    glassDock = current.glassDock.copy(
                        enabled = true,
                        style = GlassStyle.FROSTED,
                        opacity = 0.26f,
                        borderGlow = false
                    )
                )
                StylePreset.HER_VIOLET -> current.copy(
                    paletteSource = PaletteSource.PRESET,
                    paletteStyle = PaletteStyle.EXPRESSIVE,
                    seedColorArgb = MonetPresets.list.firstOrNull { it.id == "her_violet" }?.seedArgb
                        ?: 0xFF6B4EFF.toInt(),
                    iconShape = IconShape.SQUIRCLE,
                    iconThemeMode = IconThemeMode.FORCE_MATERIAL_YOU,
                    iconScale = 1.0f,
                    showHomeLabels = true,
                    showSearchInDock = true,
                    folderPreviewStyle = FolderPreviewStyle.COVER,
                    appAnimationStyle = AppAnimationStyle.PIXEL_SPRING,
                    glassDock = GlassDockSettings(
                        enabled = true,
                        style = GlassStyle.LIQUID,
                        opacity = 0.42f,
                        blurRadiusDp = 24f,
                        cornerRadiusDp = 30f,
                        borderGlow = true,
                        tintStrength = 0.50f,
                        refractionStrength = 0.80f
                    )
                )
            }
        }
    }

    fun updateGlassDock(transform: (GlassDockSettings) -> GlassDockSettings) {
        updatePrefs { it.copy(glassDock = transform(it.glassDock)) }
    }

    fun toggleHiddenApp(appKey: String) {
        updatePrefs { prefs ->
            val next = prefs.hiddenAppKeys.toMutableSet()
            if (appKey in next) next.remove(appKey) else next.add(appKey)
            prefs.copy(hiddenAppKeys = next)
        }
    }

    fun setCustomAppLabel(appKey: String, customLabel: String) {
        updatePrefs { prefs ->
            val next = prefs.customLabels.toMutableMap()
            if (customLabel.isBlank()) next.remove(appKey) else next[appKey] = customLabel.trim()
            prefs.copy(customLabels = next)
        }
    }

    fun setCustomAppIconFromUri(appKey: String, uri: Uri) {
        viewModelScope.launch {
            val savedPath = iconEngine.copyCustomIconToStorage(appKey, uri) ?: return@launch
            iconEngine.clearCache()
            layoutStore.updateSettings { prefs ->
                val next = prefs.customIconUriByKey.toMutableMap()
                next[appKey] = savedPath
                prefs.copy(customIconUriByKey = next)
            }
        }
    }

    fun clearCustomAppIcon(appKey: String) {
        iconEngine.clearCache()
        updatePrefs { prefs ->
            val next = prefs.customIconUriByKey.toMutableMap()
            next.remove(appKey)
            prefs.copy(customIconUriByKey = next)
        }
    }

    fun pickWallpaperFromUri(uri: Uri, applyAsSystemWallpaper: Boolean) {
        viewModelScope.launch {
            val result = wallpaperHelper.importCustomWallpaperFromUri(uri, applyAsSystemWallpaper) ?: return@launch
            val (path, bmp) = result
            val extracted = wallpaperHelper.extractSeedsFromBitmap(bmp)
            cachedRawWallpaperBmp = bmp
            lastLoadedWallpaperPath = path
            val imgBmp = bmp.asImageBitmap()
            _wallpaperBackdropBitmap.value = imgBmp
            _opticalBackdropBitmap.value = imgBmp
            _previewBackdropBitmap.value = imgBmp
            lastBlurRadius = -1f
            layoutStore.updateSettings { prefs ->
                prefs.copy(
                    customWallpaperPath = path,
                    useCustomWallpaperBackground = true,
                    debugCheckerboard = false,
                    paletteSource = PaletteSource.WALLPAPER_IMAGE,
                    seedColorArgb = extracted.primarySeed
                )
            }
        }
    }

    fun clearCustomWallpaperBackground() {
        cachedRawWallpaperBmp = null
        lastLoadedWallpaperPath = null
        lastBlurRadius = -1f
        _wallpaperBackdropBitmap.value = null
        _opticalBackdropBitmap.value = null
        _blurredBackdropBitmap.value = null
        updatePrefs { it.copy(customWallpaperPath = null, useCustomWallpaperBackground = false) }
    }

    fun expandNotificationShade() {
        runCatching {
            val sbService = context.getSystemService("statusbar")
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val expandMethod = statusBarManager.getMethod("expandNotificationsPanel")
            expandMethod.invoke(sbService)
        }
    }

    private fun updatePrefs(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch {
            layoutStore.updateSettings(transform)
        }
    }

    private fun findFirstFreeSlot(
        layout: LauncherLayout,
        startPage: Int,
        cols: Int,
        rows: Int
    ): Triple<Int, Int, Int>? {
        for (page in startPage until maxOf(layout.pageCount, startPage + 1)) {
            val pos = findFreeRectOnPage(layout, page, cols, rows, 1, 1)
            if (pos != null) return Triple(page, pos.first, pos.second)
        }
        return null
    }

    private fun findFreeRectOnPage(
        layout: LauncherLayout,
        page: Int,
        cols: Int,
        rows: Int,
        spanX: Int,
        spanY: Int
    ): Pair<Int, Int>? {
        val pageItems = layout.items.filter { it.page == page }
        for (r in 0..(rows - spanY)) {
            for (c in 0..(cols - spanX)) {
                val overlaps = pageItems.any { item ->
                    val rOverlap = r < item.row + item.spanY && r + spanY > item.row
                    val cOverlap = c < item.col + item.spanX && c + spanX > item.col
                    rOverlap && cOverlap
                }
                if (!overlaps) return r to c
            }
        }
        return null
    }

    override fun onCleared() {
        super.onCleared()
        aiRepository.cancelActiveRequest()
        appRepository.dispose()
        mediaControllerManager.dispose()
        deviceToolsController.dispose()
    }
}
