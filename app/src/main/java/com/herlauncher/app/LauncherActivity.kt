package com.herlauncher.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.theme.HerLauncherTheme
import com.herlauncher.app.ui.components.AddWidgetSheet
import com.herlauncher.app.ui.components.AppActionSheet
import com.herlauncher.app.ui.components.AppPickerDialog
import com.herlauncher.app.ui.components.CustomizeAppDialog
import com.herlauncher.app.ui.components.DrawerOverlay
import com.herlauncher.app.ui.components.FolderModalOverlay
import com.herlauncher.app.ui.components.HomeOptionsSheet
import com.herlauncher.app.ui.components.HomeScreen
import com.herlauncher.app.ui.screens.SettingsPage
import com.herlauncher.app.ui.screens.SettingsScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class LauncherActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val homeIntentTick = MutableStateFlow(0)
    private val openPreferencesTick = MutableStateFlow(0)
    private var lastResumeReloadMs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            HerLauncherRoot(
                viewModel = viewModel,
                homeIntentTick = homeIntentTick,
                openPreferencesTick = openPreferencesTick
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDefaultHomeStatus()
        val now = System.currentTimeMillis()
        if (now - lastResumeReloadMs > 5000L) {
            lastResumeReloadMs = now
            viewModel.refreshPaletteAndWallpaper(forceWallpaperReload = true)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_APPLICATION_PREFERENCES) {
            openPreferencesTick.value++
        } else if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            homeIntentTick.value++
        }
    }
}

