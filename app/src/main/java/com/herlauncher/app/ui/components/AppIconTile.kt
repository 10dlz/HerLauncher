package com.herlauncher.app.ui.components

import android.graphics.Rect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.icons.IconShapeHelper
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.LauncherSettings

@Composable
fun AppIconTile(
    app: AppInfo,
    displayLabel: String,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    showLabel: Boolean,
    onWallpaperSurface: Boolean,
    iconSize: Dp = 54.dp,
    isHiddenForDrag: Boolean = false,
    isFolderMergeTarget: Boolean = false,
    hasNotificationDot: Boolean = false,
    enableDrag: Boolean = true,
    onLaunch: (android.view.View, Rect?) -> Unit,
    onLongPress: (() -> Unit)? = null,
    onDragStart: ((Offset) -> Unit)? = null,
    onDrag: ((Offset) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null,
    onDragCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val hostView = LocalView.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    var launchPop by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = when {
            launchPop -> 1.12f
            isFolderMergeTarget -> 0.86f
            isPressed -> 0.87f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = 0.50f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "icon_press_scale"
    )
    val ringScale by animateFloatAsState(
        targetValue = if (isFolderMergeTarget) 1.18f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "merge_ring_scale"
    )

    LaunchedEffect(launchPop) {
        if (launchPop) {
            kotlinx.coroutines.delay(140L)
            launchPop = false
        }
    }

    val boundsRef = remember { arrayOfNulls<Rect>(1) }
    val tileWindowTopLeft = remember { arrayOf(Offset.Zero) }
    val customUri = settings.customIconUriByKey[app.key]
    val cacheKey = iconEngine.buildCacheKey(
        appKey = app.key,
        iconShape = settings.iconShape,
        iconThemeMode = settings.iconThemeMode,
        activeIconPack = settings.activeIconPackPackage,
        customIconUri = customUri,
        colorScheme = colorScheme,
        isDark = isDark,
        sizePx = 128
    )

    var iconBitmap by remember(cacheKey) {
        mutableStateOf(iconEngine.getCachedIcon(cacheKey))
    }

    LaunchedEffect(cacheKey) {
        if (iconBitmap == null) {
            iconBitmap = iconEngine.loadIconBitmap(
                app = app,
                iconShape = settings.iconShape,
                iconThemeMode = settings.iconThemeMode,
                activeIconPack = settings.activeIconPackPackage,
                customIconUri = customUri,
                colorScheme = colorScheme,
                isDark = isDark,
                sizePx = 128
            )
        }
    }

    val scaledIconSize = iconSize * settings.iconScale
    val iconShape = remember(settings.iconShape) { IconShapeHelper.toComposeShape(settings.iconShape) }

    val gestureModifier = Modifier
        .onGloballyPositioned { coords ->
            val b = coords.boundsInWindow()
            tileWindowTopLeft[0] = b.topLeft
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = {
                launchPop = true
                onLaunch(hostView, boundsRef[0])
            }
        )
        .then(
            if (enableDrag && onDragStart != null && onDrag != null && onDragEnd != null) {
                Modifier.pointerInput(app.key) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { localOffset ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDragStart(tileWindowTopLeft[0] + localOffset)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDrag(dragAmount)
                        },
                        onDragEnd = onDragEnd,
                        onDragCancel = { onDragCancel?.invoke() }
                    )
                }
            } else if (onLongPress != null) {
                Modifier.pointerInput(app.key) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        },
                        onDrag = { _, _ -> },
                        onDragEnd = {},
                        onDragCancel = {}
                    )
                }
            } else {
                Modifier
            }
        )

    Column(
        modifier = modifier
            .graphicsLayer {
                alpha = if (isHiddenForDrag) 0f else 1f
            }
            .then(gestureModifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(scaledIconSize),
            contentAlignment = Alignment.Center
        ) {
            // Animated Pixel Folder preview ring when hovering a dragged icon over this app
            androidx.compose.animation.AnimatedVisibility(
                visible = isFolderMergeTarget,
                enter = fadeIn() + scaleIn(initialScale = 0.7f),
                exit = fadeOut() + scaleOut(targetScale = 0.7f)
            ) {
                Box(
                    modifier = Modifier
                        .size(scaledIconSize)
                        .graphicsLayer {
                            scaleX = ringScale
                            scaleY = ringScale
                        }
                        .clip(iconShape)
                        .background(colorScheme.primaryContainer.copy(alpha = 0.55f))
                        .border(2.dp, colorScheme.primary, iconShape)
                )
            }

            Box(
                modifier = Modifier
                    .size(scaledIconSize)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .clip(iconShape)
                    .onGloballyPositioned { coords ->
                        val b = coords.boundsInWindow()
                        boundsRef[0] = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                    },
                contentAlignment = Alignment.Center
            ) {
                val bmp: ImageBitmap? = iconBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = displayLabel,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colorScheme.primaryContainer.copy(alpha = 0.65f))
                    )
                }
            }

            if (hasNotificationDot && settings.showNotificationDots) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(1.dp)
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(colorScheme.primary)
                        .border(1.5.dp, colorScheme.surface, CircleShape)
                )
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = displayLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    shadow = if (onWallpaperSurface) {
                        Shadow(
                            color = Color.Black.copy(alpha = 0.55f),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 4f
                        )
                    } else null
                ),
                color = if (onWallpaperSurface) Color.White else colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun FloatingDragIcon(
    app: AppInfo?,
    label: String,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val iconShape = remember(settings.iconShape) { IconShapeHelper.toComposeShape(settings.iconShape) }
    val size = 56.dp * settings.iconScale

    val bmp: ImageBitmap? = app?.let {
        val customUri = settings.customIconUriByKey[it.key]
        val cacheKey = iconEngine.buildCacheKey(
            appKey = it.key,
            iconShape = settings.iconShape,
            iconThemeMode = settings.iconThemeMode,
            activeIconPack = settings.activeIconPackPackage,
            customIconUri = customUri,
            colorScheme = colorScheme,
            isDark = isDark,
            sizePx = 128
        )
        iconEngine.getCachedIcon(cacheKey)
    }

    Box(
        modifier = modifier
            .size(size * 1.18f)
            .clip(iconShape)
            .background(colorScheme.surfaceContainerHigh.copy(alpha = 0.92f))
            .border(1.5.dp, colorScheme.primary.copy(alpha = 0.7f), iconShape),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = label,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = label.take(1).uppercase(),
                style = MaterialTheme.typography.titleLarge,
                color = colorScheme.onSurface
            )
        }
    }
}
