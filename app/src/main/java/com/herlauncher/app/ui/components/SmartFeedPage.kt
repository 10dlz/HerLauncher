package com.herlauncher.app.ui.components

import android.content.Intent
import android.graphics.Rect
import android.provider.Settings
import android.view.View
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.data.DeviceHealthSnapshot
import com.herlauncher.app.data.MediaPlaybackState
import com.herlauncher.app.data.WeatherState
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.GlassStyle
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.service.AppNotificationBadge
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartFeedPage(
    layout: LauncherLayout,
    appMap: Map<String, AppInfo>,
    notificationBadges: Map<String, AppNotificationBadge>,
    settings: LauncherSettings,
    isDark: Boolean,
    weather: WeatherState?,
    mediaState: MediaPlaybackState,
    torchEnabled: Boolean,
    torchAvailable: Boolean,
    deviceSnapshot: DeviceHealthSnapshot,
    iconEngine: IconEngine,
    getDisplayLabel: (AppInfo) -> String,
    onToggleTorch: () -> Unit,
    onOpenInternet: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenVolume: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit,
    onOpenPlayerApp: () -> Unit,
    onUpdateSmartNote: (String) -> Unit,
    onLaunchApp: (AppInfo, View, Rect?) -> Unit,
    onOpenStyle: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    wallpaperBackdrop: ImageBitmap? = null,
    blurredBackdrop: ImageBitmap? = null,
    parallaxOffsetPx: Float = 0f
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val isLiquid = settings.glassDock.enabled && settings.glassDock.style == GlassStyle.LIQUID
    var showNoteSheet by remember { mutableStateOf(false) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val locale = remember { Locale("ru") }
    val timeText = remember(nowMs / 60_000L) {
        SimpleDateFormat("HH:mm", locale).format(Date(nowMs))
    }
    val dateText = remember(nowMs / 60_000L) {
        SimpleDateFormat("EEEE, d MMMM", locale).format(Date(nowMs))
            .replaceFirstChar { it.titlecase(locale) }
    }

    val topFrequentApps = remember(appMap, layout.appLaunchCounts, layout.recentAppKeys, settings.hiddenAppKeys) {
        val visibleMap = appMap.filterKeys { it !in settings.hiddenAppKeys }
        buildList {
            for (k in layout.recentAppKeys) {
                visibleMap[k]?.let { if (it !in this) add(it) }
            }
            layout.appLaunchCounts.entries
                .sortedByDescending { it.value }
                .mapNotNull { visibleMap[it.key] }
                .forEach { if (it !in this) add(it) }
            if (size < 4) {
                visibleMap.values.take(4 - size).forEach { if (it !in this) add(it) }
            }
        }.take(4)
    }

    val cardBg = if (isDark) {
        scheme.surfaceContainerHigh.copy(alpha = if (settings.glassWidgets) 0.72f else 0.92f)
    } else {
        scheme.surfaceContainerLowest.copy(alpha = if (settings.glassWidgets) 0.78f else 0.94f)
    }
    val cardRim = if (isLiquid) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.34f else 0.84f),
                scheme.primary.copy(alpha = 0.18f),
                Color.White.copy(alpha = if (isDark) 0.10f else 0.32f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.16f else 0.45f),
                scheme.outlineVariant.copy(alpha = 0.2f)
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Header Card (Flagship Material You Expressive Chapter Header)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            scheme.primaryContainer.copy(alpha = 0.90f),
                            scheme.tertiaryContainer.copy(alpha = 0.78f)
                        )
                    )
                )
                .border(1.dp, cardRim, RoundedCornerShape(32.dp))
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 48.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = scheme.onPrimaryContainer
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    if (weather != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (weather.isClearOrSunny) Icons.Outlined.WbSunny else Icons.Outlined.Cloud,
                                contentDescription = null,
                                tint = scheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${weather.city}: ${weather.tempCelsius}°C · ${weather.description}",
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalIconButton(onClick = onOpenStyle) {
                        Icon(Icons.Outlined.Palette, contentDescription = "Обои и стиль")
                    }
                    FilledTonalIconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Настройки")
                    }
                }
            }
        }

        val useCrystal = settings.glassWidgets && settings.glassDock.enabled && (wallpaperBackdrop != null || blurredBackdrop != null)

        // Flagship Media Player Card
        if (settings.smartFeedShowMedia) {
            SmartFeedGlassCard(
                useCrystal = useCrystal,
                glass = settings.glassDock,
                isDark = isDark,
                wallpaperBackdrop = wallpaperBackdrop,
                blurredBackdrop = blurredBackdrop,
                parallaxOffsetPx = parallaxOffsetPx,
                tintColor = cardBg,
                fallbackBg = cardBg,
                cardRim = cardRim,
                cornerRadiusDp = 28.dp,
                modifier = Modifier.clickable(enabled = mediaState.isActive) { onOpenPlayerApp() }
            ) {
                Box(modifier = Modifier.padding(16.dp)) {
                when {
                    !mediaState.hasListenerPermission -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(scheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = scheme.onPrimaryContainer)
                                }
                                Column {
                                    Text("Медиаплеер", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Нужен доступ к уведомлениям",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                },
                                shape = CircleShape
                            ) {
                                Text("Включить")
                            }
                        }
                    }

                    mediaState.isActive -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(scheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                if (mediaState.artwork != null) {
                                    Image(
                                        bitmap = mediaState.artwork,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        Icons.Outlined.MusicNote,
                                        contentDescription = null,
                                        tint = scheme.onPrimaryContainer,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mediaState.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (mediaState.artist.isNotBlank()) {
                                    Text(
                                        text = mediaState.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = onSkipPrev, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.SkipPrevious, contentDescription = null)
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = scheme.primary,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .clickable { onTogglePlayPause() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (mediaState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                            contentDescription = null,
                                            tint = scheme.onPrimary
                                        )
                                    }
                                }
                                IconButton(onClick = onSkipNext, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.SkipNext, contentDescription = null)
                                }
                            }
                        }
                    }

                    else -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(scheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = scheme.onSecondaryContainer)
                            }
                            Text(
                                text = "Ничего не играет",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            }
        }

        // Quick Controls + Device Telemetry Bento
        if (settings.smartFeedShowControls) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickControlTile(
                    icon = if (torchEnabled) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
                    label = "Фонарик",
                    active = torchEnabled,
                    enabled = torchAvailable,
                    cardBg = cardBg,
                    onClick = onToggleTorch,
                    modifier = Modifier.weight(1f)
                )
                QuickControlTile(
                    icon = Icons.Outlined.Wifi,
                    label = "Сеть",
                    active = false,
                    enabled = true,
                    cardBg = cardBg,
                    onClick = onOpenInternet,
                    modifier = Modifier.weight(1f)
                )
                QuickControlTile(
                    icon = Icons.Outlined.Bluetooth,
                    label = "Bluetooth",
                    active = false,
                    enabled = true,
                    cardBg = cardBg,
                    onClick = onOpenBluetooth,
                    modifier = Modifier.weight(1f)
                )
                QuickControlTile(
                    icon = Icons.AutoMirrored.Outlined.VolumeUp,
                    label = "Звук",
                    active = false,
                    enabled = true,
                    cardBg = cardBg,
                    onClick = onOpenVolume,
                    modifier = Modifier.weight(1f)
                )
            }

            SmartFeedGlassCard(
                useCrystal = useCrystal,
                glass = settings.glassDock,
                isDark = isDark,
                wallpaperBackdrop = wallpaperBackdrop,
                blurredBackdrop = blurredBackdrop,
                parallaxOffsetPx = parallaxOffsetPx,
                tintColor = cardBg,
                fallbackBg = cardBg,
                cardRim = cardRim,
                cornerRadiusDp = 24.dp
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DeviceStatItem(
                        icon = if (deviceSnapshot.isCharging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd,
                        value = "${deviceSnapshot.batteryPct}%",
                        label = "${deviceSnapshot.batteryTempC.toInt()}°C"
                    )
                    DeviceStatItem(
                        icon = Icons.Outlined.Memory,
                        value = "${String.format(Locale.US, "%.1f", deviceSnapshot.ramUsedGb)}/${String.format(Locale.US, "%.0f", deviceSnapshot.ramTotalGb)} ГБ",
                        label = "ОЗУ"
                    )
                    DeviceStatItem(
                        icon = Icons.Outlined.Storage,
                        value = "${deviceSnapshot.storageFreeGb} ГБ",
                        label = "Свободно"
                    )
                }
            }
            }
        }

        // Frequent Apps Card
        if (topFrequentApps.isNotEmpty()) {
            SmartFeedGlassCard(
                useCrystal = useCrystal,
                glass = settings.glassDock,
                isDark = isDark,
                wallpaperBackdrop = wallpaperBackdrop,
                blurredBackdrop = blurredBackdrop,
                parallaxOffsetPx = parallaxOffsetPx,
                tintColor = cardBg,
                fallbackBg = cardBg,
                cardRim = cardRim,
                cornerRadiusDp = 28.dp
            ) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    topFrequentApps.forEach { app ->
                        AppIconTile(
                            app = app,
                            displayLabel = getDisplayLabel(app),
                            iconEngine = iconEngine,
                            settings = settings,
                            isDark = isDark,
                            showLabel = true,
                            onWallpaperSurface = false,
                            hasNotificationDot = notificationBadges.containsKey(app.packageName),
                            onLaunch = { v, r -> onLaunchApp(app, v, r) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            }
        }

        // Quick Note Card
        if (settings.smartFeedShowNote) {
            SmartFeedGlassCard(
                useCrystal = useCrystal,
                glass = settings.glassDock,
                isDark = isDark,
                wallpaperBackdrop = wallpaperBackdrop,
                blurredBackdrop = blurredBackdrop,
                parallaxOffsetPx = parallaxOffsetPx,
                tintColor = scheme.secondaryContainer,
                fallbackBg = scheme.secondaryContainer.copy(alpha = if (settings.glassWidgets) 0.80f else 0.94f),
                cardRim = cardRim,
                cornerRadiusDp = 26.dp,
                modifier = Modifier.clickable { showNoteSheet = true }
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = null,
                        tint = scheme.onSecondaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = layout.smartFeedNote.ifBlank { "Заметка" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSecondaryContainer.copy(
                            alpha = if (layout.smartFeedNote.isBlank()) 0.68f else 1f
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }

    if (showNoteSheet) {
        var draft by remember(layout.smartFeedNote) { mutableStateOf(layout.smartFeedNote) }
        ModalBottomSheet(
            onDismissRequest = { showNoteSheet = false },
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
                Text("Заметка", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Текст заметки") },
                    maxLines = 5,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onUpdateSmartNote(draft.trim())
                        showNoteSheet = false
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Сохранить")
                }
            }
        }
    }
}

@Composable
private fun SmartFeedGlassCard(
    useCrystal: Boolean,
    glass: com.herlauncher.app.model.GlassDockSettings,
    isDark: Boolean,
    wallpaperBackdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap?,
    parallaxOffsetPx: Float,
    tintColor: Color,
    fallbackBg: Color,
    cardRim: Brush,
    cornerRadiusDp: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadiusDp)
    if (useCrystal) {
        CrystalGlassSurface(
            shape = shape,
            cornerRadiusDp = cornerRadiusDp.value,
            glass = glass,
            isDark = isDark,
            backdrop = wallpaperBackdrop,
            blurredBackdrop = blurredBackdrop,
            tintColor = tintColor,
            elevationDp = 8.dp,
            parallaxOffsetPx = parallaxOffsetPx,
            modifier = Modifier
                .fillMaxWidth()
                .then(modifier)
        ) {
            content()
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(fallbackBg)
                .border(1.dp, cardRim, shape)
                .then(modifier)
        ) {
            content()
        }
    }
}

@Composable
private fun QuickControlTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    cardBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val bg = when {
        active -> scheme.primaryContainer
        else -> cardBg
    }
    val fg = when {
        active -> scheme.onPrimaryContainer
        !enabled -> scheme.onSurface.copy(alpha = 0.38f)
        else -> scheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = bg,
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(21.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeviceStatItem(
    icon: ImageVector,
    value: String,
    label: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
        Column {
            Text(text = value, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        }
    }
}
