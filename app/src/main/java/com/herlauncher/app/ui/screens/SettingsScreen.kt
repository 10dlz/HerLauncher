package com.herlauncher.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.R
import com.herlauncher.app.UpdateCheckUiState
import com.herlauncher.app.data.BiometricAuthHelper
import com.herlauncher.app.data.HerStoreUpdateInfo
import com.herlauncher.app.data.HerVoicePlaybackState
import com.herlauncher.app.model.AiProvider
import com.herlauncher.app.model.AiQwenPresets
import com.herlauncher.app.model.AiVoiceReplyMode
import com.herlauncher.app.model.AiVoiceStyle
import com.herlauncher.app.model.AppAnimationStyle
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.DoubleTapAction
import com.herlauncher.app.model.FolderPreviewStyle
import com.herlauncher.app.model.GlassDockSettings
import com.herlauncher.app.model.HomeHeaderStyle
import com.herlauncher.app.model.IconPackInfo
import com.herlauncher.app.model.IconShape
import com.herlauncher.app.model.IconThemeMode
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.PageTransitionStyle
import com.herlauncher.app.model.PaletteSource
import com.herlauncher.app.model.PaletteStyle
import com.herlauncher.app.model.StylePreset
import com.herlauncher.app.model.SwipeDownAction
import com.herlauncher.app.model.ThemeMode
import com.herlauncher.app.service.HerLockAccessibilityService
import com.herlauncher.app.service.HerNotificationListenerService
import com.herlauncher.app.theme.MonetColorEngine
import kotlinx.coroutines.launch
import java.io.File

enum class SettingsPage {
    MAIN,
    WALLPAPER_STYLE,
    AI_ASSISTANT,
    ANIMATIONS,
    HOME_GESTURES,
    NOTIFICATIONS,
    ICON_PACKS,
    DRAWER_HIDDEN,
    BACKUP,
    ABOUT
}

