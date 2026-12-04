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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.viewinterop.AndroidView
import com.herlauncher.app.data.SystemWidgetController
import com.herlauncher.app.data.WeatherState
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.DragSession
import com.herlauncher.app.model.DragSource
import com.herlauncher.app.model.DropTarget
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.SwipeDownAction
import com.herlauncher.app.service.AppNotificationBadge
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
    blurredBackdrop: ImageBitmap?,
    iconEngine: IconEngine,
    dragSession: DragSession?,
    activeDropTarget: DropTarget?,
    resizingItemId: String?,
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
    onOpenFolder: (HomeItem.FolderItem) -> Unit,
    onUpdateQuickNote: (String, String) -> Unit,
    onLongPressEmptySpace: () -> Unit,
    onDoubleTapEmptySpace: () -> Unit,
    onOpenSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
    onOpenStyle: () -> Unit,
    onOpenSettings: () -> Unit,
    onDragDrawerDelta: (Float) -> Unit,
    onDragDrawerEnd: (Float) -> Unit,
    onSwipeDownAction: () -> Unit,
    currentPageChanged: (Int) -> Unit,
    screenWidthPx: Float,
    modifier: Modifier = Modifier
) {
    val isDragging = dragSession != null && dragSession.hasEnteredDrag
    val totalPages = if (isDragging) (layout.pageCount + 1).coerceAtMost(6) else layout.pageCount.coerceAtLeast(1)
    val pagerState = rememberPagerState(pageCount = { totalPages })

    LaunchedEffect(pagerState.currentPage) {
        currentPageChanged(pagerState.currentPage)
    }

    val pointerX = dragSession?.pointerRootOffset?.x
    val edgeThresholdPx = with(LocalDensity.current) { 46.dp.toPx() }
    LaunchedEffect(isDragging, pointerX, pagerState.currentPage, totalPages) {
        if (!isDragging || pointerX == null) return@LaunchedEffect
        val cur = pagerState.currentPage
        if (pointerX < edgeThresholdPx && cur > 0) {
            delay(520L)
            pagerState.animateScrollToPage(cur - 1)
        } else if (pointerX > screenWidthPx - edgeThresholdPx && cur < totalPages - 1) {
            delay(520L)
            pagerState.animateScrollToPage(cur + 1)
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(settings.swipeDownAction, isDragging, resizingItemId) {
                if (isDragging || resizingItemId != null) return@pointerInput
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
                            onWallpaperSurface = true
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

            // Multi-page Desktop Grid
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isDragging && resizingItemId == null,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction)
                    .absoluteValue.coerceIn(0f, 1f)
                val pageScale = lerp(0.93f, 1f, 1f - pageOffset)
                val pageAlpha = lerp(0.55f, 1f, 1f - pageOffset)

                val pageItems = remember(layout.items, pageIndex) {
                    layout.items.filter { it.page == pageIndex }
                }

                val hoverCell = when {
                    activeDropTarget is DropTarget.HomeCell && activeDropTarget.page == pageIndex ->
                        activeDropTarget.row to activeDropTarget.col
                    else -> null
                }
                val mergeTargetId = if (activeDropTarget is DropTarget.MergeIntoFolder && activeDropTarget.page == pageIndex) {
                    activeDropTarget.targetItemId
                } else null
                val folderDropTargetId = if (activeDropTarget is DropTarget.AddToFolder && activeDropTarget.page == pageIndex) {
                    activeDropTarget.folderId
                } else null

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
                    draggedHomeId = if (isDragging) draggedHomeId else null,
                    resizingItemId = resizingItemId,
                    hoverCell = hoverCell,
                    mergeTargetId = mergeTargetId,
                    folderDropTargetId = folderDropTargetId,
                    onGridPositioned = { if (pageIndex == pagerState.currentPage) onRegisterGridBounds(it) },
                    getDisplayLabel = getDisplayLabel,
                    onLaunchApp = onLaunchApp,
                    onDragStartItem = onDragStartHomeItem,
                    onDrag = onDragDelta,
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel,
                    onOpenFolder = onOpenFolder,
                    onUpdateQuickNote = onUpdateQuickNote,
                    onTapEmpty = { if (resizingItemId != null) onFinishResize() },
                    onDoubleTapEmpty = onDoubleTapEmptySpace,
                    onLongPressEmpty = onLongPressEmptySpace,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = pageScale
                            scaleY = pageScale
                            alpha = pageAlpha
                        }
                )
            }

            // Animated Page Dots
            if (totalPages > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(totalPages) { idx ->
                        val active = idx == pagerState.currentPage
                        val width by animateDpAsState(
                            targetValue = if (active) 20.dp else 7.dp,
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
                                    else Color.White.copy(alpha = 0.45f)
                                )
                        )
                    }
                }
            }

            // Frosted / Liquid Glass Bottom Dock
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
                onOpenFolder = onOpenFolder,
                onDockDragStartApp = onDragStartDockApp,
                onDockDragStartFolder = onDragStartDockFolder,
                onDockDrag = onDragDelta,
                onDockDragEnd = onDragEnd,
                onDockDragCancel = onDragCancel,
                onOpenSearch = onOpenSearch,
                onVoiceSearch = onVoiceSearch,
                onOpenStyle = onOpenStyle,
                onOpenSettings = onOpenSettings
            )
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
    draggedHomeId: String?,
    resizingItemId: String?,
    hoverCell: Pair<Int, Int>?,
    mergeTargetId: String?,
    folderDropTargetId: String?,
    onGridPositioned: (androidx.compose.ui.geometry.Rect) -> Unit,
    getDisplayLabel: (AppInfo) -> String,
    onLaunchApp: (AppInfo, View, Rect?) -> Unit,
    onDragStartItem: (HomeItem, AppInfo?, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onOpenFolder: (HomeItem.FolderItem) -> Unit,
    onUpdateQuickNote: (String, String) -> Unit,
    onTapEmpty: () -> Unit,
    onDoubleTapEmpty: () -> Unit,
    onLongPressEmpty: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .onGloballyPositioned { onGridPositioned(it.boundsInWindow()) }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapEmpty,
                onDoubleClick = {
                    if (settings.doubleTapToLock) onDoubleTapEmpty()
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
            val safeR = hr.coerceIn(0, (rows - 1).coerceAtLeast(0))
            val safeC = hc.coerceIn(0, (cols - 1).coerceAtLeast(0))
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
                    .size(width = cellWidth, height = cellHeight)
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
                                    onDragStart = { offset -> onDragStartItem(item, app, offset) },
                                    onDrag = onDrag,
                                    onDragEnd = onDragEnd,
                                    onDragCancel = onDragCancel
                                )
                            }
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
                                onOpen = { onOpenFolder(item) },
                                onDragStart = { offset -> onDragStartItem(item, null, offset) },
                                onDrag = onDrag,
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragCancel
                            )
                        }
                        is HomeItem.BuiltInWidget -> {
                            MaterialYouWidgetCard(
                                widget = item,
                                isHiddenForDrag = isHiddenForDrag,
                                onDragStart = { offset -> onDragStartItem(item, null, offset) },
                                onDrag = onDrag,
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragCancel,
                                onUpdateNote = { newText -> onUpdateQuickNote(item.id, newText) },
                                modifier = Modifier.padding(2.dp)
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
    val boxOrigin = remember { arrayOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (isHiddenForDrag) 0f else 1f }
            .clip(RoundedCornerShape(24.dp))
            .onGloballyPositioned { boxOrigin[0] = it.boundsInWindow().topLeft }
            .pointerInput(widget.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDragStart(boxOrigin[0] + localOffset)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount)
                    },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel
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
