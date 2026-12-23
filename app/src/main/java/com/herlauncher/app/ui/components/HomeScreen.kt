package com.herlauncher.app.ui.components

import android.appwidget.AppWidgetHostView
import android.graphics.Rect
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import com.herlauncher.app.data.DeviceHealthSnapshot
import com.herlauncher.app.data.MediaPlaybackState
import com.herlauncher.app.data.SystemWidgetController
import com.herlauncher.app.data.WeatherState
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.DoubleTapAction
import com.herlauncher.app.model.DragSession
import com.herlauncher.app.model.DragSource
import com.herlauncher.app.model.DropTarget
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.PageTransitionStyle
import com.herlauncher.app.model.SwipeDownAction
import com.herlauncher.app.service.AppNotificationBadge
import com.herlauncher.app.model.computeDragEdgeDirection
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    layout: LauncherLayout,
    appMap: Map<String, AppInfo>,
    notificationBadges: Map<String, AppNotificationBadge>,
    systemWidgetController: SystemWidgetController,
    settings: LauncherSettings,
    isDark: Boolean,
    weather: WeatherState?,
    mediaState: MediaPlaybackState,
    torchEnabled: Boolean,
    torchAvailable: Boolean,
    deviceSnapshot: DeviceHealthSnapshot,
    blurredBackdrop: ImageBitmap?,
    iconEngine: IconEngine,
    dragSession: DragSession?,
    activeDropTarget: DropTarget?,
    resizingItemId: String?,
    goToHomePageTick: Int,
    onResizeWidget: (String, Int, Int) -> Unit,
    onFinishResize: () -> Unit,
    onRegisterGridBounds: (androidx.compose.ui.geometry.Rect) -> Unit,
    onRegisterDockBounds: (androidx.compose.ui.geometry.Rect) -> Unit,
    onRegisterTopBarBounds: (remove: androidx.compose.ui.geometry.Rect?, info: androidx.compose.ui.geometry.Rect?, uninstall: androidx.compose.ui.geometry.Rect?) -> Unit,
    onDragStartHomeItem: (HomeItem, AppInfo?, Offset) -> Unit,
    onDragStartDockApp: (Int, AppInfo, Offset) -> Unit,
    onDragStartDockFolder: (Int, HomeItem.FolderItem, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    getDisplayLabel: (AppInfo) -> String,
    onLaunchApp: (AppInfo, View, Rect?) -> Unit,
    onLaunchPinnedShortcut: (HomeItem.PinnedShortcut, Rect?) -> Unit,
    onSwipeUpApp: (AppInfo) -> Unit,
    onOpenFolder: (HomeItem.FolderItem) -> Unit,
    onUpdateQuickNote: (String, String) -> Unit,
    onUpdateSmartNote: (String) -> Unit,
    onToggleTorch: () -> Unit,
    onOpenInternet: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenVolume: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit,
    onOpenPlayerApp: () -> Unit,
    onRefreshWeather: () -> Unit = {},
    onLongPressEmptySpace: () -> Unit,
    onDoubleTapEmptySpace: () -> Unit,
    onOpenSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
    onOpenAiAssistant: () -> Unit = {},
    onOpenStyle: () -> Unit,
    onOpenSettings: () -> Unit,
    onDragDrawerDelta: (Float) -> Unit,
    onDragDrawerEnd: (Float) -> Unit,
    onSwipeDownAction: () -> Unit,
    currentPageChanged: (Int) -> Unit,
    onScrollPositionChanged: (Float) -> Unit,
    screenWidthPx: Float,
    modifier: Modifier = Modifier,
    wallpaperBackdrop: ImageBitmap? = null
) {
    val isDragging = dragSession != null && dragSession.hasEnteredDrag
    val smartOffset = if (settings.enableSmartFeedPage) 1 else 0
    val desktopPageCount = if (isDragging) (layout.pageCount + 1).coerceAtMost(6) else layout.pageCount.coerceAtLeast(1)
    val totalPages = smartOffset + desktopPageCount
    val safeMainPage = settings.homeMainPage.coerceIn(0, (desktopPageCount - 1).coerceAtLeast(0))

    val pagerState = rememberPagerState(
        initialPage = (smartOffset + safeMainPage).coerceIn(0, totalPages - 1),
        pageCount = { totalPages }
    )

    LaunchedEffect(pagerState.currentPage, smartOffset) {
        currentPageChanged(pagerState.currentPage - smartOffset)
    }

    LaunchedEffect(pagerState, smartOffset) {
        androidx.compose.runtime.snapshotFlow {
            pagerState.currentPage + pagerState.currentPageOffsetFraction - smartOffset
        }.collect { onScrollPositionChanged(it) }
    }

    LaunchedEffect(goToHomePageTick) {
        if (goToHomePageTick > 0) {
            val target = (smartOffset + safeMainPage).coerceIn(0, totalPages - 1)
            if (pagerState.currentPage != target) {
                pagerState.animateScrollToPage(target)
            }
        }
    }

    val density = LocalDensity.current
    val latestPointerX by rememberUpdatedState(dragSession?.pointerRootOffset?.x)
    val edgeThresholdPx = with(density) { 52.dp.toPx() }
    LaunchedEffect(isDragging, totalPages, smartOffset, screenWidthPx) {
        if (!isDragging) return@LaunchedEffect
        var activeEdge = 0
        var edgeEnteredAtMs = 0L
        while (true) {
            val cur = pagerState.currentPage
            val desiredEdge = computeDragEdgeDirection(
                pointerX = latestPointerX,
                screenWidthPx = screenWidthPx,
                edgeThresholdPx = edgeThresholdPx,
                currentPage = cur,
                smartOffset = smartOffset,
                totalPages = totalPages
            )
            val now = android.os.SystemClock.uptimeMillis()
            if (desiredEdge != activeEdge) {
                activeEdge = desiredEdge
                edgeEnteredAtMs = now
            } else if (activeEdge != 0 && !pagerState.isScrollInProgress && (now - edgeEnteredAtMs) >= 420L) {
                val targetPage = (cur + activeEdge).coerceIn(smartOffset, totalPages - 1)
                if (targetPage != cur) {
                    pagerState.animateScrollToPage(targetPage)
                    edgeEnteredAtMs = android.os.SystemClock.uptimeMillis() + 180L
                }
            }
            delay(32L)
        }
    }

    val dockEntries = remember(layout.dockKeys, layout.dockFolders, appMap) {
        layout.dockKeys.mapNotNull { key ->
            if (LauncherLayout.isDockFolderKey(key)) {
                layout.dockFolders[key]?.let { DockSlotEntry.Folder(it) }
            } else {
                appMap[key]?.let { DockSlotEntry.App(it) }
            }
        }
    }

    val draggedHomeId = (dragSession?.source as? DragSource.Home)?.item?.id
    val draggedDockIdx = when (val src = dragSession?.source) {
        is DragSource.Dock -> src.index
        is DragSource.DockFolder -> src.index
        else -> null
    }
    val hoveredDockSlot = (activeDropTarget as? DropTarget.DockSlot)?.index
    val onDesktopPage = pagerState.currentPage >= smartOffset

    val minPage = if (settings.enableSmartFeedPage) -1f else 0f
    val maxPage = (layout.pageCount - 1).coerceAtLeast(0).toFloat()
    val centerPage = (minPage + maxPage) * 0.5f
    val halfSpan = ((maxPage - minPage) * 0.5f).coerceAtLeast(1f)
    val effectiveBackdrop = wallpaperBackdrop
    val parallaxOffsetPx by androidx.compose.runtime.remember(
        effectiveBackdrop,
        settings.useCustomWallpaperBackground,
        settings.wallpaperParallax,
        maxPage,
        minPage,
        smartOffset,
        screenWidthPx
    ) {
        androidx.compose.runtime.derivedStateOf {
            if (effectiveBackdrop == null || !settings.useCustomWallpaperBackground || settings.wallpaperParallax <= 0.01f) {
                0f
            } else {
                val scrollPos = pagerState.currentPage - smartOffset
                val normalizedParallax = ((scrollPos - centerPage) / halfSpan).coerceIn(-1f, 1f)
                normalizedParallax * screenWidthPx * 0.042f * settings.wallpaperParallax.coerceIn(0f, 1f)
            }
        }
    }

    val debugCellPx = with(density) { 16.dp.toPx() }
    val gridPadHPx = with(density) { 12.dp.toPx() }
    val gridPadVPx = with(density) { 6.dp.toPx() }
    var bgBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }

    Box(modifier = modifier.fillMaxSize()) {
        if (settings.debugCheckerboard) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        val b = coords.boundsInWindow()
                        if (b != bgBounds) bgBounds = b
                    }
            ) {
                if (bgBounds != androidx.compose.ui.geometry.Rect.Zero) {
                    drawDebugCheckerboard(windowBounds = bgBounds, cellSizePx = debugCellPx)
                }
            }
        }

        val hasActiveDrag = dragSession != null
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(settings.swipeDownAction, hasActiveDrag, resizingItemId, onDesktopPage) {
                if (hasActiveDrag || resizingItemId != null || !onDesktopPage) return@pointerInput
                var totalDragY = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDragY = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        totalDragY += dragAmount
                        if (totalDragY < 0f) {
                            onDragDrawerDelta(dragAmount)
                        }
                    },
                    onDragEnd = {
                        if (totalDragY > 110f && settings.swipeDownAction != SwipeDownAction.NONE) {
                            onSwipeDownAction()
                        } else {
                            onDragDrawerEnd(totalDragY)
                        }
                    },
                    onDragCancel = { onDragDrawerEnd(0f) }
                )
            }
            .then(if (settings.hideStatusBar) Modifier else Modifier.statusBarsPadding())
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar: At a Glance / Pixel Drag Action Bar / Widget Resize Bar
            androidx.compose.animation.AnimatedVisibility(
                visible = onDesktopPage || isDragging || resizingItemId != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isDragging && resizingItemId == null && settings.showAtAGlance,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(6.dp))
                            AtAGlanceWidget(
                                weather = weather,
                                showWeather = settings.showWeatherInAtAGlance,
                                showMedia = settings.showMediaInHeader,
                                mediaState = mediaState,
                                headerStyle = settings.homeHeaderStyle,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onOpenPlayer = onOpenPlayerApp,
                                onWallpaperSurface = true,
                                settings = settings,
                                isDark = isDark,
                                wallpaperBackdrop = effectiveBackdrop,
                                blurredBackdrop = blurredBackdrop,
                                parallaxOffsetPx = parallaxOffsetPx
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = isDragging,
                        enter = slideInVertically { -it / 2 } + fadeIn(),
                        exit = slideOutVertically { -it / 2 } + fadeOut()
                    ) {
                        TopDragActionBar(
                            draggedApp = dragSession?.app,
                            activeDropTarget = activeDropTarget,
                            onBoundsChanged = onRegisterTopBarBounds
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = resizingItemId != null && !isDragging,
                        enter = slideInVertically { -it / 2 } + fadeIn(),
                        exit = slideOutVertically { -it / 2 } + fadeOut()
                    ) {
                        val item = layout.items.firstOrNull { it.id == resizingItemId }
                        if (item != null) {
                            WidgetResizeTopBar(
                                spanX = item.spanX,
                                spanY = item.spanY,
                                maxCols = settings.gridColumns,
                                maxRows = settings.gridRows,
                                onChangeSize = { sx, sy -> onResizeWidget(item.id, sx, sy) },
                                onDone = onFinishResize
                            )
                        }
                    }
                }
            }

            // Smart Feed (-1) + Desktop Pages
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = dragSession == null && resizingItemId == null,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        val b = coords.boundsInWindow()
                        if (b.width > gridPadHPx * 2f && b.height > gridPadVPx * 2f) {
                            onRegisterGridBounds(
                                androidx.compose.ui.geometry.Rect(
                                    left = b.left + gridPadHPx,
                                    top = b.top + gridPadVPx,
                                    right = b.right - gridPadHPx,
                                    bottom = b.bottom - gridPadVPx
                                )
                            )
                        }
                    }
            ) { pagerIndex ->
                if (settings.enableSmartFeedPage && pagerIndex == 0) {
                    SmartFeedPage(
                        layout = layout,
                        appMap = appMap,
                        notificationBadges = notificationBadges,
                        settings = settings,
                        isDark = isDark,
                        weather = weather,
                        mediaState = mediaState,
                        torchEnabled = torchEnabled,
                        torchAvailable = torchAvailable,
                        deviceSnapshot = deviceSnapshot,
                        iconEngine = iconEngine,
                        getDisplayLabel = getDisplayLabel,
                        onToggleTorch = onToggleTorch,
                        onOpenInternet = onOpenInternet,
                        onOpenBluetooth = onOpenBluetooth,
                        onOpenVolume = onOpenVolume,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrev = onSkipPrev,
                        onOpenPlayerApp = onOpenPlayerApp,
                        onUpdateSmartNote = onUpdateSmartNote,
                        onLaunchApp = onLaunchApp,
                        onOpenStyle = onOpenStyle,
                        onOpenSettings = onOpenSettings,
                        wallpaperBackdrop = effectiveBackdrop,
                        blurredBackdrop = blurredBackdrop,
                        parallaxOffsetPx = parallaxOffsetPx
                    )
                } else {
                    val homePageIndex = pagerIndex - smartOffset

                    val pageItems = remember(layout.items, homePageIndex) {
                        layout.items.filter { it.page == homePageIndex }
                    }

                    val hoverCell = when {
                        activeDropTarget is DropTarget.HomeCell && activeDropTarget.page == homePageIndex ->
                            activeDropTarget.row to activeDropTarget.col
                        else -> null
                    }
                    val mergeTargetId = if (activeDropTarget is DropTarget.MergeIntoFolder && activeDropTarget.page == homePageIndex) {
                        activeDropTarget.targetItemId
                    } else null
                    val folderDropTargetId = if (activeDropTarget is DropTarget.AddToFolder && activeDropTarget.page == homePageIndex) {
                        activeDropTarget.folderId
                    } else null

                    val draggedHomeItem = (dragSession?.source as? DragSource.Home)?.item
                    val draggedSpanX = draggedHomeItem?.spanX?.coerceIn(1, settings.gridColumns) ?: 1
                    val draggedSpanY = draggedHomeItem?.spanY?.coerceIn(1, settings.gridRows) ?: 1

                    HomeGridPage(
                        items = pageItems,
                        cols = settings.gridColumns,
                        rows = settings.gridRows,
                        appMap = appMap,
                        notificationBadges = notificationBadges,
                        systemWidgetController = systemWidgetController,
                        iconEngine = iconEngine,
                        settings = settings,
                        isDark = isDark,
                        weather = weather,
                        mediaState = mediaState,
                        torchEnabled = torchEnabled,
                        torchAvailable = torchAvailable,
                        draggedHomeId = if (isDragging) draggedHomeId else null,
                        hoverSpanX = draggedSpanX,
                        hoverSpanY = draggedSpanY,
                        resizingItemId = resizingItemId,
                        hoverCell = hoverCell,
                        mergeTargetId = mergeTargetId,
                        folderDropTargetId = folderDropTargetId,
                        onGridPositioned = {},
                        getDisplayLabel = getDisplayLabel,
                        onLaunchApp = onLaunchApp,
                        onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                        onSwipeUpApp = onSwipeUpApp,
                        onDragStartItem = onDragStartHomeItem,
                        onDrag = onDragDelta,
                        onDragEnd = onDragEnd,
                        onDragCancel = onDragCancel,
                        onOpenFolder = onOpenFolder,
                        onUpdateQuickNote = onUpdateQuickNote,
                        onRefreshWeather = onRefreshWeather,
                        onOpenSettings = onOpenSettings,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrev = onSkipPrev,
                        onOpenPlayerApp = onOpenPlayerApp,
                        onToggleTorch = onToggleTorch,
                        onOpenInternet = onOpenInternet,
                        onOpenBluetooth = onOpenBluetooth,
                        onOpenVolume = onOpenVolume,
                        onTapEmpty = { if (resizingItemId != null) onFinishResize() },
                        onDoubleTapEmpty = onDoubleTapEmptySpace,
                        onLongPressEmpty = onLongPressEmptySpace,
                        wallpaperBackdrop = effectiveBackdrop,
                        blurredBackdrop = blurredBackdrop,
                        parallaxOffsetPx = parallaxOffsetPx,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val rawOffset = (pagerState.currentPage - pagerIndex) + pagerState.currentPageOffsetFraction
                                val absOffset = rawOffset.absoluteValue.coerceIn(0f, 1f)
                                when (settings.pageTransitionStyle) {
                                    PageTransitionStyle.NONE -> Unit
                                    PageTransitionStyle.DEPTH -> {
                                        val pageScale = lerp(0.92f, 1f, 1f - absOffset)
                                        scaleX = pageScale
                                        scaleY = pageScale
                                        alpha = lerp(0.55f, 1f, 1f - absOffset)
                                    }
                                    PageTransitionStyle.CUBE -> {
                                        cameraDistance = 18f * density.density
                                        transformOrigin = TransformOrigin(if (rawOffset >= 0f) 1f else 0f, 0.5f)
                                        rotationY = (-rawOffset * 38f).coerceIn(-45f, 45f)
                                        alpha = lerp(0.45f, 1f, 1f - absOffset * 0.7f)
                                    }
                                    PageTransitionStyle.CAROUSEL -> {
                                        cameraDistance = 16f * density.density
                                        transformOrigin = TransformOrigin.Center
                                        rotationY = (-rawOffset * 22f).coerceIn(-28f, 28f)
                                        val pageScale = lerp(0.84f, 1f, 1f - absOffset)
                                        scaleX = pageScale
                                        scaleY = pageScale
                                        alpha = lerp(0.45f, 1f, 1f - absOffset * 0.8f)
                                    }
                                    PageTransitionStyle.STACK -> {
                                        if (rawOffset > 0f) {
                                            translationX = rawOffset * size.width * 0.52f
                                            val pageScale = lerp(0.86f, 1f, 1f - absOffset)
                                            scaleX = pageScale
                                            scaleY = pageScale
                                            alpha = lerp(0.28f, 1f, 1f - absOffset)
                                        }
                                    }
                                }
                            }
                    )
                }
            }

            // Animated Page Dots (shows home indicator for main page when > 1 desktop page)
            androidx.compose.animation.AnimatedVisibility(
                visible = onDesktopPage && totalPages > 1,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(desktopPageCount) { idx ->
                        val active = idx == (pagerState.currentPage - smartOffset)
                        val isMain = idx == safeMainPage
                        val width by animateDpAsState(
                            targetValue = when {
                                active -> 20.dp
                                isMain -> 10.dp
                                else -> 7.dp
                            },
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                            label = "page_dot_w"
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(7.dp)
                                .width(width)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else Color.White.copy(alpha = if (isMain) 0.72f else 0.40f)
                                )
                        )
                    }
                }
            }

            // Frosted / Liquid Glass Bottom Dock
            androidx.compose.animation.AnimatedVisibility(
                visible = onDesktopPage || isDragging,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                GlassBottomDock(
                    dockEntries = dockEntries,
                    appMap = appMap,
                    notificationBadges = notificationBadges,
                    settings = settings,
                    isDark = isDark,
                    blurredBackdrop = blurredBackdrop,
                    iconEngine = iconEngine,
                    draggedDockIndex = if (isDragging) draggedDockIdx else null,
                    hoveredDockSlot = hoveredDockSlot,
                    onDockRowPositioned = onRegisterDockBounds,
                    getDisplayLabel = getDisplayLabel,
                    onLaunchApp = onLaunchApp,
                    onSwipeUpApp = onSwipeUpApp,
                    onOpenFolder = onOpenFolder,
                    onDockDragStartApp = onDragStartDockApp,
                    onDockDragStartFolder = onDragStartDockFolder,
                    onDockDrag = onDragDelta,
                    onDockDragEnd = onDragEnd,
                    onDockDragCancel = onDragCancel,
                    onOpenSearch = onOpenSearch,
                    onVoiceSearch = onVoiceSearch,
                    onOpenAiAssistant = onOpenAiAssistant,
                    onOpenStyle = onOpenStyle,
                    onOpenSettings = onOpenSettings,
                    wallpaperBackdrop = effectiveBackdrop,
                    parallaxOffsetPx = parallaxOffsetPx
                )
            }
        }
        }
    }
}

