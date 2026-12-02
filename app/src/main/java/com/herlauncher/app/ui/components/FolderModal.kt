package com.herlauncher.app.ui.components

import android.graphics.Rect
import android.view.View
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.icons.IconShapeHelper
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.LauncherSettings

@Composable
fun FolderIconTile(
    folder: HomeItem.FolderItem,
    appMap: Map<String, AppInfo>,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    showLabel: Boolean,
    isHiddenForDrag: Boolean = false,
    isDropTarget: Boolean = false,
    onOpen: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            isDropTarget -> 1.18f
            pressed -> 0.88f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.54f, stiffness = Spring.StiffnessMedium),
        label = "folder_scale"
    )
    val shape = remember(settings.iconShape) { IconShapeHelper.toComposeShape(settings.iconShape) }
    val folderApps = remember(folder.appKeys, appMap) {
        folder.appKeys.mapNotNull { appMap[it] }.take(4)
    }
    val tileWindowTopLeft = remember { arrayOf(Offset.Zero) }

    Column(
        modifier = modifier
            .graphicsLayer {
                alpha = if (isHiddenForDrag) 0f else 1f
                scaleX = scale
                scaleY = scale
            }
            .onGloballyPositioned { tileWindowTopLeft[0] = it.boundsInWindow().topLeft }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onOpen
            )
            .pointerInput(folder.id) {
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
                    onDragCancel = onDragCancel
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(54.dp * settings.iconScale)
                .clip(shape)
                .background(
                    if (isDropTarget) scheme.primaryContainer.copy(alpha = 0.9f)
                    else scheme.surfaceContainerHigh.copy(alpha = 0.78f)
                )
                .border(
                    width = if (isDropTarget) 2.dp else 1.dp,
                    color = if (isDropTarget) scheme.primary else scheme.outlineVariant.copy(alpha = 0.35f),
                    shape = shape
                )
                .padding(7.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                for (r in 0..1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (c in 0..1) {
                            val app = folderApps.getOrNull(r * 2 + c)
                            if (app != null) {
                                MiniFolderIcon(
                                    app = app,
                                    iconEngine = iconEngine,
                                    settings = settings,
                                    isDark = isDark
                                )
                            } else {
                                Spacer(modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = folder.title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1.5f), 4f)
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MiniFolderIcon(
    app: AppInfo,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val customUri = settings.customIconUriByKey[app.key]
    val cacheKey = iconEngine.buildCacheKey(
        appKey = app.key,
        iconShape = settings.iconShape,
        iconThemeMode = settings.iconThemeMode,
        activeIconPack = settings.activeIconPackPackage,
        customIconUri = customUri,
        colorScheme = scheme,
        isDark = isDark,
        sizePx = 64
    )
    var bmp by remember(cacheKey) { mutableStateOf(iconEngine.getCachedIcon(cacheKey)) }
    LaunchedEffect(cacheKey) {
        if (bmp == null) {
            bmp = iconEngine.loadIconBitmap(
                app = app,
                iconShape = settings.iconShape,
                iconThemeMode = settings.iconThemeMode,
                activeIconPack = settings.activeIconPackPackage,
                customIconUri = customUri,
                colorScheme = scheme,
                isDark = isDark,
                sizePx = 64
            )
        }
    }

    val shape = remember(settings.iconShape) { IconShapeHelper.toComposeShape(settings.iconShape) }
    Box(
        modifier = Modifier
            .size(17.dp)
            .clip(shape)
    ) {
        bmp?.let {
            Image(bitmap = it, contentDescription = null, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
fun FolderModalOverlay(
    folder: HomeItem.FolderItem?,
    hiddenDuringDrag: Boolean,
    appMap: Map<String, AppInfo>,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    getDisplayLabel: (AppInfo) -> String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onLaunchApp: (AppInfo, View, Rect?) -> Unit,
    onDragAppStart: (AppInfo, Offset) -> Unit,
    onDragApp: (Offset) -> Unit,
    onDragAppEnd: () -> Unit,
    onDragAppCancel: () -> Unit,
    onRequestAddApp: () -> Unit
) {
    // Keep subtree mounted invisibly during drag-out so pointerInput stays alive until drop
    if (folder == null) return

    val scheme = MaterialTheme.colorScheme
    var titleDraft by remember(folder.id, folder.title) { mutableStateOf(folder.title) }
    val appsInFolder = remember(folder.appKeys, appMap) {
        folder.appKeys.mapNotNull { appMap[it] }
    }
    var expanded by remember(folder.id) { mutableStateOf(false) }
    LaunchedEffect(folder.id) { expanded = true }
    val openProgress by animateFloatAsState(
        targetValue = if (expanded && !hiddenDuringDrag) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "folder_open"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                if (hiddenDuringDrag) {
                    alpha = 0f
                    translationY = size.height * 2f
                } else {
                    alpha = openProgress
                    val s = 0.82f + 0.18f * openProgress
                    scaleX = s
                    scaleY = s
                }
            }
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (!hiddenDuringDrag) {
                        onRename(titleDraft)
                        onDismiss()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(32.dp),
            color = scheme.surfaceContainerHigh,
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = titleDraft,
                        onValueChange = {
                            titleDraft = it
                            onRename(it)
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            color = scheme.onSurface,
                            fontSize = 22.sp
                        ),
                        cursorBrush = SolidColor(scheme.primary),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onRequestAddApp) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Добавить",
                            tint = scheme.primary
                        )
                    }
                    IconButton(onClick = {
                        onRename(titleDraft)
                        onDismiss()
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Закрыть",
                            tint = scheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    contentPadding = PaddingValues(4.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(appsInFolder, key = { it.key }) { app ->
                        AppIconTile(
                            app = app,
                            displayLabel = getDisplayLabel(app),
                            iconEngine = iconEngine,
                            settings = settings,
                            isDark = isDark,
                            showLabel = true,
                            onWallpaperSurface = false,
                            onLaunch = { view, rect ->
                                onDismiss()
                                onLaunchApp(app, view, rect)
                            },
                            onDragStart = { rootOffset -> onDragAppStart(app, rootOffset) },
                            onDrag = onDragApp,
                            onDragEnd = onDragAppEnd,
                            onDragCancel = onDragAppCancel
                        )
                    }
                }
            }
        }
    }
}
