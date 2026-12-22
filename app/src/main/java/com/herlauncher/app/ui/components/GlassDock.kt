package com.herlauncher.app.ui.components

import android.graphics.Rect
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.herlauncher.app.R
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.icons.IconShapeHelper
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.GlassDockSettings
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
    onOpenStyle: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    wallpaperBackdrop: ImageBitmap? = null,
    parallaxOffsetPx: Float = 0f
) {
    val glass = settings.glassDock
    val isLiquid = glass.enabled && glass.style == GlassStyle.LIQUID
    val scheme = MaterialTheme.colorScheme
    val dockShape = RoundedCornerShape(glass.cornerRadiusDp.dp)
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

    val effectiveBackdrop = wallpaperBackdrop ?: blurredBackdrop
    val dockTint = if (isDark) {
        Color(0xFF10131C)
    } else {
        Color.White
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Floating Clean Crystal Search Capsule + Metaball Котик HerMax Orb (zero gear/palette clutter)
        AnimatedVisibility(
            visible = settings.showSearchInDock,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            CrystalSearchWithCatRow(
                isDark = isDark,
                glass = glass,
                showAiButton = settings.aiEnabled,
                backdrop = effectiveBackdrop,
                blurredBackdrop = blurredBackdrop,
                parallaxOffsetPx = parallaxOffsetPx,
                onOpenSearch = onOpenSearch,
                onVoiceSearch = onVoiceSearch,
                onOpenAiAssistant = onOpenAiAssistant
            )
        }

        // Apple-grade Crystal Liquid Glass Dock Capsule (icons only, zero drag-handle slop)
        val dockRowContent: @Composable () -> Unit = {
            val slotW = (dockRowSize.width.toFloat() / slotCount.coerceAtLeast(1)).coerceAtLeast(1f)
            val lensCenter = Offset(
                x = (lensSlotPos.value.coerceIn(0f, (slotCount - 1).toFloat()) + 0.5f) * slotW,
                y = dockRowSize.height / 2f
            )
            val lensSizePx = with(density) { (62.dp * settings.iconScale).toPx() }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp)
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
                            isDark = isDark,
                            chromaticDispersion = glass.chromaticDispersion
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
                                        onDragCancel = onDockDragCancel,
                                        wallpaperBackdrop = effectiveBackdrop,
                                        blurredBackdrop = blurredBackdrop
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
        }

        if (glass.enabled) {
            CrystalGlassSurface(
                shape = dockShape,
                cornerRadiusDp = glass.cornerRadiusDp,
                glass = glass,
                isDark = isDark,
                backdrop = effectiveBackdrop,
                blurredBackdrop = blurredBackdrop,
                tintColor = dockTint,
                elevationDp = if (isLiquid) 14.dp else 9.dp,
                parallaxOffsetPx = parallaxOffsetPx,
                enableTouchRefraction = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                dockRowContent()
            }
        } else {
            Box(modifier = Modifier.fillMaxWidth()) {
                dockRowContent()
            }
        }
    }
}

@Composable
private fun CrystalSearchWithCatRow(
    isDark: Boolean,
    glass: GlassDockSettings,
    showAiButton: Boolean,
    backdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap?,
    parallaxOffsetPx: Float,
    onOpenSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
    onOpenAiAssistant: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val searchInteraction = remember { MutableInteractionSource() }
    val searchPressed by searchInteraction.collectIsPressedAsState()
    val catInteraction = remember { MutableInteractionSource() }
    val catPressed by catInteraction.collectIsPressedAsState()

    val searchScale by animateFloatAsState(
        targetValue = if (searchPressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "search_pill_scale"
    )
    val catScale by animateFloatAsState(
        targetValue = if (catPressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "cat_orb_scale"
    )

    // Smooth-min liquid bridge blooms gently when pressing Search or Котик HerMax
    val mergeStrengthPx by animateFloatAsState(
        targetValue = if ((searchPressed || catPressed) && glass.enabled && glass.style == GlassStyle.LIQUID) 28f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "metaball_bridge_k"
    )

    var rowBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var pillBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var orbBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }

    val pillTint = if (isDark) Color(0xFF10131C) else Color.White

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { rowBounds = it.boundsInWindow() }
    ) {
        if (showAiButton && mergeStrengthPx > 1f) {
            LiquidMetaballBridgeBackdrop(
                pillBounds = pillBounds,
                orbBounds = orbBounds,
                mergeAmountPx = mergeStrengthPx,
                glass = glass,
                isDark = isDark,
                backdrop = backdrop,
                containerBounds = rowBounds,
                parallaxOffsetPx = parallaxOffsetPx,
                modifier = Modifier.matchParentSize()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val pillModifier = Modifier
                .weight(1f)
                .height(48.dp)
                .onGloballyPositioned { pillBounds = it.boundsInWindow() }
                .graphicsLayer {
                    scaleX = searchScale
                    scaleY = searchScale
                }

            val pillContent: @Composable () -> Unit = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable(
                            interactionSource = searchInteraction,
                            indication = null,
                            onClick = onOpenSearch
                        )
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Поиск",
                        tint = if (isDark) Color.White.copy(alpha = 0.88f) else scheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Поиск",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = if (isDark) Color.White.copy(alpha = 0.80f) else scheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onVoiceSearch, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = if (showAiButton) "Голосовой запрос ИИ" else "Голосовой поиск",
                            tint = if (isDark) Color.White.copy(alpha = 0.86f) else scheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            if (glass.enabled) {
                CrystalGlassSurface(
                    shape = CircleShape,
                    cornerRadiusDp = 24f,
                    glass = glass.copy(opacity = (glass.opacity * 0.92f).coerceIn(0.14f, 0.55f)),
                    isDark = isDark,
                    backdrop = backdrop,
                    blurredBackdrop = blurredBackdrop,
                    tintColor = pillTint,
                    elevationDp = 8.dp,
                    parallaxOffsetPx = parallaxOffsetPx,
                    modifier = pillModifier
                ) {
                    pillContent()
                }
            } else {
                Row(
                    modifier = pillModifier
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh.copy(alpha = 0.92f))
                        .border(1.dp, scheme.outlineVariant.copy(alpha = 0.35f), CircleShape),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pillContent()
                }
            }

            if (showAiButton) {
                val orbModifier = Modifier
                    .size(48.dp)
                    .onGloballyPositioned { orbBounds = it.boundsInWindow() }
                    .graphicsLayer {
                        scaleX = catScale
                        scaleY = catScale
                    }

                val catInner: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        scheme.primary.copy(alpha = 0.24f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .clickable(
                                interactionSource = catInteraction,
                                indication = null,
                                onClick = onOpenAiAssistant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.cat_hermax_main),
                            contentDescription = "Котик HerMax ИИ",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                if (glass.enabled) {
                    CrystalGlassSurface(
                        shape = CircleShape,
                        cornerRadiusDp = 24f,
                        glass = glass,
                        isDark = isDark,
                        backdrop = backdrop,
                        blurredBackdrop = blurredBackdrop,
                        tintColor = scheme.primaryContainer.copy(alpha = 0.35f),
                        elevationDp = 10.dp,
                        parallaxOffsetPx = parallaxOffsetPx,
                        modifier = orbModifier
                    ) {
                        catInner()
                    }
                } else {
                    Box(
                        modifier = orbModifier
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(scheme.primaryContainer)
                    ) {
                        catInner()
                    }
                }
            }
        }
    }
}
