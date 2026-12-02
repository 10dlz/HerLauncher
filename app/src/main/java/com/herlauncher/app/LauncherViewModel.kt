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
import com.herlauncher.app.data.AppRepository
import com.herlauncher.app.data.IconPackRepository
import com.herlauncher.app.data.LayoutStore
import com.herlauncher.app.data.WallpaperHelper
import com.herlauncher.app.data.WeatherRepository
import com.herlauncher.app.data.WeatherState
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.AppShortcutOption
import com.herlauncher.app.model.BuiltInWidgetType
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.IconPackInfo
import com.herlauncher.app.model.IconShape
import com.herlauncher.app.model.IconThemeMode
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.PaletteSource
import com.herlauncher.app.model.PaletteStyle
import com.herlauncher.app.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    val appRepository = AppRepository(context)
    val iconPackRepository = IconPackRepository(context)
    val iconEngine = IconEngine(context, iconPackRepository)
    private val layoutStore = LayoutStore(context)
    private val wallpaperHelper = WallpaperHelper(context)
    private val weatherRepository = WeatherRepository()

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
        refreshIconPacks()
        refreshDefaultHomeStatus()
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
            val needsReload = forceWallpaperReload ||
                lastLoadedWallpaperPath != prefs.customWallpaperPath ||
                cachedRawWallpaperBmp == null

            if (needsReload) {
                var customBmp: Bitmap? = null
                if (prefs.customWallpaperPath != null) {
                    customBmp = wallpaperHelper.loadSavedCustomWallpaper(prefs.customWallpaperPath)
                }
                if (customBmp == null) {
                    customBmp = wallpaperHelper.loadSystemWallpaperBitmapIfPermitted()
                }
                cachedRawWallpaperBmp = customBmp
                lastLoadedWallpaperPath = prefs.customWallpaperPath
                _wallpaperBackdropBitmap.value = customBmp?.asImageBitmap()
                lastBlurRadius = -1f
            }

            val rawBmp = cachedRawWallpaperBmp
            if (rawBmp != null && (lastBlurRadius != prefs.glassDock.blurRadiusDp || _blurredBackdropBitmap.value == null)) {
                lastBlurRadius = prefs.glassDock.blurRadiusDp
                _blurredBackdropBitmap.value = wallpaperHelper
                    .createPreBlurredBackdrop(rawBmp, prefs.glassDock.blurRadiusDp)
                    .asImageBitmap()
            } else if (rawBmp == null) {
                _blurredBackdropBitmap.value = null
            }

            val imageSeeds = rawBmp?.let { wallpaperHelper.extractSeedsFromBitmap(it) }
            val candidates = (imageSeeds?.candidateSeeds ?: emptyList()) + systemExtracted.candidateSeeds
            _wallpaperSeeds.value = candidates.distinct().take(6)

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
        val launched = appRepository.launchApp(app, hostView, bounds)
        if (launched) {
            recordAppLaunch(app.key)
        }
    }

    fun getAppShortcuts(app: AppInfo): List<AppShortcutOption> = appRepository.getAppShortcuts(app)

    fun launchShortcut(option: AppShortcutOption) {
        appRepository.launchShortcut(option)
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

            // Check if dropping a 1x1 app onto another 1x1 app or folder -> merge into folder!
            if (moving is HomeItem.AppShortcut) {
                val target = current.items.firstOrNull {
                    it.id != itemId && it.page == newPage && it.row == clampedRow && it.col == clampedCol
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

            // If target cell is occupied by a single item, swap positions cleanly
            val occupant = current.items.firstOrNull {
                it.id != itemId && it.page == newPage &&
                    clampedRow in it.row until (it.row + it.spanY) &&
                    clampedCol in it.col until (it.col + it.spanX)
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
        is HomeItem.FolderItem -> item.copy(page = page, row = row, col = col)
        is HomeItem.BuiltInWidget -> item.copy(page = page, row = row, col = col)
    }

    fun renameFolder(folderId: String, newTitle: String) {
        viewModelScope.launch {
            val current = _layout.value
            val updated = current.copy(
                items = current.items.map {
                    if (it is HomeItem.FolderItem && it.id == folderId) it.copy(title = newTitle.ifBlank { "Папка" }) else it
                }
            )
            _layout.value = updated
            layoutStore.saveLayout(updated)
        }
    }

    fun removeAppFromFolder(folderId: String, appKey: String) {
        viewModelScope.launch {
            val current = _layout.value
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
            val updated = current.copy(
                items = current.items.map {
                    if (it is HomeItem.FolderItem && it.id == folderId) {
                        it.copy(appKeys = (it.appKeys + appKey).distinct())
                    } else it
                }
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

            val withoutFromFolder = mutableListOf<HomeItem>()
            for (item in current.items) {
                if (item is HomeItem.FolderItem && item.id == folderId) {
                    val remaining = item.appKeys.filterNot { it == appKey }
                    if (remaining.size == 1) {
                        withoutFromFolder += HomeItem.AppShortcut(
                            id = UUID.randomUUID().toString(),
                            page = item.page,
                            row = item.row,
                            col = item.col,
                            componentKey = remaining.first()
                        )
                    } else if (remaining.isNotEmpty()) {
                        withoutFromFolder += item.copy(appKeys = remaining)
                    }
                } else {
                    withoutFromFolder += item
                }
            }

            val temp = current.copy(items = withoutFromFolder)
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

    fun removeFromDockAt(index: Int) {
        viewModelScope.launch {
            val current = _layout.value
            if (index !in current.dockKeys.indices) return@launch
            val dock = current.dockKeys.toMutableList().apply { removeAt(index) }
            val updated = current.copy(dockKeys = dock)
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

    fun resetHomeLayout() {
        viewModelScope.launch {
            _layout.value = layoutStore.resetLayout(allApps.value)
        }
    }

    fun exportLayoutJson(): String = layoutStore.exportLayoutJson()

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
                    val norm = if (item is HomeItem.BuiltInWidget && (safeSpanX != item.spanX || safeSpanY != item.spanY)) {
                        changed = true
                        item.copy(spanX = safeSpanX, spanY = safeSpanY)
                    } else item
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
                        is HomeItem.FolderItem -> item.copy(page = targetPage, row = r, col = c)
                        is HomeItem.BuiltInWidget -> item.copy(page = targetPage, row = r, col = c, spanX = safeSpanX, spanY = safeSpanY)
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
    fun setSwipeDownNotifications(enabled: Boolean) = updatePrefs { it.copy(swipeDownForNotifications = enabled) }

    fun updateGlassDock(transform: (com.herlauncher.app.model.GlassDockSettings) -> com.herlauncher.app.model.GlassDockSettings) {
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
            layoutStore.updateSettings { prefs ->
                prefs.copy(
                    customWallpaperPath = path,
                    useCustomWallpaperBackground = !applyAsSystemWallpaper,
                    paletteSource = PaletteSource.WALLPAPER_IMAGE,
                    seedColorArgb = extracted.primarySeed
                )
            }
        }
    }

    fun clearCustomWallpaperBackground() {
        updatePrefs { it.copy(useCustomWallpaperBackground = false) }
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
        appRepository.dispose()
    }
}
