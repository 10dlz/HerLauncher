package com.herlauncher.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.GlassDockSettings
import com.herlauncher.app.model.IconPackInfo
import com.herlauncher.app.model.IconShape
import com.herlauncher.app.model.IconThemeMode
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.PaletteSource
import com.herlauncher.app.model.PaletteStyle
import com.herlauncher.app.model.ThemeMode
import com.herlauncher.app.theme.MonetColorEngine

enum class SettingsPage {
    MAIN,
    WALLPAPER_STYLE,
    HOME_GESTURES,
    ICON_PACKS,
    DRAWER_HIDDEN,
    BACKUP
}

@Composable
fun SettingsScreen(
    initialPage: SettingsPage = SettingsPage.MAIN,
    settings: LauncherSettings,
    isDark: Boolean,
    isDefaultHome: Boolean,
    allApps: List<AppInfo>,
    iconPacks: List<IconPackInfo>,
    wallpaperSeeds: List<Int>,
    wallpaperBackdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap?,
    getDisplayLabel: (AppInfo) -> String,
    onRequestDefaultHomeIntent: () -> Intent,
    onRefreshDefaultHome: () -> Unit,
    onRefreshIconPacks: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetPaletteSource: (PaletteSource) -> Unit,
    onSetPaletteStyle: (PaletteStyle) -> Unit,
    onSetSeedColor: (Int) -> Unit,
    onSetIconShape: (IconShape) -> Unit,
    onSetIconThemeMode: (IconThemeMode) -> Unit,
    onSetIconScale: (Float) -> Unit,
    onSetActiveIconPack: (String?) -> Unit,
    onSetGridSize: (Int, Int) -> Unit,
    onSetShowHomeLabels: (Boolean) -> Unit,
    onSetShowDrawerLabels: (Boolean) -> Unit,
    onSetShowAtAGlance: (Boolean) -> Unit,
    onSetShowWeather: (Boolean) -> Unit,
    onSetWeatherCity: (String) -> Unit,
    onSetShowSearchInDock: (Boolean) -> Unit,
    onSetShowSuggestedApps: (Boolean) -> Unit,
    onSetSwipeDownNotifications: (Boolean) -> Unit,
    onUpdateGlass: ((GlassDockSettings) -> GlassDockSettings) -> Unit,
    onPickWallpaper: (Uri, Boolean) -> Unit,
    onClearCustomWallpaperBg: () -> Unit,
    onToggleHiddenApp: (String) -> Unit,
    onExportBackup: () -> String,
    onImportBackup: (String, (Boolean) -> Unit) -> Unit,
    onResetLayout: () -> Unit,
    onOpenWidgetsSheet: () -> Unit,
    onClose: () -> Unit
) {
    var currentPage by remember(initialPage) { mutableStateOf(initialPage) }

    val defaultHomeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshDefaultHome()
    }

    AnimatedContent(
        targetState = currentPage,
        transitionSpec = {
            if (targetState != SettingsPage.MAIN) {
                (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 5 } + fadeOut())
            } else {
                (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { -it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { it / 5 } + fadeOut())
            }
        },
        label = "settings_page_anim"
    ) { page ->
        when (page) {
            SettingsPage.WALLPAPER_STYLE -> WallpaperAndStyleScreen(
                settings = settings,
                isDark = isDark,
                wallpaperSeeds = wallpaperSeeds,
                wallpaperBackdrop = wallpaperBackdrop,
                blurredBackdrop = blurredBackdrop,
                onBack = {
                    if (initialPage == SettingsPage.WALLPAPER_STYLE) onClose()
                    else currentPage = SettingsPage.MAIN
                },
                onSetThemeMode = onSetThemeMode,
                onSetPaletteSource = onSetPaletteSource,
                onSetPaletteStyle = onSetPaletteStyle,
                onSetSeedColor = onSetSeedColor,
                onSetIconShape = onSetIconShape,
                onSetIconThemeMode = onSetIconThemeMode,
                onSetIconScale = onSetIconScale,
                onSetGridSize = onSetGridSize,
                onUpdateGlass = onUpdateGlass,
                onPickWallpaper = onPickWallpaper,
                onClearCustomWallpaperBg = onClearCustomWallpaperBg
            )

            SettingsPage.HOME_GESTURES -> HomeAndGesturesSubscreen(
                settings = settings,
                onBack = { currentPage = SettingsPage.MAIN },
                onSetShowAtAGlance = onSetShowAtAGlance,
                onSetShowWeather = onSetShowWeather,
                onSetWeatherCity = onSetWeatherCity,
                onSetShowSearchInDock = onSetShowSearchInDock,
                onSetShowHomeLabels = onSetShowHomeLabels,
                onSetSwipeDownNotifications = onSetSwipeDownNotifications,
                onOpenWidgetsSheet = {
                    onClose()
                    onOpenWidgetsSheet()
                }
            )

            SettingsPage.ICON_PACKS -> IconPacksSubscreen(
                settings = settings,
                iconPacks = iconPacks,
                onBack = { currentPage = SettingsPage.MAIN },
                onRefreshPacks = onRefreshIconPacks,
                onSelectPack = onSetActiveIconPack,
                onOpenWallpaperStyle = { currentPage = SettingsPage.WALLPAPER_STYLE }
            )

            SettingsPage.DRAWER_HIDDEN -> DrawerAndHiddenSubscreen(
                settings = settings,
                allApps = allApps,
                getDisplayLabel = getDisplayLabel,
                onBack = { currentPage = SettingsPage.MAIN },
                onSetShowSuggestedApps = onSetShowSuggestedApps,
                onSetShowDrawerLabels = onSetShowDrawerLabels,
                onToggleHiddenApp = onToggleHiddenApp
            )

            SettingsPage.BACKUP -> BackupSubscreen(
                onBack = { currentPage = SettingsPage.MAIN },
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onResetLayout = onResetLayout
            )

            SettingsPage.MAIN -> PixelSettingsMainScreen(
                isDark = isDark,
                isDefaultHome = isDefaultHome,
                onBack = onClose,
                onLaunchDefaultHome = {
                    runCatching {
                        defaultHomeLauncher.launch(onRequestDefaultHomeIntent())
                    }.onFailure {
                        runCatching {
                            defaultHomeLauncher.launch(Intent(android.provider.Settings.ACTION_HOME_SETTINGS))
                        }
                    }
                },
                onNavigate = { currentPage = it },
                onOpenWidgets = {
                    onClose()
                    onOpenWidgetsSheet()
                }
            )
        }
    }
}

