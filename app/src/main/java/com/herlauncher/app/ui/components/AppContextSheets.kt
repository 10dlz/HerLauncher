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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AddToHomeScreen
import androidx.compose.material.icons.automirrored.outlined.Shortcut
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.AppShortcutOption
import com.herlauncher.app.model.BuiltInWidgetType
import com.herlauncher.app.model.LauncherSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionSheet(
    app: AppInfo,
    displayLabel: String,
    shortcuts: List<AppShortcutOption>,
    isOnHomeGrid: Boolean,
    isInDock: Boolean,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onLaunchShortcut: (AppShortcutOption) -> Unit,
    onAddToHome: () -> Unit,
    onRemoveFromHome: () -> Unit,
    onMoveOnHome: () -> Unit,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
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
                    onLaunch = { _, _ -> },
                    onLongPress = {}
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
                    if (isOnHomeGrid) {
                        SheetRowItem(
                            icon = Icons.Outlined.OpenWith,
                            title = "Переместить на экране",
                            onClick = {
                                onDismiss()
                                onMoveOnHome()
                            }
                        )
                        SheetRowItem(
                            icon = Icons.Outlined.RemoveCircleOutline,
                            title = "Убрать с рабочего стола",
                            onClick = {
                                onDismiss()
                                onRemoveFromHome()
                            }
                        )
                    } else {
                        SheetRowItem(
                            icon = Icons.AutoMirrored.Outlined.AddToHomeScreen,
                            title = "Добавить на рабочий стол",
                            onClick = {
                                onDismiss()
                                onAddToHome()
                            }
                        )
                    }

                    SheetRowItem(
                        icon = Icons.Outlined.PushPin,
                        title = if (isInDock) "Убрать из стеклянного дока" else "Закрепить в стеклянный док",
                        onClick = {
                            onDismiss()
                            onToggleDock()
                        }
                    )
                    SheetRowItem(
                        icon = Icons.Outlined.DriveFileRenameOutline,
                        title = "Изменить иконку и название",
                        onClick = {
                            onDismiss()
                            onCustomize()
                        }
                    )
                    SheetRowItem(
                        icon = Icons.Outlined.VisibilityOff,
                        title = "Скрыть из меню приложений",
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

@Composable
fun CustomizeAppDialog(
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Настройка значка") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = labelDraft,
                    onValueChange = { labelDraft = it },
                    label = { Text("Название") },
                    placeholder = { Text(app.label) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Выбрать свою иконку из галереи")
                }
                if (hasCustomIcon) {
                    TextButton(
                        onClick = onResetIcon,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Вернуть стандартную")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSaveLabel(if (labelDraft == app.label) "" else labelDraft)
                onDismiss()
            }) {
                Text("Готово")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Рабочий стол HerLauncher",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SheetRowItem(
                        icon = Icons.Outlined.Palette,
                        title = "Обои и стиль (Material You)",
                        onClick = {
                            onDismiss()
                            onOpenWallpaperAndStyle()
                        }
                    )
                    SheetRowItem(
                        icon = Icons.Outlined.Widgets,
                        title = "Добавить виджет Material You",
                        onClick = {
                            onDismiss()
                            onOpenWidgets()
                        }
                    )
                    SheetRowItem(
                        icon = Icons.Outlined.AddBox,
                        title = "Добавить страницу рабочего стола",
                        onClick = {
                            onDismiss()
                            onAddPage()
                        }
                    )
                    SheetRowItem(
                        icon = Icons.Outlined.Settings,
                        title = "Настройки главного экрана",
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Виджеты Material You",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Автоматически подстраиваются под цвета твоих обоев и палитру",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))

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
                                text = "Размер ${widgetType.defaultSpanX}×${widgetType.defaultSpanY}",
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

@Composable
fun AppPickerDialog(
    apps: List<AppInfo>,
    getDisplayLabel: (AppInfo) -> String,
    onDismiss: () -> Unit,
    onPick: (AppInfo) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Выбрать приложение") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                items(apps, key = { it.key }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}

@Composable
private fun SheetRowItem(
    icon: ImageVector,
    title: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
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
