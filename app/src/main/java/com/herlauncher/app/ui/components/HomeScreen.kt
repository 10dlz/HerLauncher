package com.herlauncher.app.ui.components

import android.graphics.Rect
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.herlauncher.app.data.WeatherState
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import kotlin.math.absoluteValue

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    layout: LauncherLayout,
    appMap: Map<String, AppInfo>,
    settings: LauncherSettings,
    isDark: Boolean,
    weather: WeatherState?,
    blurredBackdrop: ImageBitmap?,
    iconEngine: IconEngine,
    movingItemId: String?,
    onStartMovingItem: (String) -> Unit,
    onCompleteMoveToSlot: (page: Int, row: Int, col: Int) -> Unit,
    onCancelMove: () -> Unit,
    getDisplayLabel: (AppInfo) -> String,
    onLaunchApp: (AppInfo, View, Rect?) -> Unit,
    onLongPressApp: (AppInfo, HomeItem.AppShortcut?) -> Unit,
    onOpenFolder: (HomeItem.FolderItem) -> Unit,
    onLongPressFolder: (HomeItem.FolderItem) -> Unit,
    onRemoveHomeItem: (String) -> Unit,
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
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { layout.pageCount.coerceAtLeast(1) })
    androidx.compose.runtime.LaunchedEffect(pagerState.currentPage) {
        currentPageChanged(pagerState.currentPage)
    }

    val dockApps = remember(layout.dockKeys, appMap) {
        layout.dockKeys.mapNotNull { appMap[it] }
    }

    var widgetMenuTarget by remember { mutableStateOf<HomeItem.BuiltInWidget?>(null) }
    var folderMenuTarget by remember { mutableStateOf<HomeItem.FolderItem?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(settings.swipeDownForNotifications) {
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
            // Move Mode floating pill banner
            AnimatedVisibility(visible = movingItemId != null, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Нажмите на ячейку для переноса (или на иконку для папки)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onCancelMove, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Отмена",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // At a Glance Pixel header
            if (settings.showAtAGlance) {
                Spacer(modifier = Modifier.height(6.dp))
                AtAGlanceWidget(
                    weather = weather,
                    showWeather = settings.showWeatherInAtAGlance,
                    onWallpaperSurface = true
                )
            }

            // Multi-page Desktop Grid
            HorizontalPager(
                state = pagerState,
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

                HomeGridPage(
                    pageIndex = pageIndex,
                    items = pageItems,
                    cols = settings.gridColumns,
                    rows = settings.gridRows,
                    appMap = appMap,
                    iconEngine = iconEngine,
                    settings = settings,
                    isDark = isDark,
                    movingItemId = movingItemId,
                    getDisplayLabel = getDisplayLabel,
                    onLaunchApp = onLaunchApp,
                    onLongPressApp = onLongPressApp,
                    onOpenFolder = onOpenFolder,
                    onLongPressFolder = { folder -> folderMenuTarget = folder },
                    onLongPressWidget = { widget -> widgetMenuTarget = widget },
                    onUpdateQuickNote = onUpdateQuickNote,
                    onSlotTapInMoveMode = { r, c -> onCompleteMoveToSlot(pageIndex, r, c) },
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

            // Animated Material You Page Indicator
            if (layout.pageCount > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(layout.pageCount) { idx ->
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
                dockApps = dockApps,
                settings = settings,
                isDark = isDark,
                blurredBackdrop = blurredBackdrop,
                iconEngine = iconEngine,
                getDisplayLabel = getDisplayLabel,
                onLaunchApp = onLaunchApp,
                onLongPressApp = { app -> onLongPressApp(app, null) },
                onOpenSearch = onOpenSearch,
                onVoiceSearch = onVoiceSearch,
                onOpenStyle = onOpenStyle,
                onOpenSettings = onOpenSettings
            )
        }
    }

    widgetMenuTarget?.let { widget ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { widgetMenuTarget = null },
            title = { Text(widget.widgetType.title) },
            text = { Text("Действие с виджетом на рабочем столе") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    onStartMovingItem(widget.id)
                    widgetMenuTarget = null
                }) {
                    Icon(Icons.Outlined.OpenWith, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Переместить")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    onRemoveHomeItem(widget.id)
                    widgetMenuTarget = null
                }) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Убрать", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    folderMenuTarget?.let { folder ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { folderMenuTarget = null },
            title = { Text("Папка «${folder.title}»") },
            text = { Text("Переместите папку, откройте для переименования или уберите её с экрана.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    onStartMovingItem(folder.id)
                    folderMenuTarget = null
                }) {
                    Icon(Icons.Outlined.OpenWith, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Переместить")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    onRemoveHomeItem(folder.id)
                    folderMenuTarget = null
                }) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeGridPage(
    pageIndex: Int,
    items: List<HomeItem>,
    cols: Int,
    rows: Int,
    appMap: Map<String, AppInfo>,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    movingItemId: String?,
    getDisplayLabel: (AppInfo) -> String,
    onLaunchApp: (AppInfo, View, Rect?) -> Unit,
    onLongPressApp: (AppInfo, HomeItem.AppShortcut?) -> Unit,
    onOpenFolder: (HomeItem.FolderItem) -> Unit,
    onLongPressFolder: (HomeItem.FolderItem) -> Unit,
    onLongPressWidget: (HomeItem.BuiltInWidget) -> Unit,
    onUpdateQuickNote: (String, String) -> Unit,
    onSlotTapInMoveMode: (Int, Int) -> Unit,
    onLongPressEmpty: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = onLongPressEmpty
            )
    ) {
        val cellWidth = maxWidth / cols
        val cellHeight = maxHeight / rows

        // Target cell overlays in Move Mode
        if (movingItemId != null) {
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    Box(
                        modifier = Modifier
                            .offset(x = cellWidth * c, y = cellHeight * r)
                            .size(width = cellWidth, height = cellHeight)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.25f))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                RoundedCornerShape(20.dp)
                            )
                            .clickable { onSlotTapInMoveMode(r, c) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Render items placed on this page
        for (item in items) {
            val safeRow = item.row.coerceIn(0, (rows - 1).coerceAtLeast(0))
            val safeCol = item.col.coerceIn(0, (cols - 1).coerceAtLeast(0))
            val w = cellWidth * item.spanX.coerceAtMost(cols - safeCol)
            val h = cellHeight * item.spanY.coerceAtMost(rows - safeRow)
            val isMoving = item.id == movingItemId

            Box(
                modifier = Modifier
                    .offset(x = cellWidth * safeCol, y = cellHeight * safeRow)
                    .size(width = w, height = h)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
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
                                isBeingMoved = isMoving,
                                onLaunch = { view, rect ->
                                    if (movingItemId != null) {
                                        onSlotTapInMoveMode(safeRow, safeCol)
                                    } else {
                                        onLaunchApp(app, view, rect)
                                    }
                                },
                                onLongPress = { onLongPressApp(app, item) }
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
                            isBeingMoved = isMoving,
                            onOpen = {
                                if (movingItemId != null) {
                                    onSlotTapInMoveMode(safeRow, safeCol)
                                } else {
                                    onOpenFolder(item)
                                }
                            },
                            onLongPress = { onLongPressFolder(item) }
                        )
                    }
                    is HomeItem.BuiltInWidget -> {
                        MaterialYouWidgetCard(
                            widget = item,
                            onLongPress = { onLongPressWidget(item) },
                            onUpdateNote = { newText -> onUpdateQuickNote(item.id, newText) },
                            modifier = Modifier.padding(2.dp)
                        )
                    }
                }
            }
        }
    }
}