@Composable
private fun PixelSettingsMainScreen(
    isDark: Boolean,
    isDefaultHome: Boolean,
    onBack: () -> Unit,
    onLaunchDefaultHome: () -> Unit,
    onNavigate: (SettingsPage) -> Unit,
    onOpenWidgets: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var searchQuery by remember { mutableStateOf("") }

    data class SettingEntry(
        val icon: ImageVector,
        val title: String,
        val subtitle: String,
        val onClick: () -> Unit
    )

    val entries = remember(onNavigate, onOpenWidgets) {
        listOf(
            SettingEntry(
                icon = Icons.Outlined.Palette,
                title = "Обои и стиль",
                subtitle = "Палитра, стеклянная панель, значки, сетка",
                onClick = { onNavigate(SettingsPage.WALLPAPER_STYLE) }
            ),
            SettingEntry(
                icon = Icons.Outlined.Home,
                title = "Главный экран",
                subtitle = "Самое главное, погода, поиск, жесты",
                onClick = { onNavigate(SettingsPage.HOME_GESTURES) }
            ),
            SettingEntry(
                icon = Icons.Outlined.Apps,
                title = "Наборы значков",
                subtitle = "Сторонние Icon Packs и стиль",
                onClick = { onNavigate(SettingsPage.ICON_PACKS) }
            ),
            SettingEntry(
                icon = Icons.Outlined.Visibility,
                title = "Меню приложений",
                subtitle = "Рекомендации, подписи, скрытые",
                onClick = { onNavigate(SettingsPage.DRAWER_HIDDEN) }
            ),
            SettingEntry(
                icon = Icons.Outlined.Widgets,
                title = "Виджеты",
                subtitle = "Часы, календарь, батарея, заметка",
                onClick = onOpenWidgets
            ),
            SettingEntry(
                icon = Icons.Outlined.Backup,
                title = "Резервная копия",
                subtitle = "Экспорт, импорт и сброс сетки",
                onClick = { onNavigate(SettingsPage.BACKUP) }
            )
        )
    }

    val filtered = remember(entries, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) entries
        else entries.filter {
            it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        // Top row with back button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Назад",
                    tint = scheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Large Pixel Settings Title
        Text(
            text = "Настройки",
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 36.sp,
                fontWeight = FontWeight.Normal
            ),
            color = scheme.onSurface
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Signature Pixel Accent Banner (Olive/Lime or active Material You primary accent)
        val bannerBg = MonetColorEngine.bannerContainerColor(scheme, isDark)
        val bannerFg = MonetColorEngine.onBannerContainerColor(scheme, isDark)
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = bannerBg,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .clickable {
                    if (!isDefaultHome) onLaunchDefaultHome()
                    else onNavigate(SettingsPage.WALLPAPER_STYLE)
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhoneAndroid,
                    contentDescription = null,
                    tint = bannerFg,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (!isDefaultHome) "Завершите настройку" else "HerLauncher",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                        color = bannerFg
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (!isDefaultHome) {
                            "Сделайте HerLauncher главным экраном"
                        } else {
                            "Обои, цвета и стеклянная панель"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = bannerFg.copy(alpha = 0.86f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Pixel Pill Search Settings Bar
        Surface(
            shape = CircleShape,
            color = scheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Поиск по настройкам",
                            style = MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Clean Pixel Settings Items
        filtered.forEach { entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = entry.onClick)
                    .padding(horizontal = 8.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(25.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        color = scheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = entry.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun HomeAndGesturesSubscreen(
    settings: LauncherSettings,
    onBack: () -> Unit,
    onSetShowAtAGlance: (Boolean) -> Unit,
    onSetShowWeather: (Boolean) -> Unit,
    onSetWeatherCity: (String) -> Unit,
    onSetShowSearchInDock: (Boolean) -> Unit,
    onSetShowHomeLabels: (Boolean) -> Unit,
    onSetSwipeDownNotifications: (Boolean) -> Unit,
    onOpenWidgetsSheet: () -> Unit
) {
    var cityDraft by remember(settings.weatherCity) { mutableStateOf(settings.weatherCity) }

    SubscreenScaffold(title = "Главный экран и жесты", onBack = onBack) {
        SettingsSwitchRow(
            title = "Виджет «Самое главное»",
            subtitle = "Дата, будильники, статус зарядки и погода вверху экрана",
            checked = settings.showAtAGlance,
            onCheckedChange = onSetShowAtAGlance
        )
        if (settings.showAtAGlance) {
            SettingsSwitchRow(
                title = "Погода в «Самое главное»",
                subtitle = "Показывать температуру выбранного города",
                checked = settings.showWeatherInAtAGlance,
                onCheckedChange = onSetShowWeather
            )
            if (settings.showWeatherInAtAGlance) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = cityDraft,
                        onValueChange = { cityDraft = it },
                        label = { Text("Город (например, Москва)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onSetWeatherCity(cityDraft) },
                        shape = CircleShape
                    ) { Text("ОК") }
                }
            }
        }
        SettingsSwitchRow(
            title = "Панель поиска в доке",
            subtitle = "Капсула поиска в нижней стеклянной панели",
            checked = settings.showSearchInDock,
            onCheckedChange = onSetShowSearchInDock
        )
        SettingsSwitchRow(
            title = "Названия значков на экране",
            subtitle = "Отображать подписи под приложениями и папками",
            checked = settings.showHomeLabels,
            onCheckedChange = onSetShowHomeLabels
        )
        SettingsSwitchRow(
            title = "Свайп вниз для уведомлений",
            subtitle = "Раскрывать системную шторку свайпом вниз по экрану",
            checked = settings.swipeDownForNotifications,
            onCheckedChange = onSetSwipeDownNotifications
        )

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenWidgetsSheet,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Добавить виджет Material You на экран")
        }
    }
}

@Composable
private fun IconPacksSubscreen(
    settings: LauncherSettings,
    iconPacks: List<IconPackInfo>,
    onBack: () -> Unit,
    onRefreshPacks: () -> Unit,
    onSelectPack: (String?) -> Unit,
    onOpenWallpaperStyle: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    SubscreenScaffold(title = "Наборы значков", onBack = onBack) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = scheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                PackRow(
                    title = "Системные значки",
                    subtitle = "Встроенное оформление Material You",
                    selected = settings.activeIconPackPackage == null,
                    onClick = { onSelectPack(null) }
                )
                iconPacks.forEach { pack ->
                    PackRow(
                        title = pack.label,
                        subtitle = pack.packageName,
                        selected = settings.activeIconPackPackage == pack.packageName,
                        onClick = { onSelectPack(pack.packageName) }
                    )
                }
            }
        }

        if (iconPacks.isEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Сторонние наборы не найдены",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onRefreshPacks, shape = RoundedCornerShape(18.dp)) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Обновить")
            }
            Button(onClick = onOpenWallpaperStyle, shape = RoundedCornerShape(18.dp)) {
                Text("Форма и тема иконок")
            }
        }
    }
}

@Composable
private fun PackRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun DrawerAndHiddenSubscreen(
    settings: LauncherSettings,
    allApps: List<AppInfo>,
    getDisplayLabel: (AppInfo) -> String,
    onBack: () -> Unit,
    onSetShowSuggestedApps: (Boolean) -> Unit,
    onSetShowDrawerLabels: (Boolean) -> Unit,
    onToggleHiddenApp: (String) -> Unit
) {
    val hiddenApps = remember(allApps, settings.hiddenAppKeys) {
        allApps.filter { it.key in settings.hiddenAppKeys }
    }

    SubscreenScaffold(title = "Меню приложений", onBack = onBack) {
        SettingsSwitchRow(
            title = "Рекомендуемые приложения",
            subtitle = "Верхний ряд с часто запускаемыми программами",
            checked = settings.showSuggestedAppsInDrawer,
            onCheckedChange = onSetShowSuggestedApps
        )
        SettingsSwitchRow(
            title = "Подписи в меню приложений",
            subtitle = "Показывать названия под иконками",
            checked = settings.showDrawerLabels,
            onCheckedChange = onSetShowDrawerLabels
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Скрытые приложения (${hiddenApps.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (hiddenApps.isEmpty()) {
            Text(
                text = "Список пуст",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            hiddenApps.forEach { app ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(getDisplayLabel(app), style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = { onToggleHiddenApp(app.key) }) {
                            Text("Показать")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupSubscreen(
    onBack: () -> Unit,
    onExportBackup: () -> String,
    onImportBackup: (String, (Boolean) -> Unit) -> Unit,
    onResetLayout: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    SubscreenScaffold(title = "Резервная копия и сброс", onBack = onBack) {
        Button(
            onClick = {
                val json = onExportBackup()
                clipboard.setText(AnnotatedString(json))
                statusMsg = "JSON раскладки скопирован в буфер обмена"
            },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Скопировать раскладку (JSON)")
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = { showImportDialog = true },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Импортировать раскладку из JSON")
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = { showResetConfirm = true },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Сбросить рабочий стол по умолчанию", color = MaterialTheme.colorScheme.error)
        }

        statusMsg?.let { msg ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = msg,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }

    if (showImportDialog) {
        var jsonDraft by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Импорт JSON") },
            text = {
                OutlinedTextField(
                    value = jsonDraft,
                    onValueChange = { jsonDraft = it },
                    label = { Text("Вставьте JSON") },
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onImportBackup(jsonDraft) { ok ->
                        statusMsg = if (ok) "Раскладка успешно восстановлена" else "Некорректный формат JSON"
                    }
                    showImportDialog = false
                }) { Text("Применить") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Отмена") }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Сбросить рабочий стол?") },
            text = { Text("Все папки и расположение иконок вернутся к стартовому виду Pixel.") },
            confirmButton = {
                TextButton(onClick = {
                    onResetLayout()
                    showResetConfirm = false
                    statusMsg = "Рабочий стол сброшен"
                }) { Text("Сбросить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun SubscreenScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Назад",
                    tint = scheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = scheme.onSurface
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
