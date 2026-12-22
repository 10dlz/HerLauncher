package com.herlauncher.app.ui.components

import android.graphics.Rect
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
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
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign

private enum class DockPanelDragMode {
    TAB_SCRUB,
    FREE_PAN
}

private fun rubberBandSigned(raw: Float, limit: Float): Float {
    if (limit <= 1f) return 0f
    val a = abs(raw)
    return sign(raw) * ((a * limit) / (a + limit))
}

private fun scaleRectAroundCenter(rect: androidx.compose.ui.geometry.Rect, sx: Float, sy: Float): androidx.compose.ui.geometry.Rect {
    if (rect.isEmpty) return rect
    val cx = (rect.left + rect.right) * 0.5f
    val cy = (rect.top + rect.bottom) * 0.5f
    val hw = rect.width * 0.5f * sx
    val hh = rect.height * 0.5f * sy
    return androidx.compose.ui.geometry.Rect(cx - hw, cy - hh, cx + hw, cy + hh)
}

private fun sdRoundRectPx(px: Float, py: Float, rect: androidx.compose.ui.geometry.Rect, cornerRadius: Float): Float {
    val cx = (rect.left + rect.right) * 0.5f
    val cy = (rect.top + rect.bottom) * 0.5f
    val hx = ((rect.right - rect.left) * 0.5f).coerceAtLeast(1f)
    val hy = ((rect.bottom - rect.top) * 0.5f).coerceAtLeast(1f)
    val r = cornerRadius.coerceAtMost(minOf(hx, hy))
    val qx = abs(px - cx) - hx + r
    val qy = abs(py - cy) - hy + r
    return minOf(maxOf(qx, qy), 0f) + hypot(qx.coerceAtLeast(0f), qy.coerceAtLeast(0f)) - r
}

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
    val haptics = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    val scope = rememberCoroutineScope()

    var dockRowSize by remember { mutableStateOf(IntSize.Zero) }
    var selectedSlot by rememberSaveable { mutableIntStateOf(0) }
    val clampedSelectedSlot = selectedSlot.coerceIn(0, (slotCount - 1).coerceAtLeast(0))
    val activeSlotIndex = hoveredDockSlot ?: draggedDockIndex ?: clampedSelectedSlot

    var isScrubbingTabs by remember { mutableStateOf(false) }
    var scrubSlotFrac by remember { mutableFloatStateOf(clampedSelectedSlot.toFloat()) }
    var lastHapticSlot by remember { mutableIntStateOf(clampedSelectedSlot) }
    var scrubVelX by remember { mutableFloatStateOf(0f) }

    val lensSlotPos = remember { Animatable(clampedSelectedSlot.toFloat()) }
    LaunchedEffect(activeSlotIndex, isScrubbingTabs) {
        if (!isScrubbingTabs) {
            lastHapticSlot = activeSlotIndex
            lensSlotPos.animateTo(
                activeSlotIndex.toFloat(),
                spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    val isExternalSlotHover = hoveredDockSlot != null || draggedDockIndex != null
    val currentSlotFrac = (if (isScrubbingTabs) scrubSlotFrac else lensSlotPos.value)
        .coerceIn(0f, (slotCount - 1).coerceAtLeast(0).toFloat())
    val slotTravelDist = abs(currentSlotFrac - activeSlotIndex.toFloat()).coerceIn(0f, 1.5f)
    val isActivelyFlowing = isScrubbingTabs || isExternalSlotHover || slotTravelDist > 0.04f

    val flowStretch by animateFloatAsState(
        targetValue = if (isActivelyFlowing) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "dock_droplet_flow_stretch"
    )
    val refractionIntensity = if (isLiquid) (0.22f + 0.78f * flowStretch).coerceIn(0f, 1f) else 0f

    val selectDockSlot: (Int) -> Unit = { idx ->
        val safeIdx = idx.coerceIn(0, (slotCount - 1).coerceAtLeast(0))
        selectedSlot = safeIdx
        lastHapticSlot = safeIdx
    }

    var isPanelPressed by remember { mutableStateOf(false) }
    val currentDraggedDockIndex by rememberUpdatedState(draggedDockIndex)
    val panelOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var panelDragVel by remember { mutableStateOf(Offset.Zero) }

    var isOrbPressed by remember { mutableStateOf(false) }
    var isOrbDragging by remember { mutableStateOf(false) }
    val orbOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var orbDragVel by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(draggedDockIndex) {
        if (draggedDockIndex != null) {
            isPanelPressed = false
            isScrubbingTabs = false
        }
    }

    val panelPressScale by animateFloatAsState(
        targetValue = if (isPanelPressed && draggedDockIndex == null) 1.055f else 1f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
        label = "dock_panel_press_scale"
    )
    val orbPressScale by animateFloatAsState(
        targetValue = if (isOrbPressed) 1.09f else 1f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMedium),
        label = "dock_search_orb_scale"
    )

    val maxPanelPullXPx = with(density) { 56.dp.toPx() }
    val maxPanelPullUpPx = with(density) { 96.dp.toPx() }
    val maxPanelPullDownPx = with(density) { 14.dp.toPx() }
    val maxOrbLeftPx = with(density) { 190.dp.toPx() }
    val maxOrbRightPx = with(density) { 14.dp.toPx() }
    val maxOrbUpPx = with(density) { 105.dp.toPx() }
    val maxOrbDownPx = with(density) { 14.dp.toPx() }

    val panelStretchNormX = ((abs(panelOffset.value.x) / maxPanelPullXPx) + (abs(panelDragVel.x) / 2600f)).coerceIn(0f, 1f)
    val panelStretchNormY = ((abs(panelOffset.value.y) / maxPanelPullUpPx) + (abs(panelDragVel.y) / 2600f)).coerceIn(0f, 1f)
    val panelScaleX = (panelPressScale + 0.065f * panelStretchNormX - 0.032f * panelStretchNormY).coerceIn(0.92f, 1.15f)
    val panelScaleY = (panelPressScale + 0.125f * panelStretchNormY - 0.035f * panelStretchNormX).coerceIn(0.92f, 1.22f)

    val orbStretchNormX = ((abs(orbOffset.value.x) / maxOrbLeftPx) + (abs(orbDragVel.x) / 2200f)).coerceIn(0f, 1f)
    val orbStretchNormY = ((abs(orbOffset.value.y) / maxOrbUpPx) + (abs(orbDragVel.y) / 2200f)).coerceIn(0f, 1f)
    val orbScaleX = (orbPressScale + 0.15f * orbStretchNormX - 0.055f * orbStretchNormY).coerceIn(0.90f, 1.28f)
    val orbScaleY = (orbPressScale + 0.15f * orbStretchNormY - 0.055f * orbStretchNormX).coerceIn(0.90f, 1.28f)

    val effectiveBackdrop = wallpaperBackdrop
    val dockTint = if (isDark) {
        Color(0xFF10131C).copy(alpha = 0.04f)
    } else {
        Color.White.copy(alpha = 0.04f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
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

        val dockTileDp = if (slotCount >= 5) 40.dp else 44.dp

        // Apple-grade Crystal Liquid Glass Dock Capsule + flowing active-tab droplet
        val dockRowContent: @Composable () -> Unit = {
            val slotW = (dockRowSize.width.toFloat() / slotCount.coerceAtLeast(1)).coerceAtLeast(1f)
            val lensCenter = Offset(
                x = (currentSlotFrac + 0.5f) * slotW,
                y = dockRowSize.height * 0.5f
            )
            val baseDropletW = max(slotW * 1.04f, with(density) { 52.dp.toPx() })
            val baseDropletH = minOf(
                dockRowSize.height.toFloat().coerceAtLeast(with(density) { 46.dp.toPx() }),
                with(density) { 52.dp.toPx() }
            )
            val speedRatio = (abs(scrubVelX) / 1400f).coerceIn(0f, 1f)
            val stretchAmount = maxOf(flowStretch, slotTravelDist.coerceAtMost(1f), speedRatio)
            val dropletW = (baseDropletW * (1f + 0.28f * stretchAmount)).coerceAtMost(dockRowSize.width.toFloat().coerceAtLeast(baseDropletW))
            val dropletH = baseDropletH * (1f - 0.06f * slotTravelDist.coerceAtMost(1f) + if (isScrubbingTabs) 0.06f else 0f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .onSizeChanged { dockRowSize = it }
                    .onGloballyPositioned { onDockRowPositioned(it.boundsInWindow()) },
                contentAlignment = Alignment.Center
            ) {
                if (dockRowSize.width > 0 && dockRowSize.height > 0) {
                    LiquidGlassDropletOverlay(
                        lensCenter = lensCenter,
                        lensSize = Size(dropletW, dropletH),
                        activeAmount = if (glass.enabled) 1f else 0.72f,
                        refractionStrength = glass.refractionStrength * (0.45f + 0.55f * stretchAmount),
                        isDark = isDark,
                        accentColor = scheme.primary,
                        modifier = Modifier.matchParentSize()
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassRefraction(
                            size = dockRowSize,
                            lensCenter = lensCenter,
                            lensHalfSize = Size(dropletW * 0.5f, dropletH * 0.5f),
                            activeAmount = refractionIntensity,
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
                        val isSlotSelected = abs(currentSlotFrac - index.toFloat()) < 0.45f
                        val slotSelectionScale by animateFloatAsState(
                            targetValue = when {
                                isHovered -> 1.12f
                                isSlotSelected -> 1.07f
                                else -> 0.96f
                            },
                            animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
                            label = "dock_slot_scale_$index"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .graphicsLayer {
                                    scaleX = slotSelectionScale
                                    scaleY = slotSelectionScale
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isHovered && !isLiquid) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp * settings.iconScale)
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
                                        iconSize = dockTileDp,
                                        isHiddenForDrag = draggedDockIndex == index,
                                        hasNotificationDot = notificationBadges.containsKey(entry.app.packageName),
                                        onLaunch = { view, rect ->
                                            selectDockSlot(index)
                                            onLaunchApp(entry.app, view, rect)
                                        },
                                        onSwipeUp = if (hasSwipeUp) {
                                            {
                                                selectDockSlot(index)
                                                onSwipeUpApp(entry.app)
                                            }
                                        } else null,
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
                                        tileSize = dockTileDp,
                                        isHiddenForDrag = draggedDockIndex == index,
                                        isDropTarget = isHovered,
                                        hasNotificationDot = folderHasBadge,
                                        onOpen = {
                                            selectDockSlot(index)
                                            onOpenFolder(entry.folder)
                                        },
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
            }
        }

        var restPillBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
        var restOrbBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
        val dockHeight = 68.dp

        val wallpaperZoomScale = 1f + 0.09f * settings.wallpaperParallax.coerceIn(0f, 1f)
        val pillCornerPx = with(density) { glass.cornerRadiusDp.dp.toPx() }
        val attractGapPx = with(density) { 8.dp.toPx() }
        val overlapSpanPx = with(density) { 16.dp.toPx() }
        val maxMergePx = with(density) { 42.dp.toPx() }

        val computeLivePillRect: () -> androidx.compose.ui.geometry.Rect = {
            if (restPillBounds.isEmpty) restPillBounds
            else scaleRectAroundCenter(
                restPillBounds.translate(panelOffset.value.x, panelOffset.value.y),
                panelScaleX,
                panelScaleY
            )
        }
        val computeLiveOrbCenter: () -> Offset = {
            if (restOrbBounds.isEmpty) Offset.Zero
            else restOrbBounds.center + orbOffset.value
        }
        val computeLiveOrbRadii: () -> Size = {
            if (restOrbBounds.isEmpty) Size.Zero
            else Size(
                width = (restOrbBounds.width * 0.5f) * orbScaleX,
                height = (restOrbBounds.height * 0.5f) * orbScaleY
            )
        }
        val computeSurfaceGapPx: () -> Float = {
            val p = computeLivePillRect()
            val c = computeLiveOrbCenter()
            val r = computeLiveOrbRadii()
            if (p.isEmpty || r.width <= 1f) Float.MAX_VALUE
            else sdRoundRectPx(c.x, c.y, p, pillCornerPx) - minOf(r.width, r.height)
        }
        val computeLiveMergePx: () -> Float = {
            if (!glass.enabled || !isLiquid) 0f
            else {
                val gap = computeSurfaceGapPx()
                val t = ((attractGapPx - gap) / (attractGapPx + overlapSpanPx)).coerceIn(0f, 1f)
                val snapEase = 1f - (1f - t) * (1f - t)
                snapEase * maxMergePx
            }
        }

        // Tactile snap feedback when the dragged Search orb or panel enters liquid coalescence
        LaunchedEffect(isLiquid, attractGapPx) {
            var wasCoalesced = false
            snapshotFlow { computeSurfaceGapPx() <= attractGapPx * 0.65f }
                .collect { nowCoalesced ->
                    if (nowCoalesced && !wasCoalesced && (isPanelPressed || isOrbDragging)) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    wasCoalesced = nowCoalesced
                }
        }

        val scrubPadHPx = with(density) { 8.dp.toPx() }
        val verticalBreakoutPx = with(density) { 20.dp.toPx() }

        Box(modifier = Modifier.fillMaxWidth()) {
            if (glass.enabled) {
                LiveLiquidMetaballDockBackdrop(
                    pillWindowBounds = computeLivePillRect,
                    orbWindowCenter = computeLiveOrbCenter,
                    orbRadiiPx = computeLiveOrbRadii,
                    mergeAmountPx = computeLiveMergePx,
                    glass = glass,
                    isDark = isDark,
                    backdrop = effectiveBackdrop,
                    blurredBackdrop = blurredBackdrop,
                    parallaxOffsetPx = parallaxOffsetPx,
                    cornerRadiusDp = glass.cornerRadiusDp,
                    tintColor = dockTint,
                    debugCheckerboard = settings.debugCheckerboard,
                    backdropScaleFactor = wallpaperZoomScale,
                    modifier = Modifier.matchParentSize()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Interactive draggable, stretchy, springy dock capsule + active-tab droplet scrubbing
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(dockHeight)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInWindow()
                            val sz = coords.size
                            val b = androidx.compose.ui.geometry.Rect(pos.x, pos.y, pos.x + sz.width, pos.y + sz.height)
                            if (b != restPillBounds) restPillBounds = b
                        }
                        .pointerInput(slotCount, isExternalSlotHover) {
                            val touchSlop = viewConfig.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial
                                )
                                if (currentDraggedDockIndex != null) return@awaitEachGesture

                                isPanelPressed = true
                                val downTime = down.uptimeMillis
                                val downPos = down.position
                                var prevPos = downPos
                                var prevTime = downTime
                                var dragMode: DockPanelDragMode? = null
                                var yieldToLongPress = false
                                var freePanAccum = Offset.Zero

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            if (dragMode != null) change.consume()
                                            break
                                        }
                                        if (yieldToLongPress || currentDraggedDockIndex != null) {
                                            isPanelPressed = false
                                            continue
                                        }

                                        val pos = change.position
                                        val nowTime = change.uptimeMillis
                                        val totalDelta = pos - downPos
                                        val dt = ((nowTime - prevTime).coerceIn(4L, 64L)) / 1000f
                                        val stepDelta = pos - prevPos

                                        if (dragMode == null) {
                                            if ((nowTime - downTime) >= viewConfig.longPressTimeoutMillis) {
                                                yieldToLongPress = true
                                                isPanelPressed = false
                                                continue
                                            }
                                            if (hypot(totalDelta.x, totalDelta.y) > touchSlop) {
                                                dragMode = if (
                                                    abs(totalDelta.y) > touchSlop * 1.1f &&
                                                    abs(totalDelta.y) >= abs(totalDelta.x) * 0.72f
                                                ) {
                                                    freePanAccum = totalDelta
                                                    DockPanelDragMode.FREE_PAN
                                                } else {
                                                    isScrubbingTabs = true
                                                    DockPanelDragMode.TAB_SCRUB
                                                }
                                                change.consume()
                                            }
                                        }

                                        if (dragMode != null) {
                                            change.consume()
                                            val vx = stepDelta.x / dt
                                            val vy = stepDelta.y / dt
                                            panelDragVel = Offset(vx, vy)
                                            scrubVelX = vx

                                            if (dragMode == DockPanelDragMode.TAB_SCRUB) {
                                                if (abs(totalDelta.y) > verticalBreakoutPx) {
                                                    isScrubbingTabs = false
                                                    val finalIdx = scrubSlotFrac.roundToInt().coerceIn(0, (slotCount - 1).coerceAtLeast(0))
                                                    selectDockSlot(finalIdx)
                                                    freePanAccum = panelOffset.value + stepDelta
                                                    dragMode = DockPanelDragMode.FREE_PAN
                                                } else {
                                                    val rowW = (dockRowSize.width.toFloat()).coerceAtLeast(1f)
                                                    val sW = (rowW / slotCount.coerceAtLeast(1)).coerceAtLeast(1f)
                                                    val localX = pos.x - panelOffset.value.x - scrubPadHPx
                                                    val rawSlotF = (localX / sW) - 0.5f
                                                    val clampedF = rawSlotF.coerceIn(0f, (slotCount - 1).coerceAtLeast(0).toFloat())
                                                    scrubSlotFrac = clampedF
                                                    val hoverIdx = clampedF.roundToInt().coerceIn(0, (slotCount - 1).coerceAtLeast(0))
                                                    if (hoverIdx != lastHapticSlot) {
                                                        lastHapticSlot = hoverIdx
                                                        selectedSlot = hoverIdx
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }

                                                    val overdragX = when {
                                                        rawSlotF < 0f -> rawSlotF * sW
                                                        rawSlotF > (slotCount - 1).coerceAtLeast(0).toFloat() ->
                                                            (rawSlotF - (slotCount - 1).coerceAtLeast(0)) * sW
                                                        else -> 0f
                                                    }
                                                    val desiredX = totalDelta.x * 0.30f + overdragX * 0.72f
                                                    val desiredY = totalDelta.y * 0.70f
                                                    val rbX = rubberBandSigned(desiredX, maxPanelPullXPx)
                                                    val rbY = if (desiredY < 0f) rubberBandSigned(desiredY, maxPanelPullUpPx) else rubberBandSigned(desiredY, maxPanelPullDownPx)
                                                    scope.launch { panelOffset.snapTo(Offset(rbX, rbY)) }
                                                }
                                            }

                                            if (dragMode == DockPanelDragMode.FREE_PAN) {
                                                freePanAccum += stepDelta
                                                val rbX = rubberBandSigned(freePanAccum.x, maxPanelPullXPx)
                                                val rbY = if (freePanAccum.y < 0f) rubberBandSigned(freePanAccum.y, maxPanelPullUpPx) else rubberBandSigned(freePanAccum.y, maxPanelPullDownPx)
                                                scope.launch { panelOffset.snapTo(Offset(rbX, rbY)) }
                                            }
                                        }

                                        prevPos = pos
                                        prevTime = nowTime
                                    }
                                } finally {
                                    isPanelPressed = false
                                    scrubVelX = 0f
                                    panelDragVel = Offset.Zero
                                    if (isScrubbingTabs) {
                                        val finalIdx = scrubSlotFrac.roundToInt().coerceIn(0, (slotCount - 1).coerceAtLeast(0))
                                        val fromF = scrubSlotFrac
                                        isScrubbingTabs = false
                                        selectDockSlot(finalIdx)
                                        scope.launch {
                                            lensSlotPos.snapTo(fromF)
                                            lensSlotPos.animateTo(
                                                finalIdx.toFloat(),
                                                spring(dampingRatio = 0.54f, stiffness = Spring.StiffnessMediumLow)
                                            )
                                        }
                                    }
                                    dragMode = null
                                    if (panelOffset.value != Offset.Zero) {
                                        scope.launch {
                                            panelOffset.animateTo(
                                                Offset.Zero,
                                                spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                translationX = panelOffset.value.x
                                translationY = panelOffset.value.y
                                scaleX = panelScaleX
                                scaleY = panelScaleY
                            }
                            .clip(dockShape),
                        contentAlignment = Alignment.Center
                    ) {
                        dockRowContent()
                    }
                }

                // Interactive draggable, stretchy, springy circular Search orb
                Box(
                    modifier = Modifier
                        .size(dockHeight)
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInWindow()
                            val sz = coords.size
                            val b = androidx.compose.ui.geometry.Rect(pos.x, pos.y, pos.x + sz.width, pos.y + sz.height)
                            if (b != restOrbBounds) restOrbBounds = b
                        }
                        .pointerInput(Unit) {
                            val touchSlop = viewConfig.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                isOrbPressed = true
                                isOrbDragging = false
                                val downPos = down.position
                                var prevPos = downPos
                                var prevTime = down.uptimeMillis
                                var rawOrbOffset = Offset.Zero
                                var movedPastSlop = false

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }

                                        val pos = change.position
                                        val nowTime = change.uptimeMillis
                                        val dt = ((nowTime - prevTime).coerceIn(4L, 64L)) / 1000f
                                        val stepDelta = pos - prevPos
                                        val totalDelta = pos - downPos

                                        if (!movedPastSlop && hypot(totalDelta.x, totalDelta.y) > touchSlop) {
                                            movedPastSlop = true
                                            isOrbDragging = true
                                            rawOrbOffset = totalDelta
                                        } else if (movedPastSlop) {
                                            rawOrbOffset += stepDelta
                                        }

                                        if (movedPastSlop) {
                                            change.consume()
                                            orbDragVel = Offset(stepDelta.x / dt, stepDelta.y / dt)
                                            val clampedX = if (rawOrbOffset.x < 0f) {
                                                rubberBandSigned(rawOrbOffset.x, maxOrbLeftPx)
                                            } else {
                                                rubberBandSigned(rawOrbOffset.x, maxOrbRightPx)
                                            }
                                            val clampedY = if (rawOrbOffset.y < 0f) {
                                                rubberBandSigned(rawOrbOffset.y, maxOrbUpPx)
                                            } else {
                                                rubberBandSigned(rawOrbOffset.y, maxOrbDownPx)
                                            }
                                            scope.launch { orbOffset.snapTo(Offset(clampedX, clampedY)) }
                                        }

                                        prevPos = pos
                                        prevTime = nowTime
                                    }

                                    if (!movedPastSlop) {
                                        onOpenSearch()
                                    }
                                } finally {
                                    isOrbPressed = false
                                    isOrbDragging = false
                                    orbDragVel = Offset.Zero
                                    if (orbOffset.value != Offset.Zero) {
                                        scope.launch {
                                            orbOffset.animateTo(
                                                Offset.Zero,
                                                spring(dampingRatio = 0.46f, stiffness = Spring.StiffnessMediumLow)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                translationX = orbOffset.value.x
                                translationY = orbOffset.value.y
                                scaleX = orbScaleX
                                scaleY = orbScaleY
                            }
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Поиск",
                            tint = if (isDark) Color.White.copy(alpha = 0.94f) else Color(0xFF141821).copy(alpha = 0.92f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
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
                .height(44.dp)
                .onGloballyPositioned { pillBounds = it.boundsInWindow() }
                .graphicsLayer {
                    scaleX = searchScale
                    scaleY = searchScale
                }

            val pillContent: @Composable () -> Unit = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clickable(
                            interactionSource = searchInteraction,
                            indication = null,
                            onClick = onOpenSearch
                        )
                        .padding(start = 15.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Поиск",
                        tint = if (isDark) Color.White.copy(alpha = 0.90f) else scheme.onSurface.copy(alpha = 0.86f),
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Поиск",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = if (isDark) Color.White.copy(alpha = 0.84f) else scheme.onSurface.copy(alpha = 0.82f),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onVoiceSearch, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = if (showAiButton) "Голосовой запрос HerAi" else "Голосовой поиск",
                            tint = if (isDark) Color.White.copy(alpha = 0.90f) else scheme.onSurface.copy(alpha = 0.86f),
                            modifier = Modifier.size(18.dp)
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
                    .size(44.dp)
                    .onGloballyPositioned { orbBounds = it.boundsInWindow() }
                    .graphicsLayer {
                        scaleX = catScale
                        scaleY = catScale
                    }

                val catInner: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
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
                            contentDescription = "HerAi",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(31.dp)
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
