package com.herlauncher.app.ui.components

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
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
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
import com.herlauncher.app.data.WeatherState
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.DragSession
import com.herlauncher.app.model.DragSource
import com.herlauncher.app.model.DropTarget
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    layout: LauncherLayout,
    appMap: Map<String, AppInfo>,
    settings: LauncherSettings,
    isDark: Boolean,
    weather: WeatherState?,
    blurredBackdrop: ImageBitmap?,
    iconEngine: IconEngine,
    dragSession: DragSession?,
    activeDropTarget: DropTarget?,
    onRegisterGridBounds: (androidx.compose.ui.geometry.Rect) -> Unit,
    onRegisterDockBounds: (androidx.compose.ui.geometry.Rect) -> Unit,
    onRegisterTopBarBounds: (remove: androidx.compose.ui.geometry.Rect?, info: androidx.compose.ui.geometry.Rect?, uninstall: androidx.compose.ui.geometry.Rect?) -> Unit,
    onDragStartHomeItem: (HomeItem, AppInfo?, Offset) -> Unit,
    onDragStartDockApp: (Int, AppInfo, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    getDisplayLabel: (AppInfo) -> String,
    onLaunchApp: (AppInfo, View, Rect?) -> Unit,
    onOpenFolder: (HomeItem.FolderItem) -> Unit,
    onUpdateQuickNote: (String, String) -> Unit,
    onLongPressEmptySpace: () -> Unit,
    onOpenSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
    onOpenStyle: () -> Unit,
    onOpenSettings: () -> Unit,
    onDragDrawerDelta: (Float) -> Unit,
    onDragDrawerEnd: (Float) -> Unit,
    onSwipeDownShade: () -> Unit,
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

    // Auto page-flip when holding a dragged item near the left/right screen edge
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

    val dockApps = remember(layout.dockKeys, appMap) {
        layout.dockKeys.mapNotNull { appMap[it] }
    }

    val draggedHomeId = (dragSession?.source as? DragSource.Home)?.item?.id
    val draggedDockIdx = (dragSession?.source as? DragSource.Dock)?.index
    val hoveredDockSlot = (activeDropTarget as? DropTarget.DockSlot)?.index

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(settings.swipeDownForNotifications, isDragging) {
                if (isDragging) return@pointerInput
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
                        if (totalDragY > 110f && settings.swipeDownForNotifications) {
                            onSwipeDownShade()
                        } else {
                            onDragDrawerEnd(totalDragY)
                        }
                    },
                    onDragCancel = { onDragDrawerEnd(0f) }
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar: switches smoothly between At a Glance and Pixel Drag Drop Actions
            Box(modifier = Modifier.fillMaxWidth()) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isDragging && settings.showAtAGlance,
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
            }

            // Multi-page Desktop Grid
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isDragging,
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
                    iconEngine = iconEngine,
                    settings = settings,
                    isDark = isDark,
                    draggedHomeId = if (isDragging) draggedHomeId else null,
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

            // Frosted Glass Bottom Dock
            GlassBottomDock(
                dockApps = dockApps,
                settings = settings,
                isDark = isDark,
                blurredBackdrop = blurredBackdrop,
                iconEngine = iconEngine,
                draggedDockIndex = if (isDragging) draggedDockIdx else null,
                hoveredDockSlot = hoveredDockSlot,
                onDockRowPositioned = onRegisterDockBounds,
                getDisplayLabel = getDisplayLabel,
                onLaunchApp = onLaunchApp,
                onDockDragStart = onDragStartDockApp,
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
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    draggedHomeId: String?,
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
                onClick = {},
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

        // Highlight hovered cell during drag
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
                val w = cellWidth * item.spanX.coerceAtMost(cols - safeCol)
                val h = cellHeight * item.spanY.coerceAtMost(rows - safeRow)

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
                        .padding(4.dp),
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
                                    onLaunch = { view, rect -> onLaunchApp(app, view, rect) },
                                    onDragStart = { offset -> onDragStartItem(item, app, offset) },
                                    onDrag = onDrag,
                                    onDragEnd = onDragEnd,
                                    onDragCancel = onDragCancel
                                )
                            }
                        }
                        is HomeItem.FolderItem -> {
                            FolderIconTile(
                                folder = item,
                                appMap = appMap,
                                iconEngine = iconEngine,
                                settings = settings,
                                isDark = isDark,
                                showLabel = settings.showHomeLabels,
                                isHiddenForDrag = isHiddenForDrag,
                                isDropTarget = item.id == folderDropTargetId,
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
                    }
                }
            }
        }
    }
}
