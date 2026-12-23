package com.herlauncher.app.ui.components

import android.graphics.Rect
import android.view.View
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.KeyboardArrowRight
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.icons.IconShapeHelper
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.FolderPreviewStyle
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.service.AppNotificationBadge

@Composable
fun FolderIconTile(
    folder: HomeItem.FolderItem,
    appMap: Map<String, AppInfo>,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    showLabel: Boolean,
    tileSize: Dp = 54.dp,
    isHiddenForDrag: Boolean = false,
    isDropTarget: Boolean = false,
    hasNotificationDot: Boolean = false,
    notificationBadges: Map<String, AppNotificationBadge> = emptyMap(),
    onOpen: () -> Unit,
    onLaunchDirectApp: ((AppInfo, View, Rect?) -> Unit)? = null,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
    wallpaperBackdrop: ImageBitmap? = null,
    blurredBackdrop: ImageBitmap? = null,
    parallaxOffsetPx: Float = 0f
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val hostView = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            isDropTarget -> 1.08f
            pressed -> 0.94f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium),
        label = "folder_scale"
    )
    val iconShape = remember(settings.iconShape) { IconShapeHelper.toComposeShape(settings.iconShape) }
    val scaledSize = tileSize * settings.iconScale
    val previewApps = remember(folder.appKeys, appMap) {
        folder.appKeys.mapNotNull { appMap[it] }.take(if (folder.isLarge) 7 else 4)
    }
    var tileLayoutCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val latestOnOpen by rememberUpdatedState(onOpen)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

    if (folder.isLarge) {
        val largeShape = RoundedCornerShape(28.dp)
        val useLargeCrystal = settings.glassDock.enabled && settings.glassWidgets &&
            (wallpaperBackdrop != null || blurredBackdrop != null) && !isDropTarget

        val largeInner: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                @Composable
                fun LargeSlotTile(app: AppInfo?, modifier: Modifier = Modifier) {
                    Box(modifier = modifier, contentAlignment = Alignment.Center) {
                        if (app == null) return@Box
                        val slotBounds = remember { arrayOf<androidx.compose.ui.geometry.Rect?>(null) }
                        val slotBadge = notificationBadges.containsKey(app.packageName) && settings.showNotificationDots
                        val iconDp = 46.dp * settings.iconScale.coerceIn(0.82f, 1.08f)
                        Box(
                            modifier = Modifier
                                .size(iconDp)
                                .onGloballyPositioned { slotBounds[0] = it.boundsInWindow() }
                                .clip(iconShape)
                                .clickable {
                                    val r = slotBounds[0]?.let {
                                        Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt())
                                    }
                                    if (onLaunchDirectApp != null) {
                                        onLaunchDirectApp(app, hostView, r)
                                    } else {
                                        onOpen()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            MiniFolderAppIcon(
                                app = app,
                                iconEngine = iconEngine,
                                settings = settings,
                                isDark = isDark,
                                size = iconDp
                            )
                            if (slotBadge) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(scheme.primary)
                                        .border(1.5.dp, scheme.surface, CircleShape)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LargeSlotTile(previewApps.getOrNull(0), Modifier.weight(1f))
                        LargeSlotTile(previewApps.getOrNull(1), Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LargeSlotTile(previewApps.getOrNull(2), Modifier.weight(1f))
                        val overflowApps = previewApps.drop(3).take(4)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isDark) Color.White.copy(alpha = 0.08f)
                                    else scheme.surfaceContainerHighest.copy(alpha = 0.55f)
                                )
                                .clickable(onClick = onOpen),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                for (r in 0..1) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        for (c in 0..1) {
                                            val mini = overflowApps.getOrNull(r * 2 + c)
                                            if (mini != null) {
                                                MiniFolderAppIcon(
                                                    app = mini,
                                                    iconEngine = iconEngine,
                                                    settings = settings,
                                                    isDark = isDark,
                                                    size = 16.dp
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(iconShape)
                                                        .background(
                                                            if (isDark) Color.White.copy(alpha = 0.10f)
                                                            else scheme.onSurface.copy(alpha = 0.08f)
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showLabel) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = folder.title.ifBlank { "Папка" },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.45f),
                                offset = Offset(0f, 1.5f),
                                blurRadius = 4f
                            )
                        ),
                        color = if (isDark || settings.glassDock.enabled) Color.White else scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(2.dp)
                .graphicsLayer {
                    alpha = if (isHiddenForDrag) 0f else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .onGloballyPositioned { tileLayoutCoords = it }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = { latestOnOpen() }
                )
                .pointerInput(folder.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { localOffset ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            val coords = tileLayoutCoords
                            val windowPos = if (coords != null && coords.isAttached) {
                                coords.localToWindow(localOffset)
                            } else {
                                localOffset
                            }
                            latestOnDragStart(windowPos)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            latestOnDrag(dragAmount)
                        },
                        onDragEnd = { latestOnDragEnd() },
                        onDragCancel = { latestOnDragCancel() }
                    )
                }
        ) {
            if (useLargeCrystal) {
                CrystalGlassSurface(
                    shape = largeShape,
                    cornerRadiusDp = 28f,
                    glass = settings.glassDock,
                    isDark = isDark,
                    backdrop = wallpaperBackdrop,
                    blurredBackdrop = blurredBackdrop,
                    tintColor = if (isDark) Color(0xFF141824) else Color.White,
                    elevationDp = 8.dp,
                    parallaxOffsetPx = parallaxOffsetPx,
                    modifier = Modifier.fillMaxSize()
                ) {
                    largeInner()
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(largeShape)
                        .background(
                            if (isDropTarget) scheme.primaryContainer.copy(alpha = 0.94f)
                            else scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.78f else 0.88f)
                        )
                        .border(
                            width = if (isDropTarget) 2.dp else 1.dp,
                            color = if (isDropTarget) scheme.primary else Color.White.copy(alpha = if (isDark) 0.16f else 0.45f),
                            shape = largeShape
                        )
                ) {
                    largeInner()
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .graphicsLayer { alpha = if (isHiddenForDrag) 0f else 1f }
            .onGloballyPositioned { tileLayoutCoords = it }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { latestOnOpen() }
            )
            .pointerInput(folder.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val coords = tileLayoutCoords
                        val windowPos = if (coords != null && coords.isAttached) {
                            coords.localToWindow(localOffset)
                        } else {
                            localOffset
                        }
                        latestOnDragStart(windowPos)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        latestOnDrag(dragAmount)
                    },
                    onDragEnd = { latestOnDragEnd() },
                    onDragCancel = { latestOnDragCancel() }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(scaledSize),
            contentAlignment = Alignment.Center
        ) {
            val useCrystal = settings.glassDock.enabled && settings.glassWidgets &&
                (wallpaperBackdrop != null || blurredBackdrop != null) && !isDropTarget
            val previewPadding = Modifier.padding(
                if (settings.folderPreviewStyle == FolderPreviewStyle.COVER) 5.dp else 6.dp
            )
            val innerIcons: @Composable () -> Unit = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(previewPadding),
                    contentAlignment = Alignment.Center
                ) {
                    if (settings.folderPreviewStyle == FolderPreviewStyle.COVER && previewApps.isNotEmpty()) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            MiniFolderAppIcon(
                                app = previewApps.first(),
                                iconEngine = iconEngine,
                                settings = settings,
                                isDark = isDark,
                                size = scaledSize * 0.56f,
                                modifier = Modifier.align(Alignment.TopStart)
                            )
                            Row(
                                modifier = Modifier.align(Alignment.BottomEnd),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                previewApps.drop(1).take(2).forEach { miniApp ->
                                    MiniFolderAppIcon(
                                        app = miniApp,
                                        iconEngine = iconEngine,
                                        settings = settings,
                                        isDark = isDark,
                                        size = scaledSize * 0.28f
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            for (r in 0..1) {
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    for (c in 0..1) {
                                        val app = previewApps.getOrNull(r * 2 + c)
                                        MiniFolderAppIcon(
                                            app = app,
                                            iconEngine = iconEngine,
                                            settings = settings,
                                            isDark = isDark,
                                            size = (scaledSize - 18.dp) / 2f
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (useCrystal) {
                CrystalGlassSurface(
                    shape = iconShape,
                    cornerRadiusDp = 16f,
                    glass = settings.glassDock,
                    isDark = isDark,
                    backdrop = wallpaperBackdrop,
                    blurredBackdrop = blurredBackdrop,
                    tintColor = if (isDark) Color(0xFF141824) else Color.White,
                    elevationDp = 4.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                ) {
                    innerIcons()
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(iconShape)
                        .background(
                            if (isDropTarget) scheme.primaryContainer.copy(alpha = 0.94f)
                            else scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.78f else 0.88f)
                        )
                        .border(
                            width = if (isDropTarget) 2.dp else 1.dp,
                            color = if (isDropTarget) scheme.primary else Color.White.copy(alpha = if (isDark) 0.16f else 0.45f),
                            shape = iconShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    innerIcons()
                }
            }

            if (hasNotificationDot && settings.showNotificationDots) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(1.dp)
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(scheme.primary)
                        .border(1.5.dp, scheme.surface, CircleShape)
                )
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = folder.title.ifBlank { "Папка" },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.55f),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 4f
                    )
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
private fun MiniFolderAppIcon(
    app: AppInfo?,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val iconShape = remember(settings.iconShape) { IconShapeHelper.toComposeShape(settings.iconShape) }

    if (app == null) {
        Box(modifier = modifier.size(size))
        return
    }

    val customUri = settings.customIconUriByKey[app.key]
    val cacheKey = iconEngine.buildCacheKey(
        appKey = app.key,
        iconShape = settings.iconShape,
        iconThemeMode = settings.iconThemeMode,
        activeIconPack = settings.activeIconPackPackage,
        customIconUri = customUri,
        colorScheme = scheme,
        isDark = isDark,
        sizePx = 96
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
                sizePx = 96
            )
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(iconShape)
            .background(scheme.primaryContainer.copy(alpha = 0.4f)),
        contentAlignment = Alignment.Center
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
    notificationBadges: Map<String, AppNotificationBadge>,
    iconEngine: IconEngine,
    settings: LauncherSettings,
    isDark: Boolean,
    getDisplayLabel: (AppInfo) -> String,
    onCardBoundsChanged: (androidx.compose.ui.geometry.Rect?) -> Unit,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onReorderApp: (Int, Int) -> Unit,
    onLaunchApp: (AppInfo, View, Rect?) -> Unit,
    onDragAppStart: (AppInfo, Offset) -> Unit,
    onDragApp: (Offset) -> Unit,
    onDragAppEnd: () -> Unit,
    onDragAppCancel: () -> Unit,
    onRequestAddApp: () -> Unit,
    wallpaperBackdrop: ImageBitmap? = null,
    blurredBackdrop: ImageBitmap? = null
) {
    if (folder == null) return

    val scheme = MaterialTheme.colorScheme
    var titleDraft by remember(folder.id, folder.title) { mutableStateOf(folder.title) }
    var reorderMode by remember(folder.id) { mutableStateOf(false) }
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
                    val s = 0.84f + 0.16f * openProgress
                    scaleX = s
                    scaleY = s
                }
            }
            .background(Color.Black.copy(alpha = 0.44f))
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
        val folderBg = if (settings.glassWidgets) {
            scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.84f else 0.90f)
        } else {
            scheme.surfaceContainerHigh
        }
        val folderRim = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.28f else 0.72f),
                scheme.primary.copy(alpha = 0.20f),
                Color.White.copy(alpha = if (isDark) 0.08f else 0.22f)
            )
        )

        val useCrystalModal = settings.glassWidgets && (wallpaperBackdrop != null || blurredBackdrop != null)
        FolderModalContainer(
            useCrystal = useCrystalModal,
            settings = settings,
            isDark = isDark,
            wallpaperBackdrop = wallpaperBackdrop,
            blurredBackdrop = blurredBackdrop,
            folderBg = folderBg,
            folderRim = folderRim,
            onBoundsChanged = onCardBoundsChanged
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
                    if (appsInFolder.size > 1) {
                        Surface(
                            shape = CircleShape,
                            color = if (reorderMode) scheme.primaryContainer else scheme.surfaceContainer,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { reorderMode = !reorderMode }
                        ) {
                            Text(
                                text = if (reorderMode) "Готово" else "Порядок",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (reorderMode) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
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
                        .heightIn(max = 340.dp),
                    contentPadding = PaddingValues(4.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(appsInFolder, key = { _, app -> app.key }) { index, app ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.animateItem()
                        ) {
                            AppIconTile(
                                app = app,
                                displayLabel = getDisplayLabel(app),
                                iconEngine = iconEngine,
                                settings = settings,
                                isDark = isDark,
                                showLabel = true,
                                onWallpaperSurface = false,
                                hasNotificationDot = notificationBadges.containsKey(app.packageName),
                                onLaunch = { view, rect ->
                                    if (!reorderMode) {
                                        onDismiss()
                                        onLaunchApp(app, view, rect)
                                    }
                                },
                                onDragStart = { rootOffset -> onDragAppStart(app, rootOffset) },
                                onDrag = onDragApp,
                                onDragEnd = onDragAppEnd,
                                onDragCancel = onDragAppCancel
                            )
                            if (reorderMode) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { if (index > 0) onReorderApp(index, index - 1) },
                                        enabled = index > 0,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.KeyboardArrowLeft,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { if (index < appsInFolder.lastIndex) onReorderApp(index, index + 1) },
                                        enabled = index < appsInFolder.lastIndex,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.KeyboardArrowRight,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderModalContainer(
    useCrystal: Boolean,
    settings: LauncherSettings,
    isDark: Boolean,
    wallpaperBackdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap?,
    folderBg: Color,
    folderRim: Brush,
    onBoundsChanged: (androidx.compose.ui.geometry.Rect?) -> Unit,
    content: @Composable () -> Unit
) {
    val cardModifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .onGloballyPositioned { onBoundsChanged(it.boundsInWindow()) }
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {}
        )

    if (useCrystal) {
        CrystalGlassSurface(
            shape = RoundedCornerShape(32.dp),
            cornerRadiusDp = 32f,
            glass = settings.glassDock,
            isDark = isDark,
            backdrop = wallpaperBackdrop,
            blurredBackdrop = blurredBackdrop,
            tintColor = if (isDark) Color(0xFF141824) else Color.White,
            elevationDp = 18.dp,
            forceEnableGlass = true,
            modifier = cardModifier
        ) {
            content()
        }
    } else {
        Surface(
            modifier = cardModifier.border(1.dp, folderRim, RoundedCornerShape(32.dp)),
            shape = RoundedCornerShape(32.dp),
            color = folderBg,
            tonalElevation = 8.dp
        ) {
            content()
        }
    }
}
