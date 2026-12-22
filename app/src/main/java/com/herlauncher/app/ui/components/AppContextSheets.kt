package com.herlauncher.app.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AddToHomeScreen
import androidx.compose.material.icons.automirrored.outlined.Shortcut
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwipeUp
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.herlauncher.app.data.SystemWidgetProviderEntry
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.AppShortcutOption
import com.herlauncher.app.model.BuiltInWidgetType
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.service.AppNotificationBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionSheet(
    app: AppInfo,
    displayLabel: String,
    shortcuts: List<AppShortcutOption>,
    notificationBadge: AppNotificationBadge?,
    isOnHomeGrid: Boolean,
    isInDock: Boolean,
    folderContextId: String?,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onLaunchShortcut: (AppShortcutOption) -> Unit,
    onAddToHome: () -> Unit,
    onRemoveFromHome: () -> Unit,
    onRemoveFromFolder: () -> Unit,
    onToggleDock: () -> Unit,
    onCustomize: () -> Unit,
    onHideApp: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                AppIconTile(
                    app = app,
                    displayLabel = displayLabel,
                    iconEngine = iconEngine,
                    settings = settings,
                    isDark = isDark,
                    showLabel = false,
                    onWallpaperSurface = false,
                    iconSize = 46.dp,
                    enableDrag = false,
                    onLaunch = { _, _ -> }
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (notificationBadge != null && (notificationBadge.latestTitle.isNotEmpty() || notificationBadge.latestText.isNotEmpty())) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            if (notificationBadge.latestTitle.isNotEmpty()) {
                                Text(
                                    text = notificationBadge.latestTitle,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (notificationBadge.latestText.isNotEmpty()) {
                                Text(
                                    text = notificationBadge.latestText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.86f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (notificationBadge.count > 1) {
                            Text(
                                text = "+${notificationBadge.count - 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            if (shortcuts.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        shortcuts.forEach { sc ->
                            SheetRowItem(
                                icon = Icons.AutoMirrored.Outlined.Shortcut,
                                title = sc.shortLabel,
                                onClick = {
                                    onDismiss()
                                    onLaunchShortcut(sc)
                                }
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    if (folderContextId != null) {
                        SheetRowItem(
                            icon = Icons.Outlined.RemoveCircleOutline,
                            title = "Убрать из папки",
                            onClick = {
                                onDismiss()
                                onRemoveFromFolder()
                            }
                        )
                    } else if (isOnHomeGrid) {
                        SheetRowItem(
                            icon = Icons.Outlined.RemoveCircleOutline,
                            title = "Убрать с экрана",
                            onClick = {
                                onDismiss()
                                onRemoveFromHome()
                            }
                        )
                    } else {
                        SheetRowItem(
                            icon = Icons.AutoMirrored.Outlined.AddToHomeScreen,
                            title = "На главный экран",
                            onClick = {
                                onDismiss()
                                onAddToHome()
                            }
                        )
                    }

                    SheetRowItem(
                        icon = Icons.Outlined.PushPin,
                        title = if (isInDock) "Убрать из панели" else "В нижнюю панель",
                        onClick = {
                            onDismiss()
                            onToggleDock()
                        }
                    )
                    SheetRowItem(
                        icon = Icons.Outlined.DriveFileRenameOutline,
                        title = "Значок и название",
                        onClick = {
                            onDismiss()
                            onCustomize()
                        }
                    )
                    SheetRowItem(
                        icon = Icons.Outlined.VisibilityOff,
                        title = "Скрыть",
                        onClick = {
                            onDismiss()
                            onHideApp()
                        }
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )

                    SheetRowItem(
                        icon = Icons.Outlined.Info,
                        title = "О приложении",
                        onClick = {
                            onDismiss()
                            onAppInfo()
                        }
                    )
                    if (!app.isSystemApp) {
                        SheetRowItem(
                            icon = Icons.Outlined.DeleteOutline,
                            title = "Удалить",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = {
                                onDismiss()
                                onUninstall()
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderActionSheet(
    folder: HomeItem.FolderItem,
    isHomeFolder: Boolean = true,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onRename: (String) -> Unit,
    onToggleLarge: () -> Unit = {},
    onRemove: () -> Unit
) {
    var nameDraft by remember(folder.id, folder.title) { mutableStateOf(folder.title) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = nameDraft,
                onValueChange = {
                    nameDraft = it
                    onRename(it)
                },
                label = { Text("Название") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SheetRowItem(
                        icon = Icons.Outlined.FolderOpen,
                        title = "Открыть",
                        onClick = {
                            onDismiss()
                            onOpen()
                        }
                    )
                    if (isHomeFolder) {
                        SheetRowItem(
                            icon = Icons.Outlined.AspectRatio,
                            title = if (folder.isLarge) "Обычная папка 1×1" else "Большая папка 2×2",
                            onClick = {
                                onDismiss()
                                onToggleLarge()
                            }
                        )
                    }
                    SheetRowItem(
                        icon = Icons.Outlined.RemoveCircleOutline,
                        title = "Удалить папку",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = {
                            onDismiss()
                            onRemove()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinnedShortcutActionSheet(
    shortcut: HomeItem.PinnedShortcut,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(shortcut.label, style = MaterialTheme.typography.titleLarge)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SheetRowItem(
                        icon = Icons.Outlined.FolderOpen,
                        title = "Открыть",
                        onClick = {
                            onDismiss()
                            onOpen()
                        }
                    )
                    SheetRowItem(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Убрать с экрана",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = {
                            onDismiss()
                            onRemove()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetActionSheet(
    widget: HomeItem,
    onDismiss: () -> Unit,
    onStartResize: () -> Unit,
    onRemove: () -> Unit
) {
    val title = when (widget) {
        is HomeItem.BuiltInWidget -> widget.widgetType.title
        is HomeItem.SystemWidget -> "Виджет (${widget.spanX}×${widget.spanY})"
        else -> "Виджет"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SheetRowItem(
                        icon = Icons.Outlined.AspectRatio,
                        title = "Изменить размер",
                        onClick = {
                            onDismiss()
                            onStartResize()
                        }
                    )
                    SheetRowItem(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Убрать с экрана",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = {
                            onDismiss()
                            onRemove()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeAppSheet(
    app: AppInfo,
    currentLabel: String,
    hasCustomIcon: Boolean,
    swipeUpAppLabel: String?,
    allApps: List<AppInfo>,
    getDisplayLabel: (AppInfo) -> String,
    onDismiss: () -> Unit,
    onSaveLabel: (String) -> Unit,
    onPickCustomIcon: (Uri) -> Unit,
    onResetIcon: () -> Unit,
    onSetSwipeUpApp: (String?) -> Unit
) {
    var labelDraft by remember(app.key, currentLabel) { mutableStateOf(currentLabel) }
    var showSwipePicker by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickCustomIcon(uri)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Значок и название", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = labelDraft,
                onValueChange = { labelDraft = it },
                label = { Text("Название") },
                placeholder = { Text(app.label) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = {
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Выбрать картинку")
            }
            if (hasCustomIcon) {
                TextButton(
                    onClick = onResetIcon,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Сбросить значок")
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SheetRowItem(
                        icon = Icons.Outlined.SwipeUp,
                        title = if (swipeUpAppLabel != null) "Свайп вверх: $swipeUpAppLabel" else "Свайп вверх по иконке",
                        onClick = { showSwipePicker = true }
                    )
                    if (swipeUpAppLabel != null) {
                        SheetRowItem(
                            icon = Icons.Outlined.RemoveCircleOutline,
                            title = "Убрать жест свайпа вверх",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = { onSetSwipeUpApp(null) }
                        )
                    }
                }
            }

            Button(
                onClick = {
                    onSaveLabel(if (labelDraft == app.label) "" else labelDraft)
                    onDismiss()
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Сохранить")
            }
        }
    }

    if (showSwipePicker) {
        AppPickerSheet(
            apps = allApps,
            getDisplayLabel = getDisplayLabel,
            onDismiss = { showSwipePicker = false },
            onPick = { picked -> onSetSwipeUpApp(picked.key) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeOptionsSheet(
    isLayoutLocked: Boolean,
    canRemoveCurrentPage: Boolean,
    onDismiss: () -> Unit,
    onOpenWallpaperAndStyle: () -> Unit,
    onOpenWidgets: () -> Unit,
    onToggleLockLayout: () -> Unit,
    onAddPage: () -> Unit,
    onRemoveCurrentPage: () -> Unit,
    onOpenSettings: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SheetRowItem(
                        icon = Icons.Outlined.Palette,
                        title = "Обои и стиль",
                        onClick = {
                            onDismiss()
                            onOpenWallpaperAndStyle()
                        }
                    )
                    SheetRowItem(
                        icon = Icons.Outlined.Widgets,
                        title = "Виджеты",
                        onClick = {
                            onDismiss()
                            onOpenWidgets()
                        }
                    )
                    SheetRowItem(
                        icon = if (isLayoutLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                        title = if (isLayoutLocked) "Разблокировать макет" else "Заблокировать макет",
                        onClick = {
                            onDismiss()
                            onToggleLockLayout()
                        }
                    )
                    SheetRowItem(
                        icon = Icons.Outlined.AddBox,
                        title = "Добавить страницу",
                        onClick = {
                            onDismiss()
                            onAddPage()
                        }
                    )
                    if (canRemoveCurrentPage) {
                        SheetRowItem(
                            icon = Icons.Outlined.RemoveCircleOutline,
                            title = "Удалить пустую страницу",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = {
                                onDismiss()
                                onRemoveCurrentPage()
                            }
                        )
                    }
                    SheetRowItem(
                        icon = Icons.Outlined.Settings,
                        title = "Настройки",
                        onClick = {
                            onDismiss()
                            onOpenSettings()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddWidgetSheet(
    systemWidgets: List<SystemWidgetProviderEntry>,
    isDark: Boolean,
    refractionStrength: Float,
    onDismiss: () -> Unit,
    onSelectBuiltInWidget: (BuiltInWidgetType) -> Unit,
    onSelectSystemWidget: (SystemWidgetProviderEntry) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    val tabs = remember {
        listOf(
            LiquidGlassTab("builtin", "Встроенные", Icons.Outlined.Widgets),
            LiquidGlassTab("system", "Системные", Icons.Outlined.Apps)
        )
    }

    val filteredSystem = remember(systemWidgets, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) systemWidgets
        else systemWidgets.filter {
            it.appLabel.contains(q, ignoreCase = true) || it.widgetLabel.contains(q, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Виджеты", style = MaterialTheme.typography.titleLarge)

            LiquidGlassSegmentedBar(
                tabs = tabs,
                selectedIndex = selectedTab,
                onSelectIndex = { selectedTab = it },
                isDark = isDark,
                refractionStrength = refractionStrength,
                barHeight = 54.dp,
                modifier = Modifier.fillMaxWidth()
            )

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(BuiltInWidgetType.entries, key = { it.name }) { widgetType ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    onDismiss()
                                    onSelectBuiltInWidget(widgetType)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = widgetType.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${widgetType.subtitle} · ${widgetType.defaultSpanX}×${widgetType.defaultSpanY}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Icon(
                                    imageVector = Icons.Outlined.Widgets,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Поиск виджетов") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = filteredSystem,
                        key = { "${it.info.provider.flattenToShortString()}_${it.widgetLabel}" }
                    ) { entry ->
                        val previewBmp = remember(entry.info.provider) {
                            runCatching {
                                entry.previewDrawable?.toBitmap(
                                    width = 112,
                                    height = 112,
                                    config = Bitmap.Config.ARGB_8888
                                )?.asImageBitmap()
                            }.getOrNull()
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    onDismiss()
                                    onSelectSystemWidget(entry)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (previewBmp != null) {
                                        Image(
                                            bitmap = previewBmp,
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(44.dp)
                                        )
                                    } else {
                                        Icon(
                                            Icons.Outlined.Widgets,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.widgetLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${entry.appLabel} · ${entry.spanX}×${entry.spanY}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerSheet(
    apps: List<AppInfo>,
    getDisplayLabel: (AppInfo) -> String,
    onDismiss: () -> Unit,
    onPick: (AppInfo) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim()
        if (q.isEmpty()) apps
        else apps.filter { getDisplayLabel(it).contains(q, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Поиск") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                items(filtered, key = { it.key }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onPick(app)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = getDisplayLabel(app),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetRowItem(
    icon: ImageVector,
    title: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = tint
        )
    }
}
