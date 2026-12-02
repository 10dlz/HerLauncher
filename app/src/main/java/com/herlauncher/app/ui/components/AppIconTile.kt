package com.herlauncher.app.ui.components

import android.graphics.Rect
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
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

@OptIn(ExperimentalFoundationApi::class)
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
    isBeingMoved: Boolean = false,
    onLaunch: (android.view.View, Rect?) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val hostView = LocalView.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = when {
            isBeingMoved -> 1.12f
            isPressed -> 0.87f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = 0.52f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "icon_press_scale"
    )

    val boundsRef = remember { arrayOfNulls<Rect>(1) }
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

    // Synchronous LruCache lookup avoids null-frame flicker and coroutine churn during search/scroll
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

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onLaunch(hostView, boundsRef[0]) },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(scaledIconSize)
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