@Composable
private fun WidgetResizeTopBar(
    spanX: Int,
    spanY: Int,
    maxCols: Int,
    maxRows: Int,
    onChangeSize: (Int, Int) -> Unit,
    onDone: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerHigh.copy(alpha = 0.94f),
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Ш:", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                IconButton(
                    onClick = { if (spanX > 1) onChangeSize(spanX - 1, spanY) },
                    enabled = spanX > 1,
                    modifier = Modifier.size(30.dp)
                ) { Icon(Icons.Outlined.Remove, contentDescription = null, modifier = Modifier.size(16.dp)) }
                Text("$spanX", style = MaterialTheme.typography.titleSmall)
                IconButton(
                    onClick = { if (spanX < maxCols) onChangeSize(spanX + 1, spanY) },
                    enabled = spanX < maxCols,
                    modifier = Modifier.size(30.dp)
                ) { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("В:", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                IconButton(
                    onClick = { if (spanY > 1) onChangeSize(spanX, spanY - 1) },
                    enabled = spanY > 1,
                    modifier = Modifier.size(30.dp)
                ) { Icon(Icons.Outlined.Remove, contentDescription = null, modifier = Modifier.size(16.dp)) }
                Text("$spanY", style = MaterialTheme.typography.titleSmall)
                IconButton(
                    onClick = { if (spanY < maxRows) onChangeSize(spanX, spanY + 1) },
                    enabled = spanY < maxRows,
                    modifier = Modifier.size(30.dp)
                ) { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
            }

            Surface(
                shape = CircleShape,
                color = scheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onDone)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(16.dp))
                    Text("Готово", style = MaterialTheme.typography.labelMedium, color = scheme.onPrimary)
                }
            }
        }
    }
}

