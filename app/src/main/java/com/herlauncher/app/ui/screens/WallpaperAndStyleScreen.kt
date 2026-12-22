package com.herlauncher.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.sp
import com.herlauncher.app.R
import com.herlauncher.app.icons.IconShapeHelper
import com.herlauncher.app.ui.components.CrystalGlassSurface
import com.herlauncher.app.model.FolderPreviewStyle
import com.herlauncher.app.model.GlassDockSettings
import com.herlauncher.app.model.GlassStyle
import com.herlauncher.app.model.IconShape
import com.herlauncher.app.model.IconThemeMode
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.MonetPresets
import com.herlauncher.app.model.PaletteSource
import com.herlauncher.app.model.PaletteStyle
import com.herlauncher.app.model.StylePreset
import com.herlauncher.app.model.ThemeMode
import com.herlauncher.app.ui.components.LiquidGlassSegmentedBar
import com.herlauncher.app.ui.components.LiquidGlassTab
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperAndStyleScreen(
    settings: LauncherSettings,
    isDark: Boolean,
    wallpaperSeeds: List<Int>,
    wallpaperBackdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap?,
    onBack: () -> Unit,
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
    onSetGridSize: (Int, Int) -> Unit,
    onSetDrawerColumns: (Int) -> Unit,
    onUpdateGlass: ((GlassDockSettings) -> GlassDockSettings) -> Unit,
    onSetGlassWidgets: (Boolean) -> Unit,
    onSetWallpaperParallax: (Float) -> Unit,
    onSetDebugCheckerboard: (Boolean) -> Unit = {},
    onPickWallpaper: (Uri, Boolean) -> Unit,
    onClearCustomWallpaperBg: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var pendingWallpaperUri by remember { mutableStateOf<Uri?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }

    val styleTabs = remember {
        listOf(
            LiquidGlassTab("presets", "Пресеты", Icons.Outlined.Tune),
            LiquidGlassTab("colors", "Цвета", Icons.Outlined.Palette),
            LiquidGlassTab("glass", "Стекло", Icons.Outlined.BlurOn),
            LiquidGlassTab("icons", "Значки", Icons.Outlined.Apps)
        )
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pendingWallpaperUri = uri
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LiveStylePreviewCard(
                    settings = settings,
                    isDark = isDark,
                    wallpaperBackdrop = wallpaperBackdrop,
                    blurredBackdrop = blurredBackdrop
                )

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
                        Text("Обои из галереи")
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

                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "style_tab_content"
                ) { tab ->
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        when (tab) {
                            0 -> {
                                StyleSectionCard(title = "Быстрые пресеты") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StylePreset.entries.chunked(2).forEach { pair ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                pair.forEach { preset ->
                                                    Surface(
                                                        shape = RoundedCornerShape(20.dp),
                                                        color = scheme.surfaceContainerHigh,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(20.dp))
                                                            .clickable { onApplyPreset(preset) }
                                                    ) {
                                                        Column(modifier = Modifier.padding(14.dp)) {
                                                            Text(
                                                                text = preset.title,
                                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                                color = scheme.onSurface
                                                            )
                                                            Spacer(modifier = Modifier.height(2.dp))
                                                            Text(
                                                                text = preset.subtitle,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = scheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                StyleSectionCard(title = "Тема") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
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

                                    if (settings.themeMode == ThemeMode.SCHEDULE) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        HourStepperRow(
                                            label = "Тёмная тема с",
                                            hour = settings.darkScheduleStartHour,
                                            onHourChange = { h -> onSetDarkScheduleHours(h, settings.darkScheduleEndHour) }
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        HourStepperRow(
                                            label = "Светлая тема с",
                                            hour = settings.darkScheduleEndHour,
                                            onHourChange = { h -> onSetDarkScheduleHours(settings.darkScheduleStartHour, h) }
                                        )
                                    }
                                }
                            }

                            1 -> {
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

                                    if (settings.paletteSource != PaletteSource.PRESET && wallpaperSeeds.isNotEmpty()) {
                                        Text(
                                            text = "Из обоев",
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
                                        Spacer(modifier = Modifier.height(12.dp))
                                    }

                                    Text(
                                        text = "Оттенки",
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
                                        text = "Контрастность",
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
                            }

                            2 -> {
                                StyleSectionCard(title = "Нижняя панель") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Стеклянная панель", style = MaterialTheme.typography.titleMedium)
                                        Switch(
                                            checked = settings.glassDock.enabled,
                                            onCheckedChange = { enabled -> onUpdateGlass { it.copy(enabled = enabled) } }
                                        )
                                    }

                                    if (settings.glassDock.enabled) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            GlassStyle.entries.forEach { st ->
                                                FilterChip(
                                                    selected = settings.glassDock.style == st,
                                                    onClick = { onUpdateGlass { it.copy(style = st) } },
                                                    label = { Text(st.title) },
                                                    shape = CircleShape
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))
                                        if (settings.glassDock.style == GlassStyle.LIQUID) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .clickable {
                                                        onUpdateGlass { it.copy(twoGlassEnabled = !it.twoGlassEnabled) }
                                                    }
                                                    .padding(vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                                    Text("Режим «Два стекла»", style = MaterialTheme.typography.titleSmall)
                                                    Text(
                                                        "Верхняя кристальная шапка + док-капсула снизу",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = scheme.onSurfaceVariant
                                                    )
                                                }
                                                Switch(
                                                    checked = settings.glassDock.twoGlassEnabled,
                                                    onCheckedChange = { v -> onUpdateGlass { it.copy(twoGlassEnabled = v) } }
                                                )
                                            }

                                            LabeledSlider(
                                                label = "Преломление линзы (${(settings.glassDock.refractionStrength * 100).toInt()}%)",
                                                value = settings.glassDock.refractionStrength,
                                                range = 0.20f..1.25f,
                                                onValueChange = { v -> onUpdateGlass { it.copy(refractionStrength = v) } }
                                            )
                                            LabeledSlider(
                                                label = "Хроматическая дисперсия (${(settings.glassDock.chromaticDispersion * 100).toInt()}%)",
                                                value = settings.glassDock.chromaticDispersion,
                                                range = 0f..1.25f,
                                                onValueChange = { v -> onUpdateGlass { it.copy(chromaticDispersion = v) } }
                                            )
                                        }
                                        LabeledSlider(
                                            label = "Плотность (${(settings.glassDock.opacity * 100).toInt()}%)",
                                            value = settings.glassDock.opacity,
                                            range = 0.08f..0.78f,
                                            onValueChange = { v -> onUpdateGlass { it.copy(opacity = v) } }
                                        )
                                        LabeledSlider(
                                            label = "Размытие (${settings.glassDock.blurRadiusDp.toInt()} dp)",
                                            value = settings.glassDock.blurRadiusDp,
                                            range = 0f..32f,
                                            onValueChange = { v -> onUpdateGlass { it.copy(blurRadiusDp = v) } }
                                        )
                                        LabeledSlider(
                                            label = "Оттенок (${(settings.glassDock.tintStrength * 100).toInt()}%)",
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
                                            Text("Блик по контуру", style = MaterialTheme.typography.bodyLarge)
                                            Switch(
                                                checked = settings.glassDock.borderGlow,
                                                onCheckedChange = { glow -> onUpdateGlass { it.copy(borderGlow = glow) } }
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { onSetDebugCheckerboard(!settings.debugCheckerboard) }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                                Text("Сетка для проверки линзы", style = MaterialTheme.typography.bodyLarge)
                                                Text(
                                                    "Отладочный фон в клетку вместо обоев",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = scheme.onSurfaceVariant
                                                )
                                            }
                                            Switch(
                                                checked = settings.debugCheckerboard,
                                                onCheckedChange = onSetDebugCheckerboard
                                            )
                                        }
                                    }
                                }

                                StyleSectionCard(title = "Виджеты и глубина") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onSetGlassWidgets(!settings.glassWidgets) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                            Text("Стеклянные виджеты и папки", style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "Полупрозрачный слой и блики для карточек и папок",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = scheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = settings.glassWidgets,
                                            onCheckedChange = onSetGlassWidgets
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LabeledSlider(
                                        label = "Параллакс обоев (${(settings.wallpaperParallax * 100).toInt()}%)",
                                        value = settings.wallpaperParallax,
                                        range = 0f..1f,
                                        onValueChange = onSetWallpaperParallax
                                    )
                                }
                            }

                            else -> {
                                StyleSectionCard(title = "Значки и сетка") {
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
                                                    style = MaterialTheme.typography.bodySmall,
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
                                        label = "Размер (${(settings.iconScale * 100).toInt()}%)",
                                        value = settings.iconScale,
                                        range = 0.80f..1.20f,
                                        onValueChange = onSetIconScale
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Вид папок", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FolderPreviewStyle.entries.forEach { fStyle ->
                                            FilterChip(
                                                selected = settings.folderPreviewStyle == fStyle,
                                                onClick = { onSetFolderPreviewStyle(fStyle) },
                                                label = { Text(fStyle.title) },
                                                shape = CircleShape
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))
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

                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("Колонки меню приложений", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(8.dp))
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
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(92.dp))
            }
        }

        // Interactive Liquid Glass Floating Navigation Pill (tap or glide across tabs)
        LiquidGlassSegmentedBar(
            tabs = styleTabs,
            selectedIndex = selectedTab,
            onSelectIndex = { selectedTab = it },
            isDark = isDark,
            refractionStrength = settings.glassDock.refractionStrength,
            backdrop = wallpaperBackdrop ?: blurredBackdrop,
            blurredBackdrop = blurredBackdrop,
            chromaticDispersion = settings.glassDock.chromaticDispersion,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }

    pendingWallpaperUri?.let { uri ->
        ModalBottomSheet(
            onDismissRequest = { pendingWallpaperUri = null },
            containerColor = scheme.surfaceContainerLow,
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
                Text("Применить обои", style = MaterialTheme.typography.titleLarge)
                Button(
                    onClick = {
                        onPickWallpaper(uri, true)
                        pendingWallpaperUri = null
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Системные обои")
                }
                OutlinedButton(
                    onClick = {
                        onPickWallpaper(uri, false)
                        pendingWallpaperUri = null
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Только в HerLauncher")
                }
            }
        }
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
    val isLiquid = glass.enabled && glass.style == GlassStyle.LIQUID
    val medium = wallpaperBackdrop ?: blurredBackdrop
    val dateText = remember {
        SimpleDateFormat("EEE, d MMM", Locale("ru")).format(Date()).replaceFirstChar { it.uppercase() }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(228.dp)
            .clip(RoundedCornerShape(30.dp))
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
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Upper Header Preview (matches «Два стекла»: crystal header + open icons below)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val headerInner: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                        Text(
                            text = "18° · Ясно",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                if (glass.enabled && glass.twoGlassEnabled && medium != null) {
                    CrystalGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        cornerRadiusDp = 18f,
                        glass = glass,
                        isDark = isDark,
                        backdrop = wallpaperBackdrop,
                        blurredBackdrop = blurredBackdrop,
                        tintColor = if (isDark) Color(0xFF0E121B) else Color.White,
                        elevationDp = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { headerInner() }
                } else {
                    headerInner()
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val sampleColors = listOf(
                        scheme.primaryContainer,
                        scheme.secondaryContainer,
                        scheme.tertiaryContainer,
                        scheme.primary
                    )
                    sampleColors.forEachIndexed { idx, col ->
                        Box(
                            modifier = Modifier
                                .size(34.dp * settings.iconScale.coerceIn(0.85f, 1.12f))
                                .clip(iconShape)
                                .background(
                                    if (settings.iconThemeMode == IconThemeMode.ORIGINAL) col
                                    else scheme.primaryContainer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (settings.iconThemeMode == IconThemeMode.ORIGINAL && idx == 3) scheme.onPrimary
                                        else scheme.onPrimaryContainer.copy(alpha = 0.72f)
                                    )
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (settings.showSearchInDock) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CrystalGlassSurface(
                            shape = CircleShape,
                            cornerRadiusDp = 14f,
                            glass = glass,
                            isDark = isDark,
                            backdrop = medium,
                            blurredBackdrop = blurredBackdrop,
                            tintColor = if (isDark) Color(0xFF10131C) else Color.White,
                            elevationDp = 4.dp,
                            forceEnableGlass = glass.enabled,
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Поиск",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (isDark) Color.White.copy(alpha = 0.78f) else scheme.onSurfaceVariant
                                )
                            }
                        }
                        if (settings.aiEnabled) {
                            CrystalGlassSurface(
                                shape = CircleShape,
                                cornerRadiusDp = 13f,
                                glass = glass,
                                isDark = isDark,
                                backdrop = medium,
                                blurredBackdrop = blurredBackdrop,
                                tintColor = scheme.primaryContainer.copy(alpha = 0.4f),
                                elevationDp = 4.dp,
                                forceEnableGlass = glass.enabled,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Image(
                                        painter = androidx.compose.ui.res.painterResource(id = R.drawable.cat_hermax_main),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }

                val dockShape = RoundedCornerShape((glass.cornerRadiusDp * 0.72f).dp)
                val dockPreviewInner: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        repeat(4) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(iconShape)
                                    .background(scheme.primaryContainer)
                            )
                        }
                    }
                }

                if (glass.enabled) {
                    CrystalGlassSurface(
                        shape = dockShape,
                        cornerRadiusDp = glass.cornerRadiusDp * 0.72f,
                        glass = glass,
                        isDark = isDark,
                        backdrop = medium,
                        blurredBackdrop = blurredBackdrop,
                        tintColor = if (isDark) Color(0xFF10131C) else Color.White,
                        elevationDp = 8.dp,
                        enableTouchRefraction = true,
                        modifier = Modifier.fillMaxWidth()
                    ) { dockPreviewInner() }
                } else {
                    Box(modifier = Modifier.fillMaxWidth()) { dockPreviewInner() }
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

@Composable
private fun HourStepperRow(
    label: String,
    hour: Int,
    onHourChange: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = scheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable { onHourChange((hour + 23) % 24) }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("−", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                }
            }
            Text(
                text = String.format(Locale.US, "%02d:00", hour.coerceIn(0, 23)),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.primary
            )
            Surface(
                shape = CircleShape,
                color = scheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable { onHourChange((hour + 1) % 24) }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("+", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                }
            }
        }
    }
}
