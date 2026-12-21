package com.herlauncher.app.ui.components

import android.graphics.Rect
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.herlauncher.app.R
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.icons.IconShapeHelper
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.GlassStyle
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.service.AppNotificationBadge

sealed interface DockSlotEntry {
    data class App(val app: AppInfo) : DockSlotEntry
    data class Folder(val folder: HomeItem.FolderItem) : DockSlotEntry
}

@Composable
fun GlassBottomDock(
    dockEntries: List<DockSlotEntry>,
    appMap: Map<String, AppInfo>,
    notificationBadges: Map<String, AppNotificationBadge>,
    settings: LauncherSettings,
    isDark: Boolean,
    blurredBackdrop: ImageBitmap?,
    iconEngine: IconEngine,
    draggedDockIndex: Int?,
    hoveredDockSlot: Int?,
    onDockRowPositioned: (androidx.compose.ui.geometry.Rect) -> Unit,
    getDisplayLabel: (AppInfo) -> String,
    onLaunchApp: (AppInfo, View, Rect?) -> Unit,
    onSwipeUpApp: (AppInfo) -> Unit,
    onOpenFolder: (HomeItem.FolderItem) -> Unit,
    onDockDragStartApp: (Int, AppInfo, Offset) -> Unit,
    onDockDragStartFolder: (Int, HomeItem.FolderItem, Offset) -> Unit,
    onDockDrag: (Offset) -> Unit,
    onDockDragEnd: () -> Unit,
    onDockDragCancel: () -> Unit,
    onOpenSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
    onOpenAiAssistant: () -> Unit = {},
    onOpenStyle: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = settings.glassDock
    val isLiquid = glass.enabled && glass.style == GlassStyle.LIQUID
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(glass.cornerRadiusDp.dp)
    val slotCount = maxOf(
        dockEntries.size,
        if (hoveredDockSlot != null) (dockEntries.size + 1).coerceAtMost(5) else dockEntries.size
    ).coerceIn(1, 5)
    val iconShape = remember(settings.iconShape) { IconShapeHelper.toComposeShape(settings.iconShape) }
    val density = LocalDensity.current

    var dockRowSize by remember { mutableStateOf(IntSize.Zero) }
    val activeSlotIndex = hoveredDockSlot ?: draggedDockIndex
    val lensSlotPos = remember { Animatable(0f) }
    LaunchedEffect(activeSlotIndex) {
        if (activeSlotIndex != null) {
            lensSlotPos.animateTo(
                activeSlotIndex.toFloat(),
                spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
            )
        }
    }
    val lensInflate by animateFloatAsState(
        targetValue = if (isLiquid && activeSlotIndex != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "dock_liquid_lens"
    )

    val containerModifier = if (glass.enabled) {
        val rimBrush = if (isLiquid) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.42f else 0.88f),
                    Color(0xFF38BDF8).copy(alpha = 0.24f * glass.refractionStrength),
                    Color(0xFFF59E0B).copy(alpha = 0.22f * glass.refractionStrength),
                    Color.White.copy(alpha = if (isDark) 0.16f else 0.42f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.30f else 0.72f),
                    scheme.primary.copy(alpha = 0.24f),
                    scheme.outlineVariant.copy(alpha = 0.14f)
                )
            )
        }
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .shadow(
                elevation = if (isLiquid) 12.dp else 8.dp,
                shape = shape,
                ambientColor = scheme.primary.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.24f)
            )
            .clip(shape)
            .then(
                if (glass.borderGlow) Modifier.border(
                    width = if (isLiquid) 1.25.dp else 1.dp,
                    brush = rimBrush,
                    shape = shape
                ) else Modifier
            )
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    }

    Box(modifier = modifier.then(containerModifier)) {
        if (glass.enabled) {
            if (blurredBackdrop != null) {
                Image(
                    bitmap = blurredBackdrop,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.BottomCenter,
                    modifier = Modifier.matchParentSize()
                )
            }

            val baseAlpha = if (isLiquid) (glass.opacity * 0.85f).coerceIn(0.14f, 0.78f) else glass.opacity.coerceIn(0.15f, 0.86f)
            val frostTop = if (isDark) {
                scheme.surfaceContainerHigh.copy(alpha = (baseAlpha + 0.08f).coerceIn(0.14f, 0.86f))
            } else {
                scheme.surfaceContainerLowest.copy(alpha = (baseAlpha + 0.12f).coerceIn(0.16f, 0.88f))
            }
            val frostTint = scheme.primaryContainer.copy(alpha = (glass.tintStrength * 0.45f).coerceIn(0.05f, 0.42f))
            val frostBottom = scheme.surfaceContainer.copy(alpha = baseAlpha)

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.linearGradient(colors = listOf(frostTop, frostTint, frostBottom)))
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isLiquid) (if (isDark) 0.18f else 0.42f) else (if (isDark) 0.10f else 0.26f)),
                                Color.Transparent,
                                Color.Black.copy(alpha = if (isDark) 0.16f else 0.04f)
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(
                        if (glass.enabled) scheme.onSurface.copy(alpha = 0.25f)
                        else Color.White.copy(alpha = 0.45f)
                    )
            )

            Spacer(modifier = Modifier.height(10.dp))

            val slotW = (dockRowSize.width.toFloat() / slotCount.coerceAtLeast(1)).coerceAtLeast(1f)
            val lensCenter = Offset(
                x = (lensSlotPos.value.coerceIn(0f, (slotCount - 1).toFloat()) + 0.5f) * slotW,
                y = dockRowSize.height / 2f
            )
            val lensSizePx = with(density) { (62.dp * settings.iconScale).toPx() }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { dockRowSize = it }
                    .onGloballyPositioned { onDockRowPositioned(it.boundsInWindow()) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassRefraction(
                            size = dockRowSize,
                            lensCenter = lensCenter,
                            lensHalfSize = Size(lensSizePx * 0.56f, lensSizePx * 0.52f),
                            activeAmount = lensInflate,
                            refractionStrength = glass.refractionStrength,
                            isDark = isDark
                        ),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (index in 0 until slotCount) {
                        val entry = dockEntries.getOrNull(index)
                        val isHovered = hoveredDockSlot == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(60.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isHovered && !isLiquid) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp * settings.iconScale)
                                        .clip(iconShape)
                                        .background(scheme.primaryContainer.copy(alpha = 0.55f))
                                        .border(2.dp, scheme.primary, iconShape)
                                )
                            }
                            when (entry) {
                                is DockSlotEntry.App -> {
                                    val hasSwipeUp = settings.customSwipeUpByKey.containsKey(entry.app.key)
                                    AppIconTile(
                                        app = entry.app,
                                        displayLabel = getDisplayLabel(entry.app),
                                        iconEngine = iconEngine,
                                        settings = settings,
                                        isDark = isDark,
                                        showLabel = false,
                                        onWallpaperSurface = !glass.enabled,
                                        iconSize = 52.dp,
                                        isHiddenForDrag = draggedDockIndex == index,
                                        hasNotificationDot = notificationBadges.containsKey(entry.app.packageName),
                                        onLaunch = { view, rect -> onLaunchApp(entry.app, view, rect) },
                                        onSwipeUp = if (hasSwipeUp) { { onSwipeUpApp(entry.app) } } else null,
                                        onDragStart = { offset -> onDockDragStartApp(index, entry.app, offset) },
                                        onDrag = onDockDrag,
                                        onDragEnd = onDockDragEnd,
                                        onDragCancel = onDockDragCancel
                                    )
                                }
                                is DockSlotEntry.Folder -> {
                                    val folderHasBadge = entry.folder.appKeys.any { key ->
                                        val pkg = appMap[key]?.packageName
                                        pkg != null && notificationBadges.containsKey(pkg)
                                    }
                                    FolderIconTile(
                                        folder = entry.folder,
                                        appMap = appMap,
                                        iconEngine = iconEngine,
                                        settings = settings,
                                        isDark = isDark,
                                        showLabel = false,
                                        tileSize = 52.dp,
                                        isHiddenForDrag = draggedDockIndex == index,
                                        isDropTarget = isHovered,
                                        hasNotificationDot = folderHasBadge,
                                        onOpen = { onOpenFolder(entry.folder) },
                                        onDragStart = { offset -> onDockDragStartFolder(index, entry.folder, offset) },
                                        onDrag = onDockDrag,
                                        onDragEnd = onDockDragEnd,
                                        onDragCancel = onDockDragCancel
                                    )
                                }
                                null -> Unit
                            }
                        }
                    }
                }

                if (isLiquid && lensInflate > 0.02f && dockRowSize.width > 0) {
                    LiquidGlassDropletOverlay(
                        lensCenter = lensCenter,
                        lensSize = Size(lensSizePx * 1.12f, lensSizePx * 1.02f),
                        activeAmount = lensInflate,
                        refractionStrength = glass.refractionStrength,
                        isDark = isDark,
                        accentColor = scheme.primary,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }

            AnimatedVisibility(visible = settings.showSearchInDock) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    PixelSearchPill(
                        isDark = isDark,
                        isGlass = glass.enabled,
                        isLiquid = isLiquid,
                        showAiButton = settings.aiEnabled,
                        onOpenSearch = onOpenSearch,
                        onVoiceSearch = onVoiceSearch,
                        onOpenAiAssistant = onOpenAiAssistant,
                        onOpenStyle = onOpenStyle,
                        onOpenSettings = onOpenSettings
                    )
                }
            }
        }
    }
}