@Composable
private fun TopDragActionBar(
    draggedApp: AppInfo?,
    activeDropTarget: DropTarget?,
    onBoundsChanged: (remove: androidx.compose.ui.geometry.Rect?, info: androidx.compose.ui.geometry.Rect?, uninstall: androidx.compose.ui.geometry.Rect?) -> Unit
) {
    val bounds = remember { arrayOfNulls<androidx.compose.ui.geometry.Rect>(3) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TopActionPill(
            icon = Icons.Outlined.Close,
            label = "Убрать",
            active = activeDropTarget is DropTarget.TopRemove,
            isDestructive = false,
            onPositioned = {
                bounds[0] = it
                onBoundsChanged(bounds[0], bounds[1], bounds[2])
            }
        )
        if (draggedApp != null) {
            TopActionPill(
                icon = Icons.Outlined.Info,
                label = "О приложении",
                active = activeDropTarget is DropTarget.TopAppInfo,
                isDestructive = false,
                onPositioned = {
                    bounds[1] = it
                    onBoundsChanged(bounds[0], bounds[1], bounds[2])
                }
            )
            if (!draggedApp.isSystemApp) {
                TopActionPill(
                    icon = Icons.Outlined.DeleteOutline,
                    label = "Удалить",
                    active = activeDropTarget is DropTarget.TopUninstall,
                    isDestructive = true,
                    onPositioned = {
                        bounds[2] = it
                        onBoundsChanged(bounds[0], bounds[1], bounds[2])
                    }
                )
            }
        }
    }
}

