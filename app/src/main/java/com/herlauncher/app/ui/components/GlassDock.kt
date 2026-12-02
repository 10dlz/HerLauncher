package com.herlauncher.app.ui.components

import android.graphics.Rect
import android.view.View
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.icons.IconShapeHelper
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.LauncherSettings

@Composable
fun GlassBottomDock(
    dockApps: List<AppInfo>,
    settings: LauncherSettings,
    isDark: Boolean,
    blurredBackdrop: ImageBitmap?,
    iconEngine: IconEngine,
    draggedDockIndex: Int?,
    hoveredDockSlot: Int?,
    onDockRowPositioned: (androidx.compose.ui.geometry.Rect) -> Unit,
    getDisplayLabel: (AppInfo) -> String,
    onLaunchApp: (AppInfo, View, Rect?) -> Unit,
    onDockDragStart: (Int, AppInfo, Offset) -> Unit,
    onDockDrag: (Offset) -> Unit,
    onDockDragEnd: () -> Unit,
    onDockDragCancel: () -> Unit,
    onOpenSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
    onOpenStyle: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = settings.glassDock
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(glass.cornerRadiusDp.dp)
    val slotCount = maxOf(dockApps.size, if (hoveredDockSlot != null) (dockApps.size + 1).coerceAtMost(5) else dockApps.size).coerceIn(1, 5)
    val iconShape = remember(settings.iconShape) { IconShapeHelper.toComposeShape(settings.iconShape) }

    val containerModifier = if (glass.enabled) {
        val rimBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.30f else 0.72f),
                scheme.primary.copy(alpha = 0.24f),
                scheme.outlineVariant.copy(alpha = 0.14f)
            )
        )
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = scheme.primary.copy(alpha = 0.18f),
                spotColor = Color.Black.copy(alpha = 0.20f)
            )
            .clip(shape)
            .then(
                if (glass.borderGlow) Modifier.border(width = 1.dp, brush = rimBrush, shape = shape)
                else Modifier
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

            val frostTop = if (isDark) {
                scheme.surfaceContainerHigh.copy(alpha = (glass.opacity + 0.10f).coerceIn(0.15f, 0.88f))
            } else {
                scheme.surfaceContainerLowest.copy(alpha = (glass.opacity + 0.12f).coerceIn(0.15f, 0.88f))
            }
            val frostTint = scheme.primaryContainer.copy(alpha = (glass.tintStrength * 0.45f).coerceIn(0.05f, 0.42f))
            val frostBottom = scheme.surfaceContainer.copy(alpha = glass.opacity.coerceIn(0.15f, 0.86f))

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(frostTop, frostTint, frostBottom)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDark) 0.10f else 0.26f),
                                Color.Transparent,
                                Color.Black.copy(alpha = if (isDark) 0.14f else 0.03f)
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { onDockRowPositioned(it.boundsInWindow()) },
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (index in 0 until slotCount) {
                    val app = dockApps.getOrNull(index)
                    val isHovered = hoveredDockSlot == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isHovered) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp * settings.iconScale)
                                    .clip(iconShape)
                                    .background(scheme.primaryContainer.copy(alpha = 0.55f))
                                    .border(2.dp, scheme.primary, iconShape)
                            )
                        }
                        if (app != null) {
                            AppIconTile(
                                app = app,
                                displayLabel = getDisplayLabel(app),
                                iconEngine = iconEngine,
                                settings = settings,
                                isDark = isDark,
                                showLabel = false,
                                onWallpaperSurface = !glass.enabled,
                                iconSize = 52.dp,
                                isHiddenForDrag = draggedDockIndex == index,
                                onLaunch = { view, rect -> onLaunchApp(app, view, rect) },
                                onDragStart = { offset -> onDockDragStart(index, app, offset) },
                                onDrag = onDockDrag,
                                onDragEnd = onDockDragEnd,
                                onDragCancel = onDockDragCancel
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = settings.showSearchInDock) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassSearchPill(
                        glassEnabled = glass.enabled,
                        isDark = isDark,
                        onOpenSearch = onOpenSearch,
                        onVoiceSearch = onVoiceSearch,
                        onOpenStyle = onOpenStyle,
                        onOpenSettings = onOpenSettings
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassSearchPill(
    glassEnabled: Boolean,
    isDark: Boolean,
    onOpenSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
    onOpenStyle: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "search_pill_scale"
    )

    val pillBg = if (glassEnabled) {
        if (isDark) scheme.surfaceContainerLowest.copy(alpha = 0.45f)
        else Color.White.copy(alpha = 0.56f)
    } else {
        scheme.surfaceContainerHigh.copy(alpha = 0.92f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(pillBg)
            .border(
                width = 0.8.dp,
                color = scheme.outlineVariant.copy(alpha = if (glassEnabled) 0.35f else 0.15f),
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
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onVoiceSearch, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Outlined.Mic,
                contentDescription = "Голосовой поиск",
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = onOpenStyle, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Outlined.Palette,
                contentDescription = "Обои и стиль",
                tint = scheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = onOpenSettings, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Настройки",
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