@Composable
private fun PixelSearchPill(
    isDark: Boolean,
    isGlass: Boolean,
    isLiquid: Boolean,
    showAiButton: Boolean,
    onOpenSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenStyle: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "pill_scale"
    )

    val pillBg = when {
        isLiquid -> if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.56f)
        isGlass -> if (isDark) scheme.surfaceContainerLowest.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.62f)
        else -> scheme.surfaceContainerHigh.copy(alpha = 0.92f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(pillBg)
            .border(
                width = 1.dp,
                color = if (isLiquid) Color.White.copy(alpha = if (isDark) 0.24f else 0.72f)
                else scheme.outlineVariant.copy(alpha = if (isDark) 0.22f else 0.45f),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onOpenSearch
            )
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = "Поиск",
            tint = scheme.primary,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Поиск",
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (showAiButton) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(scheme.primary.copy(alpha = 0.16f))
                    .border(1.dp, scheme.primary.copy(alpha = 0.35f), CircleShape)
                    .clickable(onClick = onOpenAiAssistant),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.cat_hermax_main),
                    contentDescription = "Котик HerMax ИИ",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(2.dp))
        }
        IconButton(onClick = onVoiceSearch, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Outlined.Mic,
                contentDescription = if (showAiButton) "Голосовой вопрос Котику HerMax" else "Голосовой поиск",
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
        IconButton(onClick = onOpenStyle, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Outlined.Palette,
                contentDescription = "Обои и стиль",
                tint = scheme.primary,
                modifier = Modifier.size(19.dp)
            )
        }
        IconButton(onClick = onOpenSettings, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Настройки",
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
