package com.herlauncher.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.herlauncher.app.icons.IconShapeHelper
import com.herlauncher.app.model.IconShape
import com.herlauncher.app.model.IconThemeMode
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.MonetPresets
import com.herlauncher.app.model.PaletteSource
import com.herlauncher.app.model.PaletteStyle
import com.herlauncher.app.model.ThemeMode

@Composable
fun WallpaperAndStyleScreen(
    settings: LauncherSettings,
    isDark: Boolean,
    wallpaperSeeds: List<Int>,
    wallpaperBackdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap?,
    onBack: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetPaletteSource: (PaletteSource) -> Unit,
    onSetPaletteStyle: (PaletteStyle) -> Unit,
    onSetSeedColor: (Int) -> Unit,
    onSetIconShape: (IconShape) -> Unit,
    onSetIconThemeMode: (IconThemeMode) -> Unit,
    onSetIconScale: (Float) -> Unit,
    onSetGridSize: (Int, Int) -> Unit,
    onUpdateGlass: ((com.herlauncher.app.model.GlassDockSettings) -> com.herlauncher.app.model.GlassDockSettings) -> Unit,
    onPickWallpaper: (Uri, Boolean) -> Unit,
    onClearCustomWallpaperBg: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var pendingWallpaperUri by remember { mutableStateOf<Uri?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pendingWallpaperUri = uri
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Bar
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
                text = "Обои и стиль",
                style = MaterialTheme.typography.headlineMedium,
                color = scheme.onSurface
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Miniature Home & Glass Dock Preview
            LiveStylePreviewCard(
                settings = settings,
                isDark = isDark,
                wallpaperBackdrop = wallpaperBackdrop,
                blurredBackdrop = blurredBackdrop
            )

            // Wallpaper & Palette Picker Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Выбрать фото / обои")
                }
                if (settings.useCustomWallpaperBackground) {
                    OutlinedButton(
                        onClick = onClearCustomWallpaperBg,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(Icons.Outlined.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Color Palette Section
            StyleSectionCard(title = "Палитра Material You") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaletteSource.entries.forEach { src ->
                        FilterChip(
                            selected = settings.paletteSource == src,
                            onClick = { onSetPaletteSource(src) },
                            label = { Text(src.title) },
                            shape = CircleShape
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (settings.paletteSource == PaletteSource.WALLPAPER_SYSTEM ||
                    settings.paletteSource == PaletteSource.WALLPAPER_IMAGE
                ) {
                    Text(
                        text = "Оттенки из обоев",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        wallpaperSeeds.forEach { argb ->
                            SwatchCircle(
                                seedColor = Color(argb),
                                selected = settings.seedColorArgb == argb && settings.paletteSource == PaletteSource.PRESET,
                                onClick = { onSetSeedColor(argb) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Text(
                    text = "Готовые палитры",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MonetPresets.list.forEach { preset ->
                        SwatchCircle(
                            seedColor = Color(preset.seedArgb),
                            selected = settings.seedColorArgb == preset.seedArgb &&
                                settings.paletteSource == PaletteSource.PRESET,
                            onClick = { onSetSeedColor(preset.seedArgb) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Характер палитры",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaletteStyle.entries.forEach { style ->
                        FilterChip(
                            selected = settings.paletteStyle == style,
                            onClick = { onSetPaletteStyle(style) },
                            label = { Text(style.title) },
                            shape = CircleShape
                        )
                    }
                }
            }

            // Dark / Light Theme
            StyleSectionCard(title = "Тема оформления") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.title) },
                            shape = CircleShape
                        )
                    }
                }
            }

            // Glass Dock Customizer
            StyleSectionCard(title = "Стеклянная нижняя панель (Glass Dock)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Эффект матового стекла", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Полупрозрачная панель с бликом и размытием",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.glassDock.enabled,
                        onCheckedChange = { enabled -> onUpdateGlass { it.copy(enabled = enabled) } }
                    )
                }

                if (settings.glassDock.enabled) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LabeledSlider(
                        label = "Плотность стекла (${(settings.glassDock.opacity * 100).toInt()}%)",
                        value = settings.glassDock.opacity,
                        range = 0.16f..0.82f,
                        onValueChange = { v -> onUpdateGlass { it.copy(opacity = v) } }
                    )
                    LabeledSlider(
                        label = "Размытие фона (${settings.glassDock.blurRadiusDp.toInt()} dp)",
                        value = settings.glassDock.blurRadiusDp,
                        range = 0f..32f,
                        onValueChange = { v -> onUpdateGlass { it.copy(blurRadiusDp = v) } }
                    )
                    LabeledSlider(
                        label = "Оттенок Material You (${(settings.glassDock.tintStrength * 100).toInt()}%)",
                        value = settings.glassDock.tintStrength,
                        range = 0f..0.90f,
                        onValueChange = { v -> onUpdateGlass { it.copy(tintStrength = v) } }
                    )
                    LabeledSlider(
                        label = "Скругление (${settings.glassDock.cornerRadiusDp.toInt()} dp)",
                        value = settings.glassDock.cornerRadiusDp,
                        range = 16f..36f,
                        onValueChange = { v -> onUpdateGlass { it.copy(cornerRadiusDp = v) } }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Свечение контура стекла", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = settings.glassDock.borderGlow,
                            onCheckedChange = { glow -> onUpdateGlass { it.copy(borderGlow = glow) } }
                        )
                    }
                }
            }

            // Icons & Grid Section
            StyleSectionCard(title = "Значки и сетка (Android 13)") {
                IconThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSetIconThemeMode(mode) }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                mode.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant
                            )
                        }
                        if (settings.iconThemeMode == mode) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.primary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Форма значков", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconShape.entries.forEach { shape ->
                        FilterChip(
                            selected = settings.iconShape == shape,
                            onClick = { onSetIconShape(shape) },
                            label = { Text(shape.title) },
                            shape = CircleShape
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                LabeledSlider(
                    label = "Размер значков (${(settings.iconScale * 100).toInt()}%)",
                    value = settings.iconScale,
                    range = 0.80f..1.20f,
                    onValueChange = onSetIconScale
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text("Сетка рабочего стола", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4 to 4, 4 to 5, 5 to 5, 5 to 6).forEach { (c, r) ->
                        FilterChip(
                            selected = settings.gridColumns == c && settings.gridRows == r,
                            onClick = { onSetGridSize(c, r) },
                            label = { Text("${c}×${r}") },
                            shape = CircleShape
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    pendingWallpaperUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingWallpaperUri = null },
            title = { Text("Применить изображение") },
            text = { Text("Установить картинку как системные обои телефона или использовать её только внутри HerLauncher для палитры и стеклянного размытия?") },
            confirmButton = {
                TextButton(onClick = {
                    onPickWallpaper(uri, true)
                    pendingWallpaperUri = null
                }) { Text("Системные обои") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onPickWallpaper(uri, false)
                    pendingWallpaperUri = null
                }) { Text("Только в лаунчере") }
            }
        )
    }
}