@Composable
private fun TopActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    isDestructive: Boolean,
    onPositioned: (androidx.compose.ui.geometry.Rect) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val scale by animateFloatAsState(
        targetValue = if (active) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "top_pill_scale"
    )
    val bg = when {
        active && isDestructive -> scheme.errorContainer
        active -> scheme.primaryContainer
        else -> scheme.surfaceContainerHigh.copy(alpha = 0.90f)
    }
    val fg = when {
        active && isDestructive -> scheme.onErrorContainer
        active -> scheme.onPrimaryContainer
        isDestructive -> scheme.error
        else -> scheme.onSurface
    }

    Surface(
        shape = CircleShape,
        color = bg,
        tonalElevation = 4.dp,
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onGloballyPositioned { onPositioned(it.boundsInWindow()) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = fg)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeGridPage(
    items: List<HomeItem>,
    cols: Int,
    rows: Int,
    appMap: Map<String, AppInfo>,
    notificationBadges: Map<String, AppNotificationBadge>,
    systemWidgetController: SystemWidgetController,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    weather: WeatherState?,
    mediaState: MediaPlaybackState,
    torchEnabled: Boolean,
    torchAvailable: Boolean,
    draggedHomeId: String?,
    hoverSpanX: Int,
    hoverSpanY: Int,
    resizingItemId: String?,
    hoverCell: Pair<Int, Int>?,
    mergeTargetId: String?,
    folderDropTargetId: String?,
    onGridPositioned: (androidx.compose.ui.geometry.Rect) -> Unit,
    getDisplayLabel: (AppInfo) -> String,
    onLaunchApp: (AppInfo, View, Rect?) -> Unit,
    onLaunchPinnedShortcut: (HomeItem.PinnedShortcut, Rect?) -> Unit,
    onSwipeUpApp: (AppInfo) -> Unit,
    onDragStartItem: (HomeItem, AppInfo?, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onOpenFolder: (HomeItem.FolderItem) -> Unit,
    onUpdateQuickNote: (String, String) -> Unit,
    onRefreshWeather: () -> Unit,
    onOpenSettings: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit,
    onOpenPlayerApp: () -> Unit,
    onToggleTorch: () -> Unit,
    onOpenInternet: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenVolume: () -> Unit,
    onTapEmpty: () -> Unit,
    onDoubleTapEmpty: () -> Unit,
    onLongPressEmpty: () -> Unit,
    modifier: Modifier = Modifier,
    wallpaperBackdrop: ImageBitmap? = null,
    blurredBackdrop: ImageBitmap? = null,
    parallaxOffsetPx: Float = 0f
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    Box(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { onGridPositioned(it.boundsInWindow()) }
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTapEmpty,
                    onDoubleClick = {
                        if (settings.doubleTapAction != DoubleTapAction.NONE) onDoubleTapEmpty()
                    },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressEmpty()
                    }
                )
        ) {
        val cellWidth = maxWidth / cols
        val cellHeight = maxHeight / rows
        val cellWidthPx = with(density) { cellWidth.toPx() }
        val cellHeightPx = with(density) { cellHeight.toPx() }

        if (hoverCell != null) {
            val (hr, hc) = hoverCell
            val spanW = hoverSpanX.coerceIn(1, cols)
            val spanH = hoverSpanY.coerceIn(1, rows)
            val safeR = hr.coerceIn(0, (rows - spanH).coerceAtLeast(0))
            val safeC = hc.coerceIn(0, (cols - spanW).coerceAtLeast(0))
            val targetOffset by animateIntOffsetAsState(
                targetValue = IntOffset(
                    (safeC * cellWidthPx).roundToInt(),
                    (safeR * cellHeightPx).roundToInt()
                ),
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                label = "hover_cell_offset"
            )
            Box(
                modifier = Modifier
                    .offset { targetOffset }
                    .size(width = cellWidth * spanW, height = cellHeight * spanH)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f))
                    .border(
                        1.5.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        RoundedCornerShape(24.dp)
                    )
            )
        }

        for (item in items) {
            key(item.id) {
                val safeRow = item.row.coerceIn(0, (rows - 1).coerceAtLeast(0))
                val safeCol = item.col.coerceIn(0, (cols - 1).coerceAtLeast(0))
                val spanX = item.spanX.coerceAtMost(cols - safeCol)
                val spanY = item.spanY.coerceAtMost(rows - safeRow)
                val w = cellWidth * spanX
                val h = cellHeight * spanY
                val isResizing = item.id == resizingItemId

                val animatedOffset by animateIntOffsetAsState(
                    targetValue = IntOffset(
                        (safeCol * cellWidthPx).roundToInt(),
                        (safeRow * cellHeightPx).roundToInt()
                    ),
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                    label = "grid_item_offset"
                )
                val isHiddenForDrag = item.id == draggedHomeId

                Box(
                    modifier = Modifier
                        .offset { animatedOffset }
                        .size(width = w, height = h)
                        .padding(4.dp)
                        .then(
                            if (isResizing) {
                                Modifier
                                    .clip(RoundedCornerShape(28.dp))
                                    .border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(28.dp))
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when (item) {
                        is HomeItem.AppShortcut -> {
                            val app = appMap[item.componentKey]
                            if (app != null) {
                                val hasSwipeUp = settings.customSwipeUpByKey.containsKey(app.key)
                                AppIconTile(
                                    app = app,
                                    displayLabel = getDisplayLabel(app),
                                    iconEngine = iconEngine,
                                    settings = settings,
                                    isDark = isDark,
                                    showLabel = settings.showHomeLabels,
                                    onWallpaperSurface = true,
                                    isHiddenForDrag = isHiddenForDrag,
                                    isFolderMergeTarget = item.id == mergeTargetId,
                                    hasNotificationDot = notificationBadges.containsKey(app.packageName),
                                    onLaunch = { view, rect -> onLaunchApp(app, view, rect) },
                                    onSwipeUp = if (hasSwipeUp) { { onSwipeUpApp(app) } } else null,
                                    onDragStart = { offset -> onDragStartItem(item, app, offset) },
                                    onDrag = onDrag,
                                    onDragEnd = onDragEnd,
                                    onDragCancel = onDragCancel
                                )
                            }
                        }
                        is HomeItem.PinnedShortcut -> {
                            PinnedShortcutTile(
                                shortcut = item,
                                settings = settings,
                                showLabel = settings.showHomeLabels,
                                isHiddenForDrag = isHiddenForDrag,
                                onLaunch = { rect -> onLaunchPinnedShortcut(item, rect) },
                                onDragStart = { offset -> onDragStartItem(item, null, offset) },
                                onDrag = onDrag,
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragCancel
                            )
                        }
                        is HomeItem.FolderItem -> {
                            val folderHasBadge = item.appKeys.any { key ->
                                val pkg = appMap[key]?.packageName
                                pkg != null && notificationBadges.containsKey(pkg)
                            }
                            FolderIconTile(
                                folder = item,
                                appMap = appMap,
                                iconEngine = iconEngine,
                                settings = settings,
                                isDark = isDark,
                                showLabel = settings.showHomeLabels,
                                isHiddenForDrag = isHiddenForDrag,
                                isDropTarget = item.id == folderDropTargetId,
                                hasNotificationDot = folderHasBadge,
                                notificationBadges = notificationBadges,
                                onOpen = { onOpenFolder(item) },
                                onLaunchDirectApp = onLaunchApp,
                                onDragStart = { offset -> onDragStartItem(item, null, offset) },
                                onDrag = onDrag,
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragCancel,
                                wallpaperBackdrop = wallpaperBackdrop,
                                blurredBackdrop = blurredBackdrop,
                                parallaxOffsetPx = parallaxOffsetPx
                            )
                        }
                        is HomeItem.BuiltInWidget -> {
                            MaterialYouWidgetCard(
                                widget = item,
                                useGlassSurface = settings.glassWidgets,
                                isDark = isDark,
                                isHiddenForDrag = isHiddenForDrag,
                                weather = weather,
                                weatherCity = settings.weatherCity,
                                mediaState = mediaState,
                                torchEnabled = torchEnabled,
                                torchAvailable = torchAvailable,
                                onRefreshWeather = onRefreshWeather,
                                onOpenSettings = onOpenSettings,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onSkipPrev = onSkipPrev,
                                onOpenPlayer = onOpenPlayerApp,
                                onToggleTorch = onToggleTorch,
                                onOpenInternet = onOpenInternet,
                                onOpenBluetooth = onOpenBluetooth,
                                onOpenVolume = onOpenVolume,
                                onDragStart = { offset -> onDragStartItem(item, null, offset) },
                                onDrag = onDrag,
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragCancel,
                                onUpdateNote = { newText -> onUpdateQuickNote(item.id, newText) },
                                modifier = Modifier.padding(2.dp),
                                glassSettings = settings.glassDock,
                                wallpaperBackdrop = wallpaperBackdrop,
                                blurredBackdrop = blurredBackdrop,
                                parallaxOffsetPx = parallaxOffsetPx
                            )
                        }
                        is HomeItem.SystemWidget -> {
                            SystemWidgetHostTile(
                                widget = item,
                                controller = systemWidgetController,
                                widthDp = w.value.roundToInt(),
                                heightDp = h.value.roundToInt(),
                                isHiddenForDrag = isHiddenForDrag,
                                onDragStart = { offset -> onDragStartItem(item, null, offset) },
                                onDrag = onDrag,
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragCancel
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SystemWidgetHostTile(
    widget: HomeItem.SystemWidget,
    controller: SystemWidgetController,
    widthDp: Int,
    heightDp: Int,
    isHiddenForDrag: Boolean,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val hostView: AppWidgetHostView? = remember(widget.appWidgetId) {
        controller.createHostView(widget.appWidgetId)
    }
    var boxLayoutCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (isHiddenForDrag) 0f else 1f }
            .clip(RoundedCornerShape(24.dp))
            .onGloballyPositioned { boxLayoutCoords = it }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .pointerInput(widget.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val coords = boxLayoutCoords
                        val windowPos = if (coords != null && coords.isAttached) {
                            coords.localToWindow(localOffset)
                        } else {
                            localOffset
                        }
                        latestOnDragStart(windowPos)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        latestOnDrag(dragAmount)
                    },
                    onDragEnd = { latestOnDragEnd() },
                    onDragCancel = { latestOnDragCancel() }
                )
            }
    ) {
        if (hostView != null) {
            AndroidView(
                factory = {
                    (hostView.parent as? android.view.ViewGroup)?.removeView(hostView)
                    hostView
                },
                update = { view ->
                    controller.updateWidgetSize(view, widthDp, heightDp)
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Виджет недоступен",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