@Composable
fun SettingsScreen(
    initialPage: SettingsPage = SettingsPage.MAIN,
    settings: LauncherSettings,
    isDark: Boolean,
    isDefaultHome: Boolean,
    appVersionName: String,
    pageCount: Int,
    updateState: UpdateCheckUiState,
    allApps: List<AppInfo>,
    iconPacks: List<IconPackInfo>,
    wallpaperSeeds: List<Int>,
    wallpaperBackdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap?,
    getDisplayLabel: (AppInfo) -> String,
    onRequestDefaultHomeIntent: () -> Intent,
    onRefreshDefaultHome: () -> Unit,
    onRefreshIconPacks: () -> Unit,
    onApplyPreset: (StylePreset) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDarkScheduleHours: (Int, Int) -> Unit,
    onSetPaletteSource: (PaletteSource) -> Unit,
    onSetPaletteStyle: (PaletteStyle) -> Unit,
    onSetSeedColor: (Int) -> Unit,
    onSetIconShape: (IconShape) -> Unit,
    onSetIconThemeMode: (IconThemeMode) -> Unit,
    onSetIconScale: (Float) -> Unit,
    onSetFolderPreviewStyle: (FolderPreviewStyle) -> Unit,
    onSetActiveIconPack: (String?) -> Unit,
    onSetGridSize: (Int, Int) -> Unit,
    onSetDrawerColumns: (Int) -> Unit,
    onSetHomeMainPage: (Int) -> Unit,
    onSetLockHomeLayout: (Boolean) -> Unit,
    onSetShowHomeLabels: (Boolean) -> Unit,
    onSetShowDrawerLabels: (Boolean) -> Unit,
    onSetShowAtAGlance: (Boolean) -> Unit,
    onSetHomeHeaderStyle: (HomeHeaderStyle) -> Unit,
    onSetShowWeather: (Boolean) -> Unit,
    onSetShowMediaInHeader: (Boolean) -> Unit,
    onSetWeatherCity: (String) -> Unit,
    onSetEnableSmartFeedPage: (Boolean) -> Unit,
    onSetSmartFeedShowMedia: (Boolean) -> Unit,
    onSetSmartFeedShowControls: (Boolean) -> Unit,
    onSetSmartFeedShowNote: (Boolean) -> Unit,
    onSetShowSearchInDock: (Boolean) -> Unit,
    onSetShowSuggestedApps: (Boolean) -> Unit,
    onSetShowDrawerCategories: (Boolean) -> Unit,
    onSetHideHiddenTabCompletely: (Boolean) -> Unit,
    onSetLockHiddenWithBiometrics: (Boolean) -> Unit,
    onSetSearchContactsEnabled: (Boolean) -> Unit,
    onSetSearchSettingsEnabled: (Boolean) -> Unit,
    onSetEnterLaunchesFirstResult: (Boolean) -> Unit,
    onSetHideKeyboardOnScroll: (Boolean) -> Unit,
    onSetSwipeDownAction: (SwipeDownAction) -> Unit,
    onSetDoubleTapAction: (DoubleTapAction) -> Unit,
    onSetShowNotificationDots: (Boolean) -> Unit,
    onSetAppAnimationStyle: (AppAnimationStyle) -> Unit,
    onSetPageTransitionStyle: (PageTransitionStyle) -> Unit,
    onSetAnimationSpeed: (Float) -> Unit,
    onSetWallpaperZoomOnLaunch: (Boolean) -> Unit,
    onSetWallpaperParallax: (Float) -> Unit,
    onSetDimWallpaperInDark: (Boolean) -> Unit,
    onSetDebugCheckerboard: (Boolean) -> Unit = {},
    onSetHideStatusBar: (Boolean) -> Unit,
    onSetGlassWidgets: (Boolean) -> Unit,
    onUpdateGlass: ((GlassDockSettings) -> GlassDockSettings) -> Unit,
    onSetAiEnabled: (Boolean) -> Unit = {},
    onSetAiProvider: (AiProvider) -> Unit = {},
    onSetAiModel: (String) -> Unit = {},
    onSetAiApiKey: (String) -> Unit = {},
    onSetAiBaseUrl: (String) -> Unit = {},
    onSetAiCatMoodAuto: (Boolean) -> Unit = {},
    onSetAiCatSoundEnabled: (Boolean) -> Unit = {},
    onSetAiSpeakReplies: (Boolean) -> Unit = {},
    voicePlayback: HerVoicePlaybackState = HerVoicePlaybackState(),
    onSetAiVoiceStyle: (AiVoiceStyle) -> Unit = {},
    onSetAiVoiceReplyMode: (AiVoiceReplyMode) -> Unit = {},
    onSetAiVoiceSpeed: (Float) -> Unit = {},
    onPreviewAiVoice: (AiVoiceStyle) -> Unit = {},
    onRefreshAiTrialStatus: () -> Unit = {},
    onOpenAiAssistantNow: () -> Unit = {},
    onPickWallpaper: (Uri, Boolean) -> Unit,
    onClearCustomWallpaperBg: () -> Unit,
    onToggleHiddenApp: (String) -> Unit,
    onExportFullBackup: ((String) -> Unit) -> Unit,
    onImportBackup: (String, (Boolean) -> Unit) -> Unit,
    onResetLayout: () -> Unit,
    onCheckUpdate: () -> Unit,
    onDownloadAndInstallUpdate: (HerStoreUpdateInfo) -> Unit,
    onInstallDownloadedUpdate: (File) -> Unit,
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
                onApplyPreset = onApplyPreset,
                onSetThemeMode = onSetThemeMode,
                onSetDarkScheduleHours = onSetDarkScheduleHours,
                onSetPaletteSource = onSetPaletteSource,
                onSetPaletteStyle = onSetPaletteStyle,
                onSetSeedColor = onSetSeedColor,
                onSetIconShape = onSetIconShape,
                onSetIconThemeMode = onSetIconThemeMode,
                onSetIconScale = onSetIconScale,
                onSetFolderPreviewStyle = onSetFolderPreviewStyle,
                onSetGridSize = onSetGridSize,
                onSetDrawerColumns = onSetDrawerColumns,
                onUpdateGlass = onUpdateGlass,
                onSetGlassWidgets = onSetGlassWidgets,
                onSetWallpaperParallax = onSetWallpaperParallax,
                onSetDebugCheckerboard = onSetDebugCheckerboard,
                onPickWallpaper = onPickWallpaper,
                onClearCustomWallpaperBg = onClearCustomWallpaperBg
            )

            SettingsPage.ANIMATIONS -> AnimationsSubscreen(
                settings = settings,
                onBack = { currentPage = SettingsPage.MAIN },
                onSetStyle = onSetAppAnimationStyle,
                onSetPageTransition = onSetPageTransitionStyle,
                onSetSpeed = onSetAnimationSpeed,
                onSetWallpaperZoom = onSetWallpaperZoomOnLaunch
            )

            SettingsPage.AI_ASSISTANT -> AiAssistantSubscreen(
                settings = settings,
                onBack = {
                    if (initialPage == SettingsPage.AI_ASSISTANT) onClose()
                    else currentPage = SettingsPage.MAIN
                },
                onSetAiEnabled = onSetAiEnabled,
                onSetAiProvider = onSetAiProvider,
                onSetAiModel = onSetAiModel,
                onSetAiApiKey = onSetAiApiKey,
                onSetAiBaseUrl = onSetAiBaseUrl,
                onSetAiCatMoodAuto = onSetAiCatMoodAuto,
                onSetAiCatSoundEnabled = onSetAiCatSoundEnabled,
                onSetAiSpeakReplies = onSetAiSpeakReplies,
                voicePlayback = voicePlayback,
                onSetAiVoiceStyle = onSetAiVoiceStyle,
                onSetAiVoiceReplyMode = onSetAiVoiceReplyMode,
                onSetAiVoiceSpeed = onSetAiVoiceSpeed,
                onPreviewAiVoice = onPreviewAiVoice,
                onRefreshTrial = onRefreshAiTrialStatus,
                onOpenAssistantNow = {
                    onClose()
                    onOpenAiAssistantNow()
                }
            )

            SettingsPage.HOME_GESTURES -> HomeAndGesturesSubscreen(
                settings = settings,
                pageCount = pageCount,
                onBack = { currentPage = SettingsPage.MAIN },
                onSetHomeMainPage = onSetHomeMainPage,
                onSetLockHomeLayout = onSetLockHomeLayout,
                onSetShowAtAGlance = onSetShowAtAGlance,
                onSetHomeHeaderStyle = onSetHomeHeaderStyle,
                onSetShowWeather = onSetShowWeather,
                onSetShowMediaInHeader = onSetShowMediaInHeader,
                onSetWeatherCity = onSetWeatherCity,
                onSetEnableSmartFeedPage = onSetEnableSmartFeedPage,
                onSetSmartFeedShowMedia = onSetSmartFeedShowMedia,
                onSetSmartFeedShowControls = onSetSmartFeedShowControls,
                onSetSmartFeedShowNote = onSetSmartFeedShowNote,
                onSetShowSearchInDock = onSetShowSearchInDock,
                onSetShowHomeLabels = onSetShowHomeLabels,
                onSetSwipeDownAction = onSetSwipeDownAction,
                onSetDoubleTapAction = onSetDoubleTapAction,
                onSetDimWallpaperInDark = onSetDimWallpaperInDark,
                onSetHideStatusBar = onSetHideStatusBar,
                onOpenWidgetsSheet = {
                    onClose()
                    onOpenWidgetsSheet()
                }
            )

            SettingsPage.NOTIFICATIONS -> NotificationsSubscreen(
                settings = settings,
                onBack = { currentPage = SettingsPage.MAIN },
                onSetShowDots = onSetShowNotificationDots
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
                onSetDrawerColumns = onSetDrawerColumns,
                onSetShowDrawerCategories = onSetShowDrawerCategories,
                onSetHideHiddenTabCompletely = onSetHideHiddenTabCompletely,
                onSetLockHiddenWithBiometrics = onSetLockHiddenWithBiometrics,
                onSetSearchContactsEnabled = onSetSearchContactsEnabled,
                onSetSearchSettingsEnabled = onSetSearchSettingsEnabled,
                onSetEnterLaunchesFirstResult = onSetEnterLaunchesFirstResult,
                onSetHideKeyboardOnScroll = onSetHideKeyboardOnScroll,
                onToggleHiddenApp = onToggleHiddenApp
            )

            SettingsPage.BACKUP -> BackupSubscreen(
                onBack = { currentPage = SettingsPage.MAIN },
                onExportFullBackup = onExportFullBackup,
                onImportBackup = onImportBackup,
                onResetLayout = onResetLayout
            )

            SettingsPage.ABOUT -> AboutAndUpdatesSubscreen(
                appVersionName = appVersionName,
                updateState = updateState,
                onBack = { currentPage = SettingsPage.MAIN },
                onCheckUpdate = onCheckUpdate,
                onDownloadAndInstallUpdate = onDownloadAndInstallUpdate,
                onInstallDownloadedUpdate = onInstallDownloadedUpdate
            )

            SettingsPage.MAIN -> PixelSettingsMainScreen(
                isDark = isDark,
                isDefaultHome = isDefaultHome,
                appVersionName = appVersionName,
                onBack = onClose,
                onLaunchDefaultHome = {
                    runCatching {
                        defaultHomeLauncher.launch(onRequestDefaultHomeIntent())
                    }.onFailure {
                        runCatching {
                            defaultHomeLauncher.launch(Intent(Settings.ACTION_HOME_SETTINGS))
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
    appVersionName: String,
    onBack: () -> Unit,
    onLaunchDefaultHome: () -> Unit,
    onNavigate: (SettingsPage) -> Unit,
    onOpenWidgets: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var searchQuery by remember { mutableStateOf("") }

    data class SettingEntry(
        val group: Int,
        val icon: ImageVector,
        val badgeColor: Color,
        val iconTint: Color,
        val title: String,
        val subtitle: String,
        val onClick: () -> Unit
    )

    val entries = remember(onNavigate, onOpenWidgets, appVersionName, scheme) {
        listOf(
            // Group 0: Внешний вид
            SettingEntry(
                group = 0,
                icon = Icons.Outlined.Palette,
                badgeColor = scheme.primaryContainer,
                iconTint = scheme.onPrimaryContainer,
                title = "Обои и стиль",
                subtitle = "Пресеты, цвета, два стекла и формы",
                onClick = { onNavigate(SettingsPage.WALLPAPER_STYLE) }
            ),
            SettingEntry(
                group = 0,
                icon = Icons.Outlined.Apps,
                badgeColor = scheme.secondaryContainer,
                iconTint = scheme.onSecondaryContainer,
                title = "Наборы значков",
                subtitle = "Сторонние Icon Packs",
                onClick = { onNavigate(SettingsPage.ICON_PACKS) }
            ),
            SettingEntry(
                group = 0,
                icon = Icons.Outlined.Animation,
                badgeColor = scheme.tertiaryContainer,
                iconTint = scheme.onTertiaryContainer,
                title = "Анимации",
                subtitle = "Плавное открытие и возврат 120 Гц",
                onClick = { onNavigate(SettingsPage.ANIMATIONS) }
            ),
            // Group 1: Рабочий стол и меню
            SettingEntry(
                group = 1,
                icon = Icons.Outlined.Home,
                badgeColor = scheme.primaryContainer,
                iconTint = scheme.onPrimaryContainer,
                title = "Главный экран и жесты",
                subtitle = "Глава, свайпы, блокировка, лента",
                onClick = { onNavigate(SettingsPage.HOME_GESTURES) }
            ),
            SettingEntry(
                group = 1,
                icon = Icons.Outlined.Visibility,
                badgeColor = scheme.secondaryContainer,
                iconTint = scheme.onSecondaryContainer,
                title = "Меню приложений",
                subtitle = "Колонки, рекомендации, скрытые",
                onClick = { onNavigate(SettingsPage.DRAWER_HIDDEN) }
            ),
            SettingEntry(
                group = 1,
                icon = Icons.Outlined.Notifications,
                badgeColor = scheme.tertiaryContainer,
                iconTint = scheme.onTertiaryContainer,
                title = "Уведомления",
                subtitle = "Точки на значках и превью в меню",
                onClick = { onNavigate(SettingsPage.NOTIFICATIONS) }
            ),
            SettingEntry(
                group = 1,
                icon = Icons.Outlined.Widgets,
                badgeColor = scheme.primaryContainer,
                iconTint = scheme.onPrimaryContainer,
                title = "Виджеты",
                subtitle = "Встроенные и системные виджеты",
                onClick = onOpenWidgets
            ),
            // Group 2: ИИ и система
            SettingEntry(
                group = 2,
                icon = Icons.Outlined.AutoAwesome,
                badgeColor = scheme.tertiaryContainer,
                iconTint = scheme.onTertiaryContainer,
                title = "HerAi · ИИ-ассистент",
                subtitle = "Котик HerMax, советы по Her-приложениям и свой ключ",
                onClick = { onNavigate(SettingsPage.AI_ASSISTANT) }
            ),
            SettingEntry(
                group = 2,
                icon = Icons.Outlined.Backup,
                badgeColor = scheme.secondaryContainer,
                iconTint = scheme.onSecondaryContainer,
                title = "Резервная копия",
                subtitle = "JSON-бэкап и сброс сетки",
                onClick = { onNavigate(SettingsPage.BACKUP) }
            ),
            SettingEntry(
                group = 2,
                icon = Icons.Outlined.Info,
                badgeColor = scheme.surfaceContainerHighest,
                iconTint = scheme.onSurface,
                title = "О приложении",
                subtitle = "v$appVersionName · HerStore и GitHub",
                onClick = { onNavigate(SettingsPage.ABOUT) }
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

    val canvasBg = if (isDark) Color(0xFF0E1016) else scheme.surfaceContainer

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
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

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Настройки",
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 34.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.6).sp
            ),
            color = scheme.onSurface
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (!isDefaultHome) {
            val bannerBg = MonetColorEngine.bannerContainerColor(scheme, isDark)
            val bannerFg = MonetColorEngine.onBannerContainerColor(scheme, isDark)
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = bannerBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .clickable(onClick = onLaunchDefaultHome)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(bannerFg.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhoneAndroid,
                            contentDescription = null,
                            tint = bannerFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Завершите настройку",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = bannerFg
                        )
                        Text(
                            text = "Выбрать HerLauncher главным экраном",
                            style = MaterialTheme.typography.bodySmall,
                            color = bannerFg.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        } else {
            // Expressive M3 Hero Card: HerAi Spotlight
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = scheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .clickable { onNavigate(SettingsPage.AI_ASSISTANT) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    scheme.primaryContainer,
                                    scheme.tertiaryContainer.copy(alpha = 0.85f)
                                )
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(scheme.surface.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.cat_hermax_main),
                            contentDescription = "HerAi · Котик HerMax",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HerAi",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onPrimaryContainer
                        )
                        Text(
                            text = "ИИ экосистемы Her · Котик HerMax",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onPrimaryContainer.copy(alpha = 0.80f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            shape = CircleShape,
            color = scheme.surfaceContainerLowest,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Поиск по настройкам",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val groups = remember(filtered, searchQuery) {
            if (searchQuery.isNotBlank()) {
                if (filtered.isEmpty()) emptyList() else listOf(null to filtered)
            } else {
                listOf(
                    "Оформление" to filtered.filter { it.group == 0 },
                    "Рабочий стол" to filtered.filter { it.group == 1 },
                    "Система и ИИ" to filtered.filter { it.group == 2 }
                ).filter { it.second.isNotEmpty() }
            }
        }

        val itemCardColor = if (isDark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest

        groups.forEachIndexed { groupIndex, (header, items) ->
            if (header != null) {
                Text(
                    text = header,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.primary,
                    modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
                items.forEachIndexed { idx, entry ->
                    val topR = if (idx == 0) 22.dp else 6.dp
                    val botR = if (idx == items.lastIndex) 22.dp else 6.dp
                    val segShape = RoundedCornerShape(
                        topStart = topR,
                        topEnd = topR,
                        bottomStart = botR,
                        bottomEnd = botR
                    )

                    Surface(
                        shape = segShape,
                        color = itemCardColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(segShape)
                            .clickable(onClick = entry.onClick)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(entry.badgeColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = entry.icon,
                                    contentDescription = null,
                                    tint = entry.iconTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 16.sp
                                    ),
                                    color = scheme.onSurface
                                )
                                Text(
                                    text = entry.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (groupIndex < groups.lastIndex) {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        Spacer(modifier = Modifier.height(26.dp))
    }
}

@Composable
private fun AnimationsSubscreen(
    settings: LauncherSettings,
    onBack: () -> Unit,
    onSetStyle: (AppAnimationStyle) -> Unit,
    onSetPageTransition: (PageTransitionStyle) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetWallpaperZoom: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val demoAnim = remember { Animatable(1f) }

    fun triggerDemo() {
        scope.launch {
            val peak = when (settings.appAnimationStyle) {
                AppAnimationStyle.PIXEL_SPRING -> 1.09f
                AppAnimationStyle.FLUID_ZOOM -> 1.15f
                AppAnimationStyle.SNAPPY -> 1.04f
                AppAnimationStyle.OFF -> 1.0f
            }
            if (peak == 1f) return@launch
            val stiff = Spring.StiffnessMediumLow * settings.animationSpeed
            demoAnim.snapTo(0.88f)
            demoAnim.animateTo(peak, spring(dampingRatio = 0.72f, stiffness = stiff * 1.4f))
            demoAnim.animateTo(1.0f, spring(dampingRatio = 0.68f, stiffness = stiff))
        }
    }

    SubscreenScaffold(title = "Анимации", onBack = onBack) {
        // Interactive interruptible 120Hz sandbox
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = scheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(26.dp))
                .clickable { triggerDemo() }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.graphicsLayer {
                        val s = demoAnim.value
                        scaleX = s
                        scaleY = s
                    }
                ) {
                    listOf(scheme.primary, scheme.secondary, scheme.tertiary, scheme.primaryContainer).forEach { col ->
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(col)
                                .clickable { triggerDemo() }
                        )
                    }
                }
                Text(
                    text = "Нажмите на значки для проверки",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                AppAnimationStyle.entries.forEach { style ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onSetStyle(style)
                                triggerDemo()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(style.title, style = MaterialTheme.typography.titleMedium)
                            Text(style.subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        if (settings.appAnimationStyle == style) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.primary)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Скорость (${String.format("%.1f", settings.animationSpeed)}×)",
            style = MaterialTheme.typography.titleMedium
        )
        Slider(
            value = settings.animationSpeed,
            onValueChange = onSetSpeed,
            valueRange = 0.5f..1.6f
        )

        SettingsSwitchRow(
            title = "Зум обоев при запуске",
            subtitle = "Плавный эффект глубины фона при переходе",
            checked = settings.wallpaperZoomOnLaunch,
            onCheckedChange = onSetWallpaperZoom
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text("Перелистывание страниц", style = MaterialTheme.typography.titleMedium, color = scheme.primary)
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                PageTransitionStyle.entries.forEach { transition ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSetPageTransition(transition) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(transition.title, style = MaterialTheme.typography.titleMedium)
                            Text(transition.subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        if (settings.pageTransitionStyle == transition) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeAndGesturesSubscreen(
    settings: LauncherSettings,
    pageCount: Int,
    onBack: () -> Unit,
    onSetHomeMainPage: (Int) -> Unit,
    onSetLockHomeLayout: (Boolean) -> Unit,
    onSetShowAtAGlance: (Boolean) -> Unit,
    onSetHomeHeaderStyle: (HomeHeaderStyle) -> Unit,
    onSetShowWeather: (Boolean) -> Unit,
    onSetShowMediaInHeader: (Boolean) -> Unit,
    onSetWeatherCity: (String) -> Unit,
    onSetEnableSmartFeedPage: (Boolean) -> Unit,
    onSetSmartFeedShowMedia: (Boolean) -> Unit,
    onSetSmartFeedShowControls: (Boolean) -> Unit,
    onSetSmartFeedShowNote: (Boolean) -> Unit,
    onSetShowSearchInDock: (Boolean) -> Unit,
    onSetShowHomeLabels: (Boolean) -> Unit,
    onSetSwipeDownAction: (SwipeDownAction) -> Unit,
    onSetDoubleTapAction: (DoubleTapAction) -> Unit,
    onSetDimWallpaperInDark: (Boolean) -> Unit,
    onSetDebugCheckerboard: (Boolean) -> Unit = {},
    onSetHideStatusBar: (Boolean) -> Unit,
    onOpenWidgetsSheet: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var cityDraft by remember(settings.weatherCity) { mutableStateOf(settings.weatherCity) }
    val lockServiceEnabled = remember(settings.doubleTapAction) {
        HerLockAccessibilityService.isEnabled(context)
    }

    SubscreenScaffold(title = "Главный экран и жесты", onBack = onBack) {
        Text("Шапка рабочего стола", style = MaterialTheme.typography.titleMedium, color = scheme.primary)
        Spacer(modifier = Modifier.height(6.dp))
        SettingsSwitchRow(
            title = "Верхняя панель (Глава)",
            subtitle = "Дата, часы, погода и плеер",
            checked = settings.showAtAGlance,
            onCheckedChange = onSetShowAtAGlance
        )
        if (settings.showAtAGlance) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomeHeaderStyle.entries.forEach { style ->
                    FilterChip(
                        selected = settings.homeHeaderStyle == style,
                        onClick = { onSetHomeHeaderStyle(style) },
                        label = { Text(style.title) },
                        shape = CircleShape
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = settings.homeHeaderStyle.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            SettingsSwitchRow(
                title = "Мини-плеер в шапке",
                subtitle = "Управление музыкой прямо на главном экране",
                checked = settings.showMediaInHeader,
                onCheckedChange = onSetShowMediaInHeader
            )
            SettingsSwitchRow(
                title = "Погода",
                subtitle = "Температура в выбранном городе",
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
                        label = { Text("Город") },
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

        Spacer(modifier = Modifier.height(12.dp))
        Text("Левая смарт-страница", style = MaterialTheme.typography.titleMedium, color = scheme.primary)
        Spacer(modifier = Modifier.height(6.dp))
        SettingsSwitchRow(
            title = "Смарт-хаб слева",
            subtitle = "Свайп влево с первой страницы: плеер, тумблеры, память и заметка",
            checked = settings.enableSmartFeedPage,
            onCheckedChange = onSetEnableSmartFeedPage
        )
        if (settings.enableSmartFeedPage) {
            SettingsSwitchRow(
                title = "Карточка плеера",
                subtitle = "Обложка и управление активным треком",
                checked = settings.smartFeedShowMedia,
                onCheckedChange = onSetSmartFeedShowMedia
            )
            SettingsSwitchRow(
                title = "Быстрые тумблеры и система",
                subtitle = "Фонарик, Wi-Fi, громкость, ОЗУ и накопитель",
                checked = settings.smartFeedShowControls,
                onCheckedChange = onSetSmartFeedShowControls
            )
            SettingsSwitchRow(
                title = "Быстрая заметка",
                subtitle = "Текстовая карточка на левой панели",
                checked = settings.smartFeedShowNote,
                onCheckedChange = onSetSmartFeedShowNote
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text("Сетка и жесты", style = MaterialTheme.typography.titleMedium, color = scheme.primary)
        Spacer(modifier = Modifier.height(6.dp))
        if (pageCount > 1) {
            Text(
                text = "Главная страница",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (p in 0 until pageCount) {
                    FilterChip(
                        selected = settings.homeMainPage.coerceIn(0, pageCount - 1) == p,
                        onClick = { onSetHomeMainPage(p) },
                        label = { Text("Страница ${p + 1}") },
                        shape = CircleShape
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
        SettingsSwitchRow(
            title = "Заблокировать сетку",
            subtitle = "Защищает значки и виджеты от случайного перемещения",
            checked = settings.lockHomeLayout,
            onCheckedChange = onSetLockHomeLayout
        )
        SettingsSwitchRow(
            title = "Поиск в доке",
            subtitle = "Строка поиска в нижней панели",
            checked = settings.showSearchInDock,
            onCheckedChange = onSetShowSearchInDock
        )
        SettingsSwitchRow(
            title = "Подписи на экране",
            subtitle = "Названия под значками и папками",
            checked = settings.showHomeLabels,
            onCheckedChange = onSetShowHomeLabels
        )
        SettingsSwitchRow(
            title = "Затемнять обои в тёмной теме",
            subtitle = "Повышает читаемость значков ночью",
            checked = settings.dimWallpaperInDark,
            onCheckedChange = onSetDimWallpaperInDark
        )
        SettingsSwitchRow(
            title = "Скрыть строку состояния",
            subtitle = "Полноэкранный рабочий стол",
            checked = settings.hideStatusBar,
            onCheckedChange = onSetHideStatusBar
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text("Свайп вниз", style = MaterialTheme.typography.titleMedium, color = scheme.primary)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SwipeDownAction.entries.forEach { action ->
                FilterChip(
                    selected = settings.swipeDownAction == action,
                    onClick = { onSetSwipeDownAction(action) },
                    label = { Text(action.title) },
                    shape = CircleShape
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Двойное касание по пустому месту", style = MaterialTheme.typography.titleMedium, color = scheme.primary)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DoubleTapAction.entries.forEach { action ->
                FilterChip(
                    selected = settings.doubleTapAction == action,
                    onClick = {
                        onSetDoubleTapAction(action)
                        if (action == DoubleTapAction.LOCK_SCREEN && !HerLockAccessibilityService.isEnabled(context)) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    },
                    label = { Text(action.title) },
                    shape = CircleShape
                )
            }
        }
        if (settings.doubleTapAction == DoubleTapAction.LOCK_SCREEN && !lockServiceEnabled) {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Открыть Специальные возможности для блокировки")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onOpenWidgetsSheet,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Добавить виджет")
        }
    }
}

@Composable
private fun NotificationsSubscreen(
    settings: LauncherSettings,
    onBack: () -> Unit,
    onSetShowDots: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val granted = remember(settings.showNotificationDots) {
        HerNotificationListenerService.isEnabled(context)
    }

    SubscreenScaffold(title = "Уведомления", onBack = onBack) {
        SettingsSwitchRow(
            title = "Точки уведомлений",
            subtitle = "Индикатор на значках и превью при удержании",
            checked = settings.showNotificationDots,
            onCheckedChange = onSetShowDots
        )

        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (granted) scheme.primaryContainer.copy(alpha = 0.55f) else scheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (granted) "Доступ к уведомлениям разрешён" else "Нужен доступ к уведомлениям",
                    style = MaterialTheme.typography.titleMedium
                )
                if (!granted) {
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Выдать разрешение")
                    }
                }
            }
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
                    subtitle = "Material You",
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
                Text("Форма значков")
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
    onSetDrawerColumns: (Int) -> Unit,
    onSetShowDrawerCategories: (Boolean) -> Unit,
    onSetHideHiddenTabCompletely: (Boolean) -> Unit,
    onSetLockHiddenWithBiometrics: (Boolean) -> Unit,
    onSetSearchContactsEnabled: (Boolean) -> Unit,
    onSetSearchSettingsEnabled: (Boolean) -> Unit,
    onSetEnterLaunchesFirstResult: (Boolean) -> Unit,
    onSetHideKeyboardOnScroll: (Boolean) -> Unit,
    onToggleHiddenApp: (String) -> Unit
) {
    val context = LocalContext.current
    val hiddenApps = remember(allApps, settings.hiddenAppKeys) {
        allApps.filter { it.key in settings.hiddenAppKeys }
    }
    val canBio = remember { BiometricAuthHelper.canAuthenticate(context) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetSearchContactsEnabled(granted)
    }

    SubscreenScaffold(title = "Меню приложений", onBack = onBack) {
        SettingsSwitchRow(
            title = "Рекомендуемые",
            subtitle = "Верхний ряд часто открываемых",
            checked = settings.showSuggestedAppsInDrawer,
            onCheckedChange = onSetShowSuggestedApps
        )
        SettingsSwitchRow(
            title = "Категории сверху",
            subtitle = "Фильтр «Все / Общение / Медиа / Игры» в меню",
            checked = settings.showDrawerCategories,
            onCheckedChange = onSetShowDrawerCategories
        )
        SettingsSwitchRow(
            title = "Подписи",
            subtitle = "Названия под значками",
            checked = settings.showDrawerLabels,
            onCheckedChange = onSetShowDrawerLabels
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text("Колонки", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 5).forEach { cols ->
                FilterChip(
                    selected = settings.drawerColumns == cols,
                    onClick = { onSetDrawerColumns(cols) },
                    label = { Text("$cols в ряд") },
                    shape = CircleShape
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("Поиск в меню", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(6.dp))
        SettingsSwitchRow(
            title = "Поиск контактов",
            subtitle = "Быстрый звонок и SMS прямо из строки поиска",
            checked = settings.searchContactsEnabled,
            onCheckedChange = { enabled ->
                if (!enabled) {
                    onSetSearchContactsEnabled(false)
                } else {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_CONTACTS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) onSetSearchContactsEnabled(true)
                    else contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
            }
        )
        SettingsSwitchRow(
            title = "Настройки и конвертер",
            subtitle = "Разделы Android и пересчёт единиц (например, 10 км)",
            checked = settings.searchSettingsEnabled,
            onCheckedChange = onSetSearchSettingsEnabled
        )
        SettingsSwitchRow(
            title = "Enter запускает первый результат",
            subtitle = "Быстрый старт приложения кнопкой поиска на клавиатуре",
            checked = settings.enterLaunchesFirstResult,
            onCheckedChange = onSetEnterLaunchesFirstResult
        )
        SettingsSwitchRow(
            title = "Скрывать клавиатуру при прокрутке",
            subtitle = "Удобный просмотр длинного списка приложений",
            checked = settings.hideKeyboardOnScroll,
            onCheckedChange = onSetHideKeyboardOnScroll
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Скрытые (${hiddenApps.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(6.dp))
        SettingsSwitchRow(
            title = "Защита биометрией или PIN",
            subtitle = if (canBio) "Отпечаток или код экрана при открытии скрытых" else "Установите блокировку экрана в системе",
            checked = settings.lockHiddenWithBiometrics,
            onCheckedChange = onSetLockHiddenWithBiometrics
        )
        SettingsSwitchRow(
            title = "Скрыть вкладку «Скрытые»",
            subtitle = "Убирает вкладку из меню — открыть можно запросом «скрытые» или «hidden»",
            checked = settings.hideHiddenTabCompletely,
            onCheckedChange = onSetHideHiddenTabCompletely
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackupSubscreen(
    onBack: () -> Unit,
    onExportFullBackup: ((String) -> Unit) -> Unit,
    onImportBackup: (String, (Boolean) -> Unit) -> Unit,
    onResetLayout: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scheme = MaterialTheme.colorScheme
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var showImportSheet by remember { mutableStateOf(false) }
    var showResetSheet by remember { mutableStateOf(false) }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri != null && json != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                statusMsg = "Полный бэкап сохранён в файл"
            }.onFailure {
                statusMsg = "Не удалось сохранить файл"
            }
        }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                statusMsg = "Пустой или недоступный файл"
            } else {
                onImportBackup(text) { ok ->
                    statusMsg = if (ok) "Настройки и рабочий стол восстановлены" else "Неверный формат JSON"
                }
            }
        }
    }

    SubscreenScaffold(title = "Резервная копия", onBack = onBack) {
        Button(
            onClick = {
                onExportFullBackup { json ->
                    pendingExportJson = json
                    saveFileLauncher.launch("HerLauncher-backup.json")
                }
            },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Экспорт в файл (.json)")
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = { openFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Импорт из файла (.json)")
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                onExportFullBackup { json ->
                    clipboard.setText(AnnotatedString(json))
                    statusMsg = "Скопировано в буфер обмена"
                }
            },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Скопировать в буфер (JSON)")
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = { showImportSheet = true },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Вставить JSON текстом")
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = { showResetSheet = true },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Сбросить рабочий стол", color = scheme.error)
        }

        statusMsg?.let { msg ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = msg,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.primary
            )
        }
    }

    if (showImportSheet) {
        var jsonDraft by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showImportSheet = false },
            containerColor = scheme.surfaceContainerLow,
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
                Text("Импорт JSON", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = jsonDraft,
                    onValueChange = { jsonDraft = it },
                    label = { Text("JSON раскладки") },
                    maxLines = 6,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onImportBackup(jsonDraft) { ok ->
                            statusMsg = if (ok) "Раскладка восстановлена" else "Неверный JSON"
                        }
                        showImportSheet = false
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Применить")
                }
            }
        }
    }

    if (showResetSheet) {
        ModalBottomSheet(
            onDismissRequest = { showResetSheet = false },
            containerColor = scheme.surfaceContainerLow,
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
                Text("Сбросить рабочий стол?", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Папки и расположение значков вернутся к исходному виду.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        onResetLayout()
                        showResetSheet = false
                        statusMsg = "Сетка сброшена"
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Сбросить")
                }
            }
        }
    }
}

@Composable
private fun AboutAndUpdatesSubscreen(
    appVersionName: String,
    updateState: UpdateCheckUiState,
    onBack: () -> Unit,
    onCheckUpdate: () -> Unit,
    onDownloadAndInstallUpdate: (HerStoreUpdateInfo) -> Unit,
    onInstallDownloadedUpdate: (File) -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    SubscreenScaffold(title = "О приложении", onBack = onBack) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("HerLauncher", style = MaterialTheme.typography.titleLarge)
                Text("Версия $appVersionName", style = MaterialTheme.typography.bodyMedium, color = scheme.primary)
                Text("com.herlauncher.app · @dlz10", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Обновления HerStore", style = MaterialTheme.typography.titleMedium)

                when (updateState) {
                    UpdateCheckUiState.Idle -> {
                        Button(
                            onClick = onCheckUpdate,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Проверить обновления")
                        }
                    }
                    UpdateCheckUiState.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Проверка...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is UpdateCheckUiState.Ready -> {
                        val info = updateState.info
                        if (info.isUpdateAvailable) {
                            Text(
                                "Доступна версия ${info.latestVersion} (${info.sizeMb})",
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.primary
                            )
                            if (info.notes.isNotBlank()) {
                                Text(info.notes, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                            }
                            Button(
                                onClick = { onDownloadAndInstallUpdate(info) },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Загрузить и установить")
                            }
                            OutlinedButton(
                                onClick = { openUrl(info.storeUrl) },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Открыть в HerStore")
                            }
                        } else {
                            Text(
                                "Установлена актуальная версия ($appVersionName)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.primary
                            )
                            OutlinedButton(
                                onClick = onCheckUpdate,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Проверить снова")
                            }
                        }
                    }
                    is UpdateCheckUiState.Downloading -> {
                        Text(
                            text = "Загрузка ${updateState.info.latestVersion}: ${(updateState.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.primary
                        )
                        LinearProgressIndicator(
                            progress = { updateState.progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    is UpdateCheckUiState.ReadyToInstall -> {
                        Text(
                            text = "Версия ${updateState.info.latestVersion} проверена по SHA-256",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.primary
                        )
                        Button(
                            onClick = { onInstallDownloadedUpdate(updateState.apkFile) },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Установить обновление")
                        }
                    }
                    is UpdateCheckUiState.Error -> {
                        Text(updateState.message, style = MaterialTheme.typography.bodyMedium, color = scheme.error)
                        OutlinedButton(
                            onClick = onCheckUpdate,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Повторить")
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { openUrl("https://herstore.pages.dev/#app=herlauncher") },
                shape = CircleShape,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("HerStore")
            }
            OutlinedButton(
                onClick = { openUrl("https://github.com/10dlz/HerLauncher") },
                shape = CircleShape,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("GitHub")
            }
        }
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
            Spacer(modifier = Modifier.height(24.dp))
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

@Composable
private fun AiAssistantSubscreen(
    settings: LauncherSettings,
    onBack: () -> Unit,
    onSetAiEnabled: (Boolean) -> Unit,
    onSetAiProvider: (AiProvider) -> Unit,
    onSetAiModel: (String) -> Unit,
    onSetAiApiKey: (String) -> Unit,
    onSetAiBaseUrl: (String) -> Unit,
    onSetAiCatMoodAuto: (Boolean) -> Unit,
    onSetAiCatSoundEnabled: (Boolean) -> Unit,
    onSetAiSpeakReplies: (Boolean) -> Unit,
    voicePlayback: HerVoicePlaybackState,
    onSetAiVoiceStyle: (AiVoiceStyle) -> Unit,
    onSetAiVoiceReplyMode: (AiVoiceReplyMode) -> Unit,
    onSetAiVoiceSpeed: (Float) -> Unit,
    onPreviewAiVoice: (AiVoiceStyle) -> Unit,
    onRefreshTrial: () -> Unit,
    onOpenAssistantNow: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    var apiKeyDraft by remember(settings.aiApiKey) { mutableStateOf(settings.aiApiKey) }
    var modelDraft by remember(settings.aiModel) { mutableStateOf(settings.aiModel) }
    var baseUrlDraft by remember(settings.aiBaseUrl) { mutableStateOf(settings.aiBaseUrl) }
    var showApiKey by remember { mutableStateOf(false) }

    SubscreenScaffold(title = "HerAi", onBack = onBack) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = scheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.cat_hermax_main),
                    contentDescription = "HerAi · Котик HerMax",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(66.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "HerAi",
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onPrimaryContainer
                    )
                    Text(
                        text = "Умный ИИ с котиком HerMax: знает настройки HerLauncher, HerMax, HerGram, HerTok, HerTube и HerStore, открывает приложения и отвечает на любые вопросы.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = onOpenAssistantNow,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Открыть HerAi")
        }

        Spacer(modifier = Modifier.height(10.dp))

        SettingsSwitchRow(
            title = "Показывать HerAi",
            subtitle = "Иконка котика HerMax в доке, меню и свайпе",
            checked = settings.aiEnabled,
            onCheckedChange = onSetAiEnabled
        )

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isOwnerKey = settings.aiApiKey.trim().startsWith("hl_dlz10_")
                    Text(
                        text = when {
                            isOwnerKey -> "Активен безлимит владельца (@dlz10)"
                            settings.hasCustomAiKey -> "Активен ваш API-ключ"
                            else -> "Пробный период (Бесплатный ИИ)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.primary
                    )
                    IconButton(onClick = onRefreshTrial, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Обновить лимит", modifier = Modifier.size(18.dp))
                    }
                }
                if (!settings.hasCustomAiKey) {
                    val progress = (settings.aiTrialRemaining.toFloat() / settings.aiTrialMaxCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                    )
                    Text(
                        text = "Осталось ${settings.aiTrialRemaining} из ${settings.aiTrialMaxCount} бесплатных запросов (HerAi · GPT-OSS 120B на сервере HerStore). После лимита или по желанию можно вставить свой ключ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = if (settings.aiApiKey.trim().startsWith("hl_dlz10_")) {
                            "Запросы идут напрямую через ваш безлимитный сервер HerStore без ограничений и смены Base URL."
                        } else {
                            "Запросы идут напрямую через ваш ключ (${settings.aiProvider.title}), пробный лимит не тратится."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Провайдер и модель (Qwen 3.5 по умолчанию)", style = MaterialTheme.typography.titleMedium, color = scheme.primary)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiProvider.entries.forEach { provider ->
                FilterChip(
                    selected = settings.aiProvider == provider,
                    onClick = { onSetAiProvider(provider) },
                    label = { Text(provider.title) },
                    shape = CircleShape
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Пресеты Qwen 3.5", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiQwenPresets.list
                .filter { settings.aiProvider == AiProvider.CUSTOM || it.provider == settings.aiProvider }
                .forEach { preset ->
                    FilterChip(
                        selected = modelDraft.equals(preset.id, ignoreCase = true),
                        onClick = {
                            modelDraft = preset.id
                            onSetAiModel(preset.id)
                        },
                        label = { Text(preset.label) },
                        shape = CircleShape
                    )
                }
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = modelDraft,
            onValueChange = {
                modelDraft = it
                onSetAiModel(it)
            },
            label = { Text("Модель ИИ") },
            placeholder = { Text(AiQwenPresets.DEFAULT_MODEL_ID) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = apiKeyDraft,
            onValueChange = {
                apiKeyDraft = it
                onSetAiApiKey(it)
            },
            label = { Text("Свой API-ключ (опционально)") },
            placeholder = { Text("sk-or-v1-... или DashScope ключ") },
            singleLine = true,
            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                Row {
                    IconButton(onClick = { showApiKey = !showApiKey }) {
                        Icon(
                            imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "Показать или скрыть ключ"
                        )
                    }
                    if (apiKeyDraft.isBlank()) {
                        IconButton(onClick = {
                            val pasted = clipboard.getText()?.text?.trim().orEmpty()
                            if (pasted.isNotEmpty()) {
                                apiKeyDraft = pasted
                                onSetAiApiKey(pasted)
                            }
                        }) {
                            Icon(Icons.Outlined.Key, contentDescription = "Вставить из буфера")
                        }
                    }
                }
            },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (apiKeyDraft.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = {
                apiKeyDraft = ""
                onSetAiApiKey("")
            }) {
                Text("Очистить ключ и вернуться на пробный период")
            }
        }

        if (settings.aiProvider == AiProvider.CUSTOM || settings.aiBaseUrl.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = baseUrlDraft,
                onValueChange = {
                    baseUrlDraft = it
                    onSetAiBaseUrl(it)
                },
                label = { Text("Base URL (OpenAI-совместимый)") },
                placeholder = { Text(settings.aiProvider.defaultBaseUrl) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Озвучка Gemini", style = MaterialTheme.typography.titleMedium, color = scheme.primary)
        Spacer(modifier = Modifier.height(8.dp))

        val isPreviewingCurrent = voicePlayback.messageId == "preview_${settings.aiVoiceStyle.voiceId}" && voicePlayback.isActive

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Голос: ${settings.aiVoiceStyle.title}",
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.onSurface
                        )
                        Text(
                            text = settings.aiVoiceStyle.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { onPreviewAiVoice(settings.aiVoiceStyle) },
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            when {
                                isPreviewingCurrent && voicePlayback.isLoading -> "Загрузка..."
                                isPreviewingCurrent && voicePlayback.isPlaying -> "Стоп"
                                else -> "Прослушать"
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiVoiceStyle.entries.forEach { voiceStyle ->
                        FilterChip(
                            selected = settings.aiVoiceStyle == voiceStyle,
                            onClick = {
                                onSetAiVoiceStyle(voiceStyle)
                                onPreviewAiVoice(voiceStyle)
                            },
                            label = { Text(voiceStyle.title) },
                            shape = CircleShape
                        )
                    }
                }

                Text(
                    text = "Режим озвучки",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiVoiceReplyMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.aiVoiceReplyMode == mode,
                            onClick = { onSetAiVoiceReplyMode(mode) },
                            label = { Text(mode.title) },
                            shape = CircleShape
                        )
                    }
                }
                Text(
                    text = settings.aiVoiceReplyMode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )

                Text(
                    text = "Скорость (${String.format(java.util.Locale.US, "%.2f", settings.aiVoiceSpeed).trimEnd('0').trimEnd('.')}×)",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface
                )
                Slider(
                    value = settings.aiVoiceSpeed,
                    onValueChange = onSetAiVoiceSpeed,
                    valueRange = 0.85f..1.4f
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("Котик HerMax", style = MaterialTheme.typography.titleMedium, color = scheme.primary)
        Spacer(modifier = Modifier.height(4.dp))
        SettingsSwitchRow(
            title = "Эмоции котика HerMax",
            subtitle = "Меняет образ когда слушает, говорит, думает и открывает",
            checked = settings.aiCatMoodAuto,
            onCheckedChange = onSetAiCatMoodAuto
        )
        SettingsSwitchRow(
            title = "Звук «Мяу!» при нажатии",
            subtitle = "Мяукает когда нажимаешь на котика в окне HerAi",
            checked = settings.aiCatSoundEnabled,
            onCheckedChange = onSetAiCatSoundEnabled
        )
    }
}