@Composable
private fun HerLauncherRoot(
    viewModel: LauncherViewModel,
    homeIntentTick: MutableStateFlow<Int>,
    openPreferencesTick: MutableStateFlow<Int>
) {
    val settings by viewModel.settings.collectAsState()
    val layout by viewModel.layout.collectAsState()
    val allApps by viewModel.allApps.collectAsState()
    val visibleDrawerApps by viewModel.visibleDrawerApps.collectAsState()
    val appMap by viewModel.appMap.collectAsState()
    val wallpaperSeeds by viewModel.wallpaperSeeds.collectAsState()
    val effectiveSeedArgb by viewModel.effectiveSeedArgb.collectAsState()
    val wallpaperBackdrop by viewModel.wallpaperBackdropBitmap.collectAsState()
    val blurredBackdrop by viewModel.blurredBackdropBitmap.collectAsState()
    val iconPacks by viewModel.iconPacks.collectAsState()
    val weather by viewModel.weather.collectAsState()
    val isDefaultHome by viewModel.isDefaultHome.collectAsState()

    val homeTrigger by homeIntentTick.collectAsState()
    val prefsTrigger by openPreferencesTick.collectAsState()

    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val screenHeightPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }.coerceAtLeast(800f)

    val drawerAnim = remember { Animatable(0f) }
    var focusSearchOnOpen by remember { mutableStateOf(false) }

    var activeSettingsPage by remember { mutableStateOf<SettingsPage?>(null) }
    var showHomeOptions by remember { mutableStateOf(false) }
    var showAddWidgetSheet by remember { mutableStateOf(false) }
    var currentHomePage by remember { mutableIntStateOf(0) }

    var activeFolderId by remember { mutableStateOf<String?>(null) }
    var addAppToFolderId by remember { mutableStateOf<String?>(null) }
    var movingItemId by remember { mutableStateOf<String?>(null) }

    var contextTargetApp by remember { mutableStateOf<Pair<AppInfo, HomeItem.AppShortcut?>?>(null) }
    var customizeTargetApp by remember { mutableStateOf<AppInfo?>(null) }

    val activeFolder = remember(layout.items, activeFolderId) {
        layout.items.firstOrNull { it.id == activeFolderId } as? HomeItem.FolderItem
    }

    LaunchedEffect(homeTrigger) {
        if (homeTrigger > 0) {
            activeSettingsPage = null
            showHomeOptions = false
            showAddWidgetSheet = false
            activeFolderId = null
            addAppToFolderId = null
            movingItemId = null
            contextTargetApp = null
            customizeTargetApp = null
            focusSearchOnOpen = false
            drawerAnim.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium))
        }
    }

    LaunchedEffect(prefsTrigger) {
        if (prefsTrigger > 0) {
            activeSettingsPage = SettingsPage.MAIN
        }
    }

    HerLauncherTheme(settings = settings, effectiveSeedArgb = effectiveSeedArgb) { scheme, isDark ->
        // Pre-warm icons smoothly in background so Search & Drawer open instantly
        LaunchedEffect(
            allApps.size,
            settings.iconShape,
            settings.iconThemeMode,
            settings.activeIconPackPackage,
            effectiveSeedArgb,
            isDark
        ) {
            if (allApps.isNotEmpty()) {
                viewModel.prewarmAppIcons(scheme, isDark)
            }
        }

        val isDrawerOpen by remember { derivedStateOf { drawerAnim.value > 0.5f } }
        val isDrawerVisible by remember { derivedStateOf { drawerAnim.value > 0.01f } }
        val isDrawerFullyOpen by remember { derivedStateOf { drawerAnim.value > 0.96f } }
        val isHomeVisible by remember { derivedStateOf { drawerAnim.value < 0.985f } }
        val isDrawerPartiallyActive by remember { derivedStateOf { drawerAnim.value > 0.05f } }

        val isOpaqueSurfaceOpen = activeSettingsPage != null || isDrawerOpen

        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            val lightIcons = if (isOpaqueSurfaceOpen) !isDark else false
            controller.isAppearanceLightStatusBars = lightIcons
            controller.isAppearanceLightNavigationBars = lightIcons
        }

        BackHandler(
            enabled = customizeTargetApp != null ||
                contextTargetApp != null ||
                addAppToFolderId != null ||
                activeFolder != null ||
                showAddWidgetSheet ||
                showHomeOptions ||
                movingItemId != null ||
                activeSettingsPage != null ||
                isDrawerPartiallyActive
        ) {
            when {
                customizeTargetApp != null -> customizeTargetApp = null
                contextTargetApp != null -> contextTargetApp = null
                addAppToFolderId != null -> addAppToFolderId = null
                activeFolder != null -> activeFolderId = null
                showAddWidgetSheet -> showAddWidgetSheet = false
                showHomeOptions -> showHomeOptions = false
                movingItemId != null -> movingItemId = null
                activeSettingsPage != null -> activeSettingsPage = null
                isDrawerPartiallyActive -> scope.launch {
                    focusSearchOnOpen = false
                    drawerAnim.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (isHomeVisible) {
                if (settings.useCustomWallpaperBackground && wallpaperBackdrop != null) {
                    Image(
                        bitmap = wallpaperBackdrop!!,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.16f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.14f)
                                )
                            )
                        )
                )

                HomeScreen(
                    layout = layout,
                    appMap = appMap,
                    settings = settings,
                    isDark = isDark,
                    weather = weather,
                    blurredBackdrop = blurredBackdrop,
                    iconEngine = viewModel.iconEngine,
                    movingItemId = movingItemId,
                    onStartMovingItem = { movingItemId = it },
                    onCompleteMoveToSlot = { page, row, col ->
                        movingItemId?.let { id ->
                            viewModel.moveHomeItem(id, page, row, col)
                        }
                        movingItemId = null
                    },
                    onCancelMove = { movingItemId = null },
                    getDisplayLabel = viewModel::getDisplayLabel,
                    onLaunchApp = { app, hostView, rect ->
                        viewModel.launchApp(app, hostView, rect)
                    },
                    onLongPressApp = { app, homeShortcut ->
                        contextTargetApp = app to homeShortcut
                    },
                    onOpenFolder = { folder -> activeFolderId = folder.id },
                    onLongPressFolder = { folder -> movingItemId = folder.id },
                    onRemoveHomeItem = viewModel::removeHomeItem,
                    onUpdateQuickNote = viewModel::updateQuickNote,
                    onLongPressEmptySpace = { showHomeOptions = true },
                    onOpenSearch = {
                        scope.launch {
                            focusSearchOnOpen = true
                            drawerAnim.animateTo(
                                1f,
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    },
                    onVoiceSearch = {
                        val voiceIntent = Intent(RecognizerIntent.ACTION_WEB_SEARCH)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(voiceIntent) }
                            .onFailure {
                                scope.launch {
                                    focusSearchOnOpen = true
                                    drawerAnim.animateTo(1f)
                                }
                            }
                    },
                    onOpenStyle = { activeSettingsPage = SettingsPage.WALLPAPER_STYLE },
                    onOpenSettings = { activeSettingsPage = SettingsPage.MAIN },
                    onDragDrawerDelta = { deltaY ->
                        scope.launch {
                            val next = (drawerAnim.value - deltaY / (screenHeightPx * 0.42f)).coerceIn(0f, 1f)
                            drawerAnim.snapTo(next)
                        }
                    },
                    onDragDrawerEnd = { totalDragY ->
                        scope.launch {
                            val target = when {
                                totalDragY < -90f -> 1f
                                totalDragY > 90f -> 0f
                                drawerAnim.value >= 0.38f -> 1f
                                else -> 0f
                            }
                            if (target == 0f) focusSearchOnOpen = false
                            drawerAnim.animateTo(
                                target,
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    },
                    onSwipeDownShade = { viewModel.expandNotificationShade() },
                    currentPageChanged = { currentHomePage = it },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = drawerAnim.value
                            val s = 1f - p * 0.06f
                            scaleX = s
                            scaleY = s
                            alpha = 1f - p
                        }
                )
            }

            // Pixel App Drawer Overlay
            DrawerOverlay(
                isVisible = isDrawerVisible,
                isFullyOpen = isDrawerFullyOpen,
                drawerProgressProvider = { drawerAnim.value },
                focusSearchOnOpen = focusSearchOnOpen,
                apps = visibleDrawerApps,
                layout = layout,
                settings = settings,
                isDark = isDark,
                iconEngine = viewModel.iconEngine,
                getDisplayLabel = viewModel::getDisplayLabel,
                onLaunchApp = { app, hostView, rect ->
                    viewModel.launchApp(app, hostView, rect)
                },
                onLongPressApp = { app -> contextTargetApp = app to null },
                onOpenSettings = { activeSettingsPage = SettingsPage.MAIN },
                onCloseDrawer = {
                    scope.launch {
                        focusSearchOnOpen = false
                        drawerAnim.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                    }
                },
                onDragDrawerDelta = { deltaY ->
                    scope.launch {
                        val next = (drawerAnim.value - deltaY / (screenHeightPx * 0.42f)).coerceIn(0f, 1f)
                        drawerAnim.snapTo(next)
                    }
                },
                onDragDrawerEnd = { totalDragY ->
                    scope.launch {
                        val target = if (totalDragY > 100f || drawerAnim.value < 0.65f) 0f else 1f
                        if (target == 0f) focusSearchOnOpen = false
                        drawerAnim.animateTo(
                            target,
                            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                        )
                    }
                }
            )

            // Folder Expand Modal
            FolderModalOverlay(
                folder = activeFolder,
                appMap = appMap,
                iconEngine = viewModel.iconEngine,
                settings = settings,
                isDark = isDark,
                getDisplayLabel = viewModel::getDisplayLabel,
                onDismiss = { activeFolderId = null },
                onRename = { newTitle ->
                    activeFolder?.let { viewModel.renameFolder(it.id, newTitle) }
                },
                onLaunchApp = { app, hostView, rect ->
                    viewModel.launchApp(app, hostView, rect)
                },
                onRemoveAppFromFolder = { appKey ->
                    activeFolder?.let { viewModel.removeAppFromFolder(it.id, appKey) }
                },
                onRequestAddApp = {
                    activeFolder?.let { addAppToFolderId = it.id }
                }
            )

            // Pixel Settings & Wallpaper & Style Overlay
            AnimatedVisibility(
                visible = activeSettingsPage != null,
                enter = slideInVertically(
                    initialOffsetY = { it / 6 },
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut()
            ) {
                activeSettingsPage?.let { startPage ->
                    SettingsScreen(
                        initialPage = startPage,
                        settings = settings,
                        isDark = isDark,
                        isDefaultHome = isDefaultHome,
                        allApps = allApps,
                        iconPacks = iconPacks,
                        wallpaperSeeds = wallpaperSeeds,
                        wallpaperBackdrop = wallpaperBackdrop,
                        blurredBackdrop = blurredBackdrop,
                        getDisplayLabel = viewModel::getDisplayLabel,
                        onRequestDefaultHomeIntent = viewModel::openDefaultHomeSelector,
                        onRefreshDefaultHome = viewModel::refreshDefaultHomeStatus,
                        onRefreshIconPacks = viewModel::refreshIconPacks,
                        onSetThemeMode = viewModel::setThemeMode,
                        onSetPaletteSource = viewModel::setPaletteSource,
                        onSetPaletteStyle = viewModel::setPaletteStyle,
                        onSetSeedColor = viewModel::setSeedColor,
                        onSetIconShape = viewModel::setIconShape,
                        onSetIconThemeMode = viewModel::setIconThemeMode,
                        onSetIconScale = viewModel::setIconScale,
                        onSetActiveIconPack = viewModel::setActiveIconPack,
                        onSetGridSize = viewModel::setGridSize,
                        onSetShowHomeLabels = viewModel::setShowHomeLabels,
                        onSetShowDrawerLabels = viewModel::setShowDrawerLabels,
                        onSetShowAtAGlance = viewModel::setShowAtAGlance,
                        onSetShowWeather = viewModel::setShowWeather,
                        onSetWeatherCity = viewModel::setWeatherCity,
                        onSetShowSearchInDock = viewModel::setShowSearchInDock,
                        onSetShowSuggestedApps = viewModel::setShowSuggestedApps,
                        onSetSwipeDownNotifications = viewModel::setSwipeDownNotifications,
                        onUpdateGlass = viewModel::updateGlassDock,
                        onPickWallpaper = viewModel::pickWallpaperFromUri,
                        onClearCustomWallpaperBg = viewModel::clearCustomWallpaperBackground,
                        onToggleHiddenApp = viewModel::toggleHiddenApp,
                        onExportBackup = viewModel::exportLayoutJson,
                        onImportBackup = viewModel::importLayoutJson,
                        onResetLayout = viewModel::resetHomeLayout,
                        onOpenWidgetsSheet = { showAddWidgetSheet = true },
                        onClose = { activeSettingsPage = null }
                    )
                }
            }
        }

        // Bottom Sheets & Dialogs
        contextTargetApp?.let { (app, homeItem) ->
            val shortcuts = remember(app.key) { viewModel.getAppShortcuts(app) }
            AppActionSheet(
                app = app,
                displayLabel = viewModel.getDisplayLabel(app),
                shortcuts = shortcuts,
                isOnHomeGrid = homeItem != null,
                isInDock = app.key in layout.dockKeys,
                iconEngine = viewModel.iconEngine,
                settings = settings,
                isDark = isDark,
                onDismiss = { contextTargetApp = null },
                onLaunchShortcut = { viewModel.launchShortcut(it) },
                onAddToHome = {
                    viewModel.addAppToHome(app, currentHomePage)
                    scope.launch { drawerAnim.animateTo(0f) }
                },
                onRemoveFromHome = { homeItem?.let { viewModel.removeHomeItem(it.id) } },
                onMoveOnHome = { homeItem?.let { movingItemId = it.id } },
                onToggleDock = { viewModel.toggleDockApp(app.key) },
                onCustomize = { customizeTargetApp = app },
                onHideApp = { viewModel.toggleHiddenApp(app.key) },
                onAppInfo = { viewModel.openAppInfo(app) },
                onUninstall = { viewModel.requestUninstall(app) }
            )
        }

        customizeTargetApp?.let { app ->
            CustomizeAppDialog(
                app = app,
                currentLabel = viewModel.getDisplayLabel(app),
                hasCustomIcon = settings.customIconUriByKey.containsKey(app.key),
                onDismiss = { customizeTargetApp = null },
                onSaveLabel = { viewModel.setCustomAppLabel(app.key, it) },
                onPickCustomIcon = { uri -> viewModel.setCustomAppIconFromUri(app.key, uri) },
                onResetIcon = { viewModel.clearCustomAppIcon(app.key) }
            )
        }

        if (showHomeOptions) {
            HomeOptionsSheet(
                onDismiss = { showHomeOptions = false },
                onOpenWallpaperAndStyle = { activeSettingsPage = SettingsPage.WALLPAPER_STYLE },
                onOpenWidgets = { showAddWidgetSheet = true },
                onAddPage = viewModel::addPage,
                onOpenSettings = { activeSettingsPage = SettingsPage.MAIN }
            )
        }

        if (showAddWidgetSheet) {
            AddWidgetSheet(
                onDismiss = { showAddWidgetSheet = false },
                onSelectWidget = { widgetType ->
                    viewModel.addBuiltInWidget(widgetType, currentHomePage)
                }
            )
        }

        addAppToFolderId?.let { folderId ->
            AppPickerDialog(
                apps = allApps,
                getDisplayLabel = viewModel::getDisplayLabel,
                onDismiss = { addAppToFolderId = null },
                onPick = { app -> viewModel.addAppToFolder(folderId, app.key) }
            )
        }
    }
}