@Composable
private fun LiveStylePreviewCard(
    settings: LauncherSettings,
    isDark: Boolean,
    wallpaperBackdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap?
) {
    val scheme = MaterialTheme.colorScheme
    val iconShape = remember(settings.iconShape) { IconShapeHelper.toComposeShape(settings.iconShape) }
    val glass = settings.glassDock

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        scheme.primaryContainer,
                        scheme.tertiaryContainer,
                        scheme.surfaceContainerHigh
                    )
                )
            )
    ) {
        if (wallpaperBackdrop != null) {
            Image(
                bitmap = wallpaperBackdrop,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Mini At a Glance + Widget
            Column {
                Text(
                    text = "Среда, 2 дек.",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(4) {
                        Box(
                            modifier = Modifier
                                .size(38.dp * settings.iconScale)
                                .clip(iconShape)
                                .background(
                                    if (settings.iconThemeMode == IconThemeMode.ORIGINAL) scheme.tertiary
                                    else scheme.primaryContainer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = if (settings.iconThemeMode == IconThemeMode.ORIGINAL) scheme.onTertiary
                                else scheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Mini Glass Dock Preview
            val dockShape = RoundedCornerShape((glass.cornerRadiusDp * 0.72f).dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(dockShape)
                    .then(
                        if (glass.enabled && glass.borderGlow) {
                            Modifier.border(
                                1.dp,
                                Color.White.copy(alpha = if (isDark) 0.28f else 0.65f),
                                dockShape
                            )
                        } else Modifier
                    )
            ) {
                if (glass.enabled && blurredBackdrop != null) {
                    Image(
                        bitmap = blurredBackdrop,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.BottomCenter,
                        modifier = Modifier.matchParentSize()
                    )
                }
                if (glass.enabled) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        scheme.surfaceContainerHigh.copy(alpha = glass.opacity),
                                        scheme.primaryContainer.copy(alpha = glass.tintStrength * 0.45f)
                                    )
                                )
                            )
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        repeat(4) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(iconShape)
                                    .background(scheme.primaryContainer)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerLowest.copy(alpha = 0.55f))
                    )
                }
            }
        }
    }
}

@Composable
private fun StyleSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SwatchCircle(
    seedColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(seedColor)
            .then(
                if (selected) {
                    Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                } else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}
