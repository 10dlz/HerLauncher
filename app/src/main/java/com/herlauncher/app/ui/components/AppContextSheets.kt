package com.herlauncher.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.AppShortcutOption
import com.herlauncher.app.model.BuiltInWidgetType
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.LauncherSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionSheet(
    app: AppInfo,
    displayLabel: String,
    shortcuts: List<AppShortcutOption>,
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
                    onLaunch = { _, _ -> },
                    modifier = Modifier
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
                            title = "Добавить на главный экран",
                            onClick = {
                                onDismiss()
                                onAddToHome()
                            }
                        )
                    }

                    SheetRowItem(
                        icon = Icons.Outlined.PushPin,
                        title = if (isInDock) "Убрать из панели" else "Закрепить в панель",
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
                        title = "Скрыть приложение",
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
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onRename: (String) -> Unit,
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
                label = { Text("Название папки") },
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
fun WidgetActionSheet(
    widget: HomeItem.BuiltInWidget,
    onDismiss: () -> Unit,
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
            Text(widget.widgetType.title, style = MaterialTheme.typography.titleLarge)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeAppSheet(
    app: AppInfo,
    currentLabel: String,
    hasCustomIcon: Boolean,
    onDismiss: () -> Unit,
    onSaveLabel: (String) -> Unit,
    onPickCustomIcon: (Uri) -> Unit,
    onResetIcon: () -> Unit
) {
    var labelDraft by remember(app.key, currentLabel) { mutableStateOf(currentLabel) }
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeOptionsSheet(
    onDismiss: () -> Unit,
    onOpenWallpaperAndStyle: () -> Unit,
    onOpenWidgets: () -> Unit,
    onAddPage: () -> Unit,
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
                        icon = Icons.Outlined.AddBox,
                        title = "Добавить страницу",
                        onClick = {
                            onDismiss()
                            onAddPage()
                        }
                    )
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
    onDismiss: () -> Unit,
    onSelectWidget: (BuiltInWidgetType) -> Unit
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Виджеты",
                style = MaterialTheme.typography.titleLarge
            )
            BuiltInWidgetType.entries.forEach { widgetType ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            onDismiss()
                            onSelectWidget(widgetType)
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = widgetType.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${widgetType.defaultSpanX}×${widgetType.defaultSpanY}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Widgets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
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
