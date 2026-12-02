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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.DragSession
import com.herlauncher.app.model.DragSource
import com.herlauncher.app.model.DropTarget
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.theme.HerLauncherTheme
import com.herlauncher.app.ui.components.AddWidgetSheet
import com.herlauncher.app.ui.components.AppActionSheet
import com.herlauncher.app.ui.components.AppPickerSheet
import com.herlauncher.app.ui.components.CustomizeAppSheet
import com.herlauncher.app.ui.components.DrawerOverlay
import com.herlauncher.app.ui.components.FloatingDragIcon
import com.herlauncher.app.ui.components.FolderActionSheet
import com.herlauncher.app.ui.components.FolderModalOverlay
import com.herlauncher.app.ui.components.HomeOptionsSheet
import com.herlauncher.app.ui.components.HomeScreen
import com.herlauncher.app.ui.components.WidgetActionSheet
import com.herlauncher.app.ui.screens.SettingsPage
import com.herlauncher.app.ui.screens.SettingsScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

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

private data class AppContextRequest(
    val app: AppInfo,
    val homeItem: HomeItem.AppShortcut?,
    val dockIndex: Int?,
    val folderId: String?
)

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
    val config = LocalConfiguration.current
    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }.coerceAtLeast(800f)
    val screenWidthPx = with(density) { config.screenWidthDp.dp.toPx() }.coerceAtLeast(400f)
    val dragThresholdPx = with(density) { 10.dp.toPx() }
    val hitSlopPx = with(density) { 16.dp.toPx() }
    val floatingHalfSizePx = with(density) { (56.dp * settings.iconScale * 1.18f).toPx() * 0.5f }
    val floatingLiftPx = with(density) { 26.dp.toPx() }

    val drawerAnim = remember { Animatable(0f) }
    var focusSearchOnOpen by remember { mutableStateOf(false) }

    var activeSettingsPage by remember { mutableStateOf<SettingsPage?>(null) }
    var showHomeOptions by remember { mutableStateOf(false) }
    var showAddWidgetSheet by remember { mutableStateOf(false) }
    var currentHomePage by remember { mutableIntStateOf(0) }

    var activeFolderId by remember { mutableStateOf<String?>(null) }
    var addAppToFolderId by remember { mutableStateOf<String?>(null) }

    var dragSession by remember { mutableStateOf<DragSession?>(null) }
    var rootWindowTopLeft by remember { mutableStateOf(Offset.Zero) }
    var gridBounds by remember { mutableStateOf<Rect?>(null) }
    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    var topRemoveBounds by remember { mutableStateOf<Rect?>(null) }
    var topInfoBounds by remember { mutableStateOf<Rect?>(null) }
    var topUninstallBounds by remember { mutableStateOf<Rect?>(null) }

    var contextTargetApp by remember { mutableStateOf<AppContextRequest?>(null) }
    var contextTargetFolder by remember { mutableStateOf<HomeItem.FolderItem?>(null) }
    var contextTargetWidget by remember { mutableStateOf<HomeItem.BuiltInWidget?>(null) }
    var customizeTargetApp by remember { mutableStateOf<AppInfo?>(null) }

    val activeFolder = remember(layout.items, activeFolderId) {
        layout.items.firstOrNull { it.id == activeFolderId } as? HomeItem.FolderItem
    }

    val activeDropTarget = remember(
        dragSession,
        gridBounds,
        dockBounds,
        topRemoveBounds,
        topInfoBounds,
        topUninstallBounds,
        layout,
        settings,
        currentHomePage
    ) {
        computeDropTarget(
            session = dragSession,
            gridBounds = gridBounds,
            dockBounds = dockBounds,
            topRemoveBounds = topRemoveBounds,
            topInfoBounds = topInfoBounds,
            topUninstallBounds = topUninstallBounds,
            layout = layout,
            dockCount = layout.dockKeys.count { appMap.containsKey(it) },
            settings = settings,
            currentPage = currentHomePage,
            hitSlopPx = hitSlopPx
        )
    }

    val onDragDelta: (Offset) -> Unit = { delta ->
        val cur = dragSession
        if (cur != null) {
            val nextPointer = cur.pointerRootOffset + delta
            val nextDist = cur.totalDragDistancePx + hypot(delta.x, delta.y)
            dragSession = cur.copy(
                pointerRootOffset = nextPointer,
                totalDragDistancePx = nextDist,
                hasEnteredDrag = cur.hasEnteredDrag || nextDist >= dragThresholdPx
            )
        }
    }

    val onDragCancel: () -> Unit = {
        dragSession = null
    }

    val onDragEnd: () -> Unit = {
        val session = dragSession
        val dropTarget = activeDropTarget
        dragSession = null

        if (session != null) {
            if (!session.hasEnteredDrag) {
                when (val src = session.source) {
                    is DragSource.Home -> when (val item = src.item) {
                        is HomeItem.AppShortcut -> {
                            val app = appMap[item.componentKey]
                            if (app != null) {
                                contextTargetApp = AppContextRequest(
                                    app = app,
                                    homeItem = item,
                                    dockIndex = null,
                                    folderId = null
                                )
                            }
                        }
                        is HomeItem.FolderItem -> contextTargetFolder = item
                        is HomeItem.BuiltInWidget -> contextTargetWidget = item
                    }
                    is DragSource.Dock -> {
                        contextTargetApp = AppContextRequest(
                            app = src.app,
                            homeItem = null,
                            dockIndex = src.index,
                            folderId = null
                        )
                    }
                    is DragSource.Drawer -> {
                        contextTargetApp = AppContextRequest(
                            app = src.app,
                            homeItem = null,
                            dockIndex = null,
                            folderId = null
                        )
                    }
                    is DragSource.Folder -> {
                        contextTargetApp = AppContextRequest(
                            app = src.app,
                            homeItem = null,
                            dockIndex = null,
                            folderId = src.folderId
                        )
                    }
                }
            } else {
                val draggedApp = session.app
                when (dropTarget) {
                    is DropTarget.TopRemove -> {
                        when (val src = session.source) {
                            is DragSource.Home -> viewModel.removeHomeItem(src.item.id)
                            is DragSource.Dock -> viewModel.removeFromDockAt(src.index)
                            is DragSource.Folder -> {
                                viewModel.removeAppFromFolder(src.folderId, src.app.key)
                                activeFolderId = null
                            }
                            is DragSource.Drawer -> Unit
                        }
                    }
                    is DropTarget.TopAppInfo -> {
                        draggedApp?.let { viewModel.openAppInfo(it) }
                    }
                    is DropTarget.TopUninstall -> {
                        draggedApp?.let { viewModel.requestUninstall(it) }
                    }
                    is DropTarget.DockSlot -> {
                        if (draggedApp != null) {
                            when (val src = session.source) {
                                is DragSource.Home -> {
                                    viewModel.dropAppInDock(
                                        appKey = draggedApp.key,
                                        targetSlot = dropTarget.index,
                                        fromHomeItemId = src.item.id
                                    )
                                }
                                is DragSource.Dock -> {
                                    viewModel.dropAppInDock(
                                        appKey = draggedApp.key,
                                        targetSlot = dropTarget.index,
                                        fromDockIndex = src.index
                                    )
                                }
                                is DragSource.Folder -> {
                                    viewModel.dropAppInDock(
                                        appKey = draggedApp.key,
                                        targetSlot = dropTarget.index,
                                        fromFolderId = src.folderId
                                    )
                                    activeFolderId = null
                                }
                                is DragSource.Drawer -> {
                                    viewModel.dropAppInDock(
                                        appKey = draggedApp.key,
                                        targetSlot = dropTarget.index
                                    )
                                    scope.launch {
                                        focusSearchOnOpen = false
                                        drawerAnim.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    is DropTarget.HomeCell,
                    is DropTarget.MergeIntoFolder,
                    is DropTarget.AddToFolder -> {
                        val (page, row, col) = when (dropTarget) {
                            is DropTarget.HomeCell -> Triple(dropTarget.page, dropTarget.row, dropTarget.col)
                            is DropTarget.MergeIntoFolder -> Triple(dropTarget.page, dropTarget.row, dropTarget.col)
                            is DropTarget.AddToFolder -> Triple(dropTarget.page, dropTarget.row, dropTarget.col)
                            else -> Triple(currentHomePage, 0, 0)
                        }
                        val mergeTargetId = (dropTarget as? DropTarget.MergeIntoFolder)?.targetItemId
                        val addToFolderId = (dropTarget as? DropTarget.AddToFolder)?.folderId

                        when (val src = session.source) {
                            is DragSource.Home -> {
                                viewModel.moveHomeItem(src.item.id, page, row, col)
                            }
                            is DragSource.Dock -> {
                                viewModel.dropDockAppOnHome(
                                    dockIndex = src.index,
                                    page = page,
                                    row = row,
                                    col = col,
                                    mergeTargetId = mergeTargetId,
                                    addToFolderId = addToFolderId
                                )
                            }
                            is DragSource.Folder -> {
                                viewModel.dropFolderAppOnHome(
                                    folderId = src.folderId,
                                    appKey = src.app.key,
                                    page = page,
                                    row = row,
                                    col = col,
                                    mergeTargetId = mergeTargetId,
                                    addToFolderId = addToFolderId
                                )
                                activeFolderId = null
                            }
                            is DragSource.Drawer -> {
                                viewModel.dropDrawerAppOnHome(
                                    appKey = src.app.key,
                                    page = page,
                                    row = row,
                                    col = col,
                                    mergeTargetId = mergeTargetId,
                                    addToFolderId = addToFolderId
                                )
                                scope.launch {
                                    focusSearchOnOpen = false
                                    drawerAnim.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                        }
                    }
                    null -> Unit
                }
            }
        }
    }

    LaunchedEffect(homeTrigger) {
        if (homeTrigger > 0) {
            activeSettingsPage = null
            showHomeOptions = false
            showAddWidgetSheet = false
            activeFolderId = null
            addAppToFolderId = null
            dragSession = null
            contextTargetApp = null
            contextTargetFolder = null
            contextTargetWidget = null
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

        val isDragging = dragSession?.hasEnteredDrag == true
        val isDraggingFromDrawer = isDragging && dragSession?.source is DragSource.Drawer
        val isDraggingFromFolder = isDragging && dragSession?.source is DragSource.Folder
        val isDrawerOpen by remember { derivedStateOf { drawerAnim.value > 0.5f && !isDraggingFromDrawer } }
        val isDrawerVisible by remember { derivedStateOf { drawerAnim.value > 0.01f || dragSession?.source is DragSource.Drawer } }
        val isDrawerFullyOpen by remember { derivedStateOf { drawerAnim.value > 0.96f } }
        val isHomeVisible by remember { derivedStateOf { drawerAnim.value < 0.985f || dragSession != null } }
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
                contextTargetWidget != null ||
                contextTargetFolder != null ||
                contextTargetApp != null ||
                addAppToFolderId != null ||
                activeFolder != null ||
                showAddWidgetSheet ||
                showHomeOptions ||
                dragSession != null ||
                activeSettingsPage != null ||
                isDrawerPartiallyActive
        ) {
            when {
                customizeTargetApp != null -> customizeTargetApp = null
                contextTargetWidget != null -> contextTargetWidget = null
                contextTargetFolder != null -> contextTargetFolder = null
                contextTargetApp != null -> contextTargetApp = null
                addAppToFolderId != null -> addAppToFolderId = null
                activeFolder != null -> activeFolderId = null
                showAddWidgetSheet -> showAddWidgetSheet = false
                showHomeOptions -> showHomeOptions = false
                dragSession != null -> dragSession = null
                activeSettingsPage != null -> activeSettingsPage = null
                isDrawerPartiallyActive -> scope.launch {
                    focusSearchOnOpen = false
                    drawerAnim.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { rootWindowTopLeft = it.boundsInWindow().topLeft }
        ) {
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
                    dragSession = dragSession,
                    activeDropTarget = activeDropTarget,
                    onRegisterGridBounds = { gridBounds = it },
                    onRegisterDockBounds = { dockBounds = it },
                    onRegisterTopBarBounds = { remove, info, uninstall ->
                        topRemoveBounds = remove
                        topInfoBounds = info
                        topUninstallBounds = uninstall
                    },
                    onDragStartHomeItem = { item, app, startOffset ->
                        dragSession = DragSession(
                            source = DragSource.Home(item),
                            app = app,
                            homeItem = item,
                            pointerRootOffset = startOffset,
                            startRootOffset = startOffset
                        )
                    },
                    onDragStartDockApp = { idx, app, startOffset ->
                        dragSession = DragSession(
                            source = DragSource.Dock(idx, app),
                            app = app,
                            homeItem = null,
                            pointerRootOffset = startOffset,
                            startRootOffset = startOffset
                        )
                    },
                    onDragDelta = onDragDelta,
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel,
                    getDisplayLabel = viewModel::getDisplayLabel,
                    onLaunchApp = { app, hostView, rect ->
                        viewModel.launchApp(app, hostView, rect)
                    },
                    onOpenFolder = { folder -> activeFolderId = folder.id },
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
                    screenWidthPx = screenWidthPx,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = if (isDraggingFromDrawer) 0f else drawerAnim.value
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
                hiddenForDragOut = isDraggingFromDrawer,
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
                onDragStartApp = { app, startOffset ->
                    dragSession = DragSession(
                        source = DragSource.Drawer(app),
                        app = app,
                        homeItem = null,
                        pointerRootOffset = startOffset,
                        startRootOffset = startOffset
                    )
                },
                onDragApp = onDragDelta,
                onDragEndApp = onDragEnd,
                onDragCancelApp = onDragCancel,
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
                hiddenDuringDrag = isDraggingFromFolder,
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
                onDragAppStart = { app, startOffset ->
                    activeFolder?.let { folder ->
                        dragSession = DragSession(
                            source = DragSource.Folder(folder.id, app),
                            app = app,
                            homeItem = null,
                            pointerRootOffset = startOffset,
                            startRootOffset = startOffset
                        )
                    }
                },
                onDragApp = onDragDelta,
                onDragAppEnd = onDragEnd,
                onDragAppCancel = onDragCancel,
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

            // Floating Icon Overlay following user's finger during drag
            val activeSession = dragSession
            if (activeSession != null && activeSession.hasEnteredDrag) {
                val localOffset = activeSession.pointerRootOffset - rootWindowTopLeft
                val floatingLabel = when {
                    activeSession.app != null -> viewModel.getDisplayLabel(activeSession.app)
                    activeSession.homeItem is HomeItem.FolderItem -> activeSession.homeItem.title.ifBlank { "Папка" }
                    activeSession.homeItem is HomeItem.BuiltInWidget -> activeSession.homeItem.widgetType.title
                    else -> ""
                }
                FloatingDragIcon(
                    app = activeSession.app,
                    label = floatingLabel,
                    iconEngine = viewModel.iconEngine,
                    settings = settings,
                    isDark = isDark,
                    modifier = Modifier.offset {
                        IntOffset(
                            (localOffset.x - floatingHalfSizePx).roundToInt(),
                            (localOffset.y - floatingHalfSizePx - floatingLiftPx).roundToInt()
                        )
                    }
                )
            }
        }

        // Bottom Sheets
        contextTargetApp?.let { req ->
            val shortcuts = remember(req.app.key) { viewModel.getAppShortcuts(req.app) }
            AppActionSheet(
                app = req.app,
                displayLabel = viewModel.getDisplayLabel(req.app),
                shortcuts = shortcuts,
                isOnHomeGrid = req.homeItem != null,
                isInDock = req.app.key in layout.dockKeys,
                folderContextId = req.folderId,
                iconEngine = viewModel.iconEngine,
                settings = settings,
                isDark = isDark,
                onDismiss = { contextTargetApp = null },
                onLaunchShortcut = { viewModel.launchShortcut(it) },
                onAddToHome = {
                    viewModel.addAppToHome(req.app, currentHomePage)
                    scope.launch { drawerAnim.animateTo(0f) }
                },
                onRemoveFromHome = {
                    req.homeItem?.let { viewModel.removeHomeItem(it.id) }
                },
                onRemoveFromFolder = {
                    req.folderId?.let { fId ->
                        viewModel.removeAppFromFolder(fId, req.app.key)
                    }
                },
                onToggleDock = { viewModel.toggleDockApp(req.app.key) },
                onCustomize = { customizeTargetApp = req.app },
                onHideApp = { viewModel.toggleHiddenApp(req.app.key) },
                onAppInfo = { viewModel.openAppInfo(req.app) },
                onUninstall = { viewModel.requestUninstall(req.app) }
            )
        }

        contextTargetFolder?.let { folder ->
            FolderActionSheet(
                folder = folder,
                onDismiss = { contextTargetFolder = null },
                onOpen = { activeFolderId = folder.id },
                onRename = { newName -> viewModel.renameFolder(folder.id, newName) },
                onRemove = { viewModel.removeHomeItem(folder.id) }
            )
        }

        contextTargetWidget?.let { widget ->
            WidgetActionSheet(
                widget = widget,
                onDismiss = { contextTargetWidget = null },
                onRemove = { viewModel.removeHomeItem(widget.id) }
            )
        }

        customizeTargetApp?.let { app ->
            CustomizeAppSheet(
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
            AppPickerSheet(
                apps = allApps,
                getDisplayLabel = viewModel::getDisplayLabel,
                onDismiss = { addAppToFolderId = null },
                onPick = { app -> viewModel.addAppToFolder(folderId, app.key) }
            )
        }
    }
}

private fun Rect.inflateForHit(slop: Float): Rect = Rect(
    left = left - slop * 0.4f,
    top = top - slop,
    right = right + slop * 0.4f,
    bottom = bottom + slop
)

private fun computeDropTarget(
    session: DragSession?,
    gridBounds: Rect?,
    dockBounds: Rect?,
    topRemoveBounds: Rect?,
    topInfoBounds: Rect?,
    topUninstallBounds: Rect?,
    layout: LauncherLayout,
    dockCount: Int,
    settings: LauncherSettings,
    currentPage: Int,
    hitSlopPx: Float
): DropTarget? {
    if (session == null || !session.hasEnteredDrag) return null
    val p = session.pointerRootOffset

    if (session.app != null && !session.app.isSystemApp &&
        topUninstallBounds?.inflateForHit(hitSlopPx)?.contains(p) == true
    ) {
        return DropTarget.TopUninstall
    }
    if (session.app != null &&
        topInfoBounds?.inflateForHit(hitSlopPx)?.contains(p) == true
    ) {
        return DropTarget.TopAppInfo
    }
    if (topRemoveBounds?.inflateForHit(hitSlopPx)?.contains(p) == true) {
        return DropTarget.TopRemove
    }

    if (session.app != null && dockBounds != null) {
        val dockHitRect = dockBounds.inflateForHit(hitSlopPx)
        if (dockHitRect.contains(p)) {
            val targetCount = if (session.source is DragSource.Dock) {
                dockCount.coerceIn(1, 5)
            } else {
                (dockCount + 1).coerceIn(1, 5)
            }
            val fraction = ((p.x - dockBounds.left) / dockBounds.width.coerceAtLeast(1f)).coerceIn(0f, 0.9999f)
            val slot = (fraction * targetCount).toInt().coerceIn(0, targetCount - 1)
            return DropTarget.DockSlot(slot)
        }
    }

    if (gridBounds != null && gridBounds.width > 0f && gridBounds.height > 0f) {
        val gridHitRect = Rect(
            left = gridBounds.left - hitSlopPx,
            top = gridBounds.top - hitSlopPx * 0.5f,
            right = gridBounds.right + hitSlopPx,
            bottom = gridBounds.bottom + hitSlopPx * 0.5f
        )
        if (gridHitRect.contains(p)) {
            val cols = settings.gridColumns.coerceAtLeast(1)
            val rows = settings.gridRows.coerceAtLeast(1)
            val col = (((p.x - gridBounds.left) / gridBounds.width) * cols).toInt().coerceIn(0, cols - 1)
            val row = (((p.y - gridBounds.top) / gridBounds.height) * rows).toInt().coerceIn(0, rows - 1)

            val draggedHomeId = (session.source as? DragSource.Home)?.item?.id
            val isDraggingSingleApp = session.app != null &&
                session.homeItem !is HomeItem.FolderItem &&
                session.homeItem !is HomeItem.BuiltInWidget

            if (isDraggingSingleApp) {
                val occupant = layout.items.firstOrNull {
                    it.id != draggedHomeId &&
                        it.page == currentPage &&
                        row in it.row until (it.row + it.spanY) &&
                        col in it.col until (it.col + it.spanX)
                }
                when (occupant) {
                    is HomeItem.FolderItem -> {
                        val originFolderId = (session.source as? DragSource.Folder)?.folderId
                        if (occupant.id != originFolderId) {
                            return DropTarget.AddToFolder(occupant.id, currentPage, row, col)
                        }
                    }
                    is HomeItem.AppShortcut -> {
                        if (occupant.componentKey != session.app?.key) {
                            return DropTarget.MergeIntoFolder(occupant.id, currentPage, row, col)
                        }
                    }
                    else -> Unit
                }
            }
            return DropTarget.HomeCell(currentPage, row, col)
        }
    }

    return null
}
