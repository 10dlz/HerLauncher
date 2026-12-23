package com.herlauncher.app

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.View
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.herlauncher.app.data.AiActionType
import com.herlauncher.app.data.AiChatMessage
import com.herlauncher.app.data.HerVoiceEngine
import com.herlauncher.app.data.SystemWidgetProviderEntry
import com.herlauncher.app.model.AiVoiceReplyMode
import com.herlauncher.app.model.AppAnimationStyle
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.DoubleTapAction
import com.herlauncher.app.model.DragSession
import com.herlauncher.app.model.DragSource
import com.herlauncher.app.model.DropTarget
import com.herlauncher.app.model.HomeItem
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.SwipeDownAction
import com.herlauncher.app.model.computeDropTarget
import com.herlauncher.app.model.isMoveBlockedByLayoutLock
import com.herlauncher.app.service.HerLockAccessibilityService
import com.herlauncher.app.theme.HerLauncherTheme
import com.herlauncher.app.ui.components.AddWidgetSheet
import com.herlauncher.app.ui.components.AiAssistantOverlay
import com.herlauncher.app.ui.components.AppActionSheet
import com.herlauncher.app.ui.components.AppPickerSheet
import com.herlauncher.app.ui.components.CustomizeAppSheet
import com.herlauncher.app.ui.components.DrawerOverlay
import com.herlauncher.app.ui.components.FloatingDragIcon
import com.herlauncher.app.ui.components.FolderActionSheet
import com.herlauncher.app.ui.components.FolderModalOverlay
import com.herlauncher.app.ui.components.HomeOptionsSheet
import com.herlauncher.app.ui.components.HomeScreen
import com.herlauncher.app.ui.components.PinnedShortcutActionSheet
import com.herlauncher.app.ui.components.WidgetActionSheet
import com.herlauncher.app.ui.screens.SettingsPage
import com.herlauncher.app.ui.screens.SettingsScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.roundToInt

class LauncherActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val homeIntentTick = MutableStateFlow(0)
    private val openPreferencesTick = MutableStateFlow(0)
    private val resumeTick = MutableStateFlow(0)
    private var lastResumeReloadMs = 0L
    private var hasPausedOnce = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            HerLauncherRoot(
                viewModel = viewModel,
                homeIntentTick = homeIntentTick,
                openPreferencesTick = openPreferencesTick,
                resumeTick = resumeTick
            )
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.systemWidgetController.startListening()
    }

    override fun onStop() {
        super.onStop()
        viewModel.systemWidgetController.stopListening()
    }

    override fun onPause() {
        super.onPause()
        hasPausedOnce = true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDefaultHomeStatus()
        viewModel.refreshDeviceSnapshot()
        viewModel.mediaControllerManager.refreshSessions()
        if (hasPausedOnce) {
            resumeTick.value++
        }
        val now = System.currentTimeMillis()
        if (now - lastResumeReloadMs > 5000L) {
            lastResumeReloadMs = now
            viewModel.refreshPaletteAndWallpaper(forceWallpaperReload = true)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_APPLICATION_PREFERENCES) {
            openPreferencesTick.value++
        } else if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            homeIntentTick.value++
        }
    }
}

private data class AppContextRequest(
    val app: AppInfo,
    val homeItem: HomeItem.AppShortcut?,
    val dockIndex: Int?,
    val folderId: String?
)

private data class PendingSystemWidget(
    val appWidgetId: Int,
    val entry: SystemWidgetProviderEntry
)

@Composable
private fun HerLauncherRoot(
    viewModel: LauncherViewModel,
    homeIntentTick: MutableStateFlow<Int>,
    openPreferencesTick: MutableStateFlow<Int>,
    resumeTick: MutableStateFlow<Int>
) {
    val settings by viewModel.settings.collectAsState()
    val layout by viewModel.layout.collectAsState()
    val allApps by viewModel.allApps.collectAsState()
    val visibleDrawerApps by viewModel.visibleDrawerApps.collectAsState()
    val appMap by viewModel.appMap.collectAsState()
    val notificationBadges by viewModel.notificationBadges.collectAsState()
    val installedSystemWidgets by viewModel.installedSystemWidgets.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val wallpaperSeeds by viewModel.wallpaperSeeds.collectAsState()
    val effectiveSeedArgb by viewModel.effectiveSeedArgb.collectAsState()
    val wallpaperBackdrop by viewModel.wallpaperBackdropBitmap.collectAsState()
    val opticalBackdrop by viewModel.opticalBackdropBitmap.collectAsState()
    val previewBackdrop by viewModel.previewBackdropBitmap.collectAsState()
    val blurredBackdrop by viewModel.blurredBackdropBitmap.collectAsState()
    val iconPacks by viewModel.iconPacks.collectAsState()
    val weather by viewModel.weather.collectAsState()
    val mediaState by viewModel.mediaState.collectAsState()
    val torchEnabled by viewModel.torchEnabled.collectAsState()
    val torchAvailable by viewModel.torchAvailable.collectAsState()
    val deviceSnapshot by viewModel.deviceSnapshot.collectAsState()
    val isDefaultHome by viewModel.isDefaultHome.collectAsState()
    val aiMessages by viewModel.aiMessages.collectAsState()
    val aiIsThinking by viewModel.aiIsThinking.collectAsState()

    val homeTrigger by homeIntentTick.collectAsState()
    val prefsTrigger by openPreferencesTick.collectAsState()
    val resumeTrigger by resumeTick.collectAsState()

    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }.coerceAtLeast(800f)
    val screenWidthPx = with(density) { config.screenWidthDp.dp.toPx() }.coerceAtLeast(400f)
    val dragThresholdPx = with(density) { 10.dp.toPx() }
    val hitSlopPx = with(density) { 16.dp.toPx() }
    val floatingHalfSizePx = with(density) { (56.dp * settings.iconScale * 1.18f).toPx() * 0.5f }
    val floatingLiftPx = with(density) { 26.dp.toPx() }

    val drawerAnim = remember { Animatable(0f) }
    var focusSearchOnOpen by remember { mutableStateOf(false) }

    // Interruptible 120Hz GPU-only App Launch & Return Spring Animations (zero recompositions)
    val homeScaleAnim = remember { Animatable(1f) }
    val homeAlphaAnim = remember { Animatable(1f) }
    val wallpaperZoomAnim = remember { Animatable(1f) }
    var launchPivot by remember { mutableStateOf(TransformOrigin.Center) }

    var activeSettingsPage by remember { mutableStateOf<SettingsPage?>(null) }
    var showAiAssistant by remember { mutableStateOf(false) }
    var aiIsListening by remember { mutableStateOf(false) }
    var aiVoicePartial by remember { mutableStateOf("") }
    var aiVoiceRms by remember { mutableFloatStateOf(0f) }
    var aiVoiceHint by remember { mutableStateOf<String?>(null) }
    var aiVoiceSessionId by remember { mutableIntStateOf(0) }
    var aiDispatchedVoiceSessionId by remember { mutableIntStateOf(-1) }
    var aiVoiceCancelled by remember { mutableStateOf(false) }
    var aiExitConfirmArmed by remember { mutableStateOf(false) }
    var aiLastPromptFromVoice by remember { mutableStateOf(false) }
    var showHomeOptions by remember { mutableStateOf(false) }
    var showAddWidgetSheet by remember { mutableStateOf(false) }
    var currentHomePage by remember { mutableIntStateOf(0) }
    var goToHomePageTick by remember { mutableIntStateOf(0) }
    var pagerScrollPosition by remember { mutableFloatStateOf(0f) }

    var activeFolderId by remember { mutableStateOf<String?>(null) }
    var addAppToFolderId by remember { mutableStateOf<String?>(null) }
    var resizingItemId by remember { mutableStateOf<String?>(null) }

    var dragSession by remember { mutableStateOf<DragSession?>(null) }
    var rootWindowTopLeft by remember { mutableStateOf(Offset.Zero) }
    var gridBounds by remember { mutableStateOf<Rect?>(null) }
    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    var folderCardBounds by remember { mutableStateOf<Rect?>(null) }
    var topRemoveBounds by remember { mutableStateOf<Rect?>(null) }
    var topInfoBounds by remember { mutableStateOf<Rect?>(null) }
    var topUninstallBounds by remember { mutableStateOf<Rect?>(null) }

    var contextTargetApp by remember { mutableStateOf<AppContextRequest?>(null) }
    var contextTargetPinnedShortcut by remember { mutableStateOf<HomeItem.PinnedShortcut?>(null) }
    var contextTargetFolder by remember { mutableStateOf<Pair<HomeItem.FolderItem, Int?>?>(null) }
    var contextTargetWidget by remember { mutableStateOf<HomeItem?>(null) }
    var customizeTargetApp by remember { mutableStateOf<AppInfo?>(null) }
    val wallpaperPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.refreshPaletteAndWallpaper(forceWallpaperReload = true)
        }
    }

    LaunchedEffect(Unit) {
        val perm = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED &&
            settings.customWallpaperPath == null
        ) {
            val prefs = context.getSharedPreferences("her_runtime", android.content.Context.MODE_PRIVATE)
            if (!prefs.getBoolean("asked_wallpaper_perm", false)) {
                prefs.edit().putBoolean("asked_wallpaper_perm", true).apply()
                runCatching { wallpaperPermLauncher.launch(perm) }
            }
        }
    }

    var pendingSystemWidget by remember { mutableStateOf<PendingSystemWidget?>(null) }

    val hiddenDrawerApps = remember(allApps, settings.hiddenAppKeys) {
        allApps.filter { it.key in settings.hiddenAppKeys }
    }

    val activeFolder = remember(layout.items, layout.dockFolders, activeFolderId) {
        if (activeFolderId == null) null
        else (layout.items.firstOrNull { it.id == activeFolderId } as? HomeItem.FolderItem)
            ?: layout.dockFolders[LauncherLayout.dockFolderKey(activeFolderId!!)]
    }

    // System widget bind & configure launchers
    val widgetConfigureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = pendingSystemWidget
        pendingSystemWidget = null
        if (pending != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                viewModel.addSystemWidget(
                    appWidgetId = pending.appWidgetId,
                    providerClass = pending.entry.info.provider.flattenToShortString(),
                    spanX = pending.entry.spanX,
                    spanY = pending.entry.spanY,
                    targetPage = currentHomePage
                )
            } else {
                viewModel.systemWidgetController.deleteWidgetId(pending.appWidgetId)
            }
        }
    }

    fun finalizeOrConfigureWidget(appWidgetId: Int, entry: SystemWidgetProviderEntry) {
        val configureComponent = entry.info.configure
        if (configureComponent != null) {
            pendingSystemWidget = PendingSystemWidget(appWidgetId, entry)
            val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = configureComponent
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            runCatching { widgetConfigureLauncher.launch(cfgIntent) }.onFailure {
                pendingSystemWidget = null
                viewModel.addSystemWidget(
                    appWidgetId = appWidgetId,
                    providerClass = entry.info.provider.flattenToShortString(),
                    spanX = entry.spanX,
                    spanY = entry.spanY,
                    targetPage = currentHomePage
                )
            }
        } else {
            viewModel.addSystemWidget(
                appWidgetId = appWidgetId,
                providerClass = entry.info.provider.flattenToShortString(),
                spanX = entry.spanX,
                spanY = entry.spanY,
                targetPage = currentHomePage
            )
        }
    }

    val widgetBindLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = pendingSystemWidget
        pendingSystemWidget = null
        if (pending != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                finalizeOrConfigureWidget(pending.appWidgetId, pending.entry)
            } else {
                viewModel.systemWidgetController.deleteWidgetId(pending.appWidgetId)
            }
        }
    }

    fun requestAddSystemWidget(entry: SystemWidgetProviderEntry) {
        val id = viewModel.systemWidgetController.allocateWidgetId()
        if (viewModel.systemWidgetController.bindIfAllowed(id, entry.info)) {
            finalizeOrConfigureWidget(id, entry)
        } else {
            pendingSystemWidget = PendingSystemWidget(id, entry)
            val bindIntent = viewModel.systemWidgetController.buildBindIntent(id, entry.info)
            runCatching { widgetBindLauncher.launch(bindIntent) }.onFailure {
                pendingSystemWidget = null
                viewModel.systemWidgetController.deleteWidgetId(id)
            }
        }
    }

    // Interruptible 120Hz launch helper (launches immediately, animates Home in parallel)
    fun launchAppSmooth(app: AppInfo, hostView: View?, rect: android.graphics.Rect?) {
        if (rect != null && screenWidthPx > 0f && screenHeightPx > 0f) {
            launchPivot = TransformOrigin(
                pivotFractionX = (rect.centerX() / screenWidthPx).coerceIn(0.15f, 0.85f),
                pivotFractionY = (rect.centerY() / screenHeightPx).coerceIn(0.15f, 0.85f)
            )
        } else {
            launchPivot = TransformOrigin.Center
        }
        viewModel.launchApp(app, hostView, rect)

        val animStyle = settings.appAnimationStyle
        if (animStyle != AppAnimationStyle.OFF) {
            val speed = settings.animationSpeed
            val targetScale = when (animStyle) {
                AppAnimationStyle.PIXEL_SPRING -> 0.93f
                AppAnimationStyle.FLUID_ZOOM -> 0.86f
                AppAnimationStyle.SNAPPY -> 0.96f
                AppAnimationStyle.OFF -> 1f
            }
            scope.launch {
                homeScaleAnim.animateTo(
                    targetScale,
                    spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium * speed)
                )
            }
            scope.launch {
                homeAlphaAnim.animateTo(
                    0.82f,
                    spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium * speed)
                )
            }
            if (settings.wallpaperZoomOnLaunch) {
                scope.launch {
                    wallpaperZoomAnim.animateTo(
                        1.06f,
                        spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow * speed)
                    )
                }
            }
        }
    }

    // Silky 120Hz return spring whenever coming back to Home from any app (always interruptible)
    LaunchedEffect(resumeTrigger) {
        if (resumeTrigger > 0) {
            viewModel.refreshDeviceSnapshot()
            viewModel.mediaControllerManager.refreshSessions()
            val animStyle = settings.appAnimationStyle
            val speed = settings.animationSpeed
            if (animStyle == AppAnimationStyle.OFF) {
                homeScaleAnim.snapTo(1f)
                homeAlphaAnim.snapTo(1f)
                wallpaperZoomAnim.snapTo(1f)
            } else {
                val startScale = when (animStyle) {
                    AppAnimationStyle.PIXEL_SPRING -> 1.07f
                    AppAnimationStyle.FLUID_ZOOM -> 1.13f
                    AppAnimationStyle.SNAPPY -> 1.035f
                    AppAnimationStyle.OFF -> 1f
                }
                val damping = when (animStyle) {
                    AppAnimationStyle.FLUID_ZOOM -> 0.72f
                    AppAnimationStyle.SNAPPY -> 0.86f
                    else -> 0.76f
                }
                val stiffness = when (animStyle) {
                    AppAnimationStyle.SNAPPY -> Spring.StiffnessMedium * speed
                    else -> Spring.StiffnessMediumLow * speed
                }
                homeScaleAnim.snapTo(startScale)
                homeAlphaAnim.snapTo(0.86f)
                launch {
                    homeScaleAnim.animateTo(1f, spring(dampingRatio = damping, stiffness = stiffness))
                }
                launch {
                    homeAlphaAnim.animateTo(1f, spring(dampingRatio = 0.88f, stiffness = stiffness * 1.2f))
                }
                if (settings.wallpaperZoomOnLaunch) {
                    wallpaperZoomAnim.snapTo(1.055f)
                    launch {
                        wallpaperZoomAnim.animateTo(1f, spring(dampingRatio = 0.80f, stiffness = stiffness))
                    }
                } else {
                    wallpaperZoomAnim.snapTo(1f)
                }
            }
        }
    }

    LaunchedEffect(showAddWidgetSheet) {
        if (showAddWidgetSheet) {
            viewModel.refreshSystemWidgets()
        }
    }

    val isDragging = dragSession?.hasEnteredDrag == true
    val isDraggingFromFolderOutside = isDragging &&
        dragSession?.source is DragSource.Folder &&
        (folderCardBounds == null || folderCardBounds?.contains(dragSession!!.pointerRootOffset) != true)

    val latestDragSession = rememberUpdatedState(dragSession)
    val latestRootTopLeft = rememberUpdatedState(rootWindowTopLeft)
    val latestGridBounds = rememberUpdatedState(gridBounds)
    val latestDockBounds = rememberUpdatedState(dockBounds)
    val latestTopRemoveBounds = rememberUpdatedState(topRemoveBounds)
    val latestTopInfoBounds = rememberUpdatedState(topInfoBounds)
    val latestTopUninstallBounds = rememberUpdatedState(topUninstallBounds)
    val latestFolderCardBounds = rememberUpdatedState(folderCardBounds)
    val latestLayout = rememberUpdatedState(layout)
    val latestSettings = rememberUpdatedState(settings)
    val latestCurrentHomePage = rememberUpdatedState(currentHomePage)

    fun resolveCurrentDropTarget(session: DragSession?): DropTarget? {
        if (session == null || !session.hasEnteredDrag) return null
        val curFolderBounds = latestFolderCardBounds.value
        val fromFolderOutside = session.source is DragSource.Folder &&
            (curFolderBounds == null || !curFolderBounds.contains(session.pointerRootOffset))
        if (session.source is DragSource.Folder && !fromFolderOutside) return null
        val curLayout = latestLayout.value
        return computeDropTarget(
            session = session,
            gridBounds = latestGridBounds.value,
            dockBounds = latestDockBounds.value,
            topRemoveBounds = latestTopRemoveBounds.value,
            topInfoBounds = latestTopInfoBounds.value,
            topUninstallBounds = latestTopUninstallBounds.value,
            layout = curLayout,
            dockCount = curLayout.dockKeys.size,
            settings = latestSettings.value,
            currentPage = latestCurrentHomePage.value,
            hitSlopPx = hitSlopPx
        )
    }

    val activeDropTarget = remember(
        dragSession,
        isDraggingFromFolderOutside,
        gridBounds,
        dockBounds,
        topRemoveBounds,
        topInfoBounds,
        topUninstallBounds,
        layout,
        settings,
        currentHomePage
    ) {
        if (dragSession?.source is DragSource.Folder && !isDraggingFromFolderOutside) {
            null
        } else {
            computeDropTarget(
                session = dragSession,
                gridBounds = gridBounds,
                dockBounds = dockBounds,
                topRemoveBounds = topRemoveBounds,
                topInfoBounds = topInfoBounds,
                topUninstallBounds = topUninstallBounds,
                layout = layout,
                dockCount = layout.dockKeys.size,
                settings = settings,
                currentPage = currentHomePage,
                hitSlopPx = hitSlopPx
            )
        }
    }

    val onDragPointerRoot: (Offset) -> Unit = { nextPointer ->
        val cur = latestDragSession.value
        if (cur != null) {
            val isHomeLockedMove = isMoveBlockedByLayoutLock(cur.source, latestSettings.value.lockHomeLayout)
            val stepDist = hypot(nextPointer.x - cur.pointerRootOffset.x, nextPointer.y - cur.pointerRootOffset.y)
            val straightDist = hypot(nextPointer.x - cur.startRootOffset.x, nextPointer.y - cur.startRootOffset.y)
            val nextDist = maxOf(cur.totalDragDistancePx + stepDist, straightDist)
            dragSession = cur.copy(
                pointerRootOffset = nextPointer,
                totalDragDistancePx = nextDist,
                hasEnteredDrag = if (isHomeLockedMove) false else (cur.hasEnteredDrag || nextDist >= dragThresholdPx)
            )
        }
    }

    // Position updates flow through the non-scrolling Root window tracker so page scrolls never corrupt coordinates.
    val onDragDelta: (Offset) -> Unit = { _ -> }

    val onDragCancel: () -> Unit = {
        val cur = latestDragSession.value
        // Ignore child disposal cancellations (e.g. off-screen HorizontalPager page recycling) while dragging.
        if (cur != null && !cur.hasEnteredDrag) {
            dragSession = null
        }
    }

    val onDragEnd: () -> Unit = {
        val session = latestDragSession.value
        dragSession = null

        if (session != null) {
            val dropTarget = resolveCurrentDropTarget(session)
            val curSettings = latestSettings.value
            if (!session.hasEnteredDrag) {
                if (isMoveBlockedByLayoutLock(session.source, curSettings.lockHomeLayout) &&
                    session.totalDragDistancePx >= dragThresholdPx * 2f
                ) {
                    Toast.makeText(
                        context,
                        "Рабочий стол заблокирован в настройках",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    when (val src = session.source) {
                        is DragSource.Home -> when (val item = src.item) {
                            is HomeItem.AppShortcut -> {
                                appMap[item.componentKey]?.let { app ->
                                    contextTargetApp = AppContextRequest(app, item, null, null)
                                }
                            }
                            is HomeItem.PinnedShortcut -> contextTargetPinnedShortcut = item
                            is HomeItem.FolderItem -> contextTargetFolder = item to null
                            is HomeItem.BuiltInWidget,
                            is HomeItem.SystemWidget -> contextTargetWidget = item
                        }
                        is DragSource.Dock -> {
                            contextTargetApp = AppContextRequest(src.app, null, src.index, null)
                        }
                        is DragSource.DockFolder -> {
                            contextTargetFolder = src.folder to src.index
                        }
                        is DragSource.Drawer -> {
                            contextTargetApp = AppContextRequest(src.app, null, null, null)
                        }
                        is DragSource.Folder -> {
                            contextTargetApp = AppContextRequest(src.app, null, null, src.folderId)
                        }
                    }
                }
            } else {
                val draggedApp = session.app
                when (dropTarget) {
                    is DropTarget.TopRemove -> {
                        when (val src = session.source) {
                            is DragSource.Home -> viewModel.removeHomeItem(src.item.id)
                            is DragSource.Dock -> viewModel.removeFromDockAt(src.index)
                            is DragSource.DockFolder -> viewModel.removeFromDockAt(src.index)
                            is DragSource.Folder -> {
                                viewModel.removeAppFromFolder(src.folderId, src.app.key)
                                activeFolderId = null
                            }
                            is DragSource.Drawer -> Unit
                        }
                    }
                    is DropTarget.TopAppInfo -> draggedApp?.let { viewModel.openAppInfo(it) }
                    is DropTarget.TopUninstall -> draggedApp?.let { viewModel.requestUninstall(it) }
                    is DropTarget.DockSlot -> {
                        when (val src = session.source) {
                            is DragSource.Home -> {
                                when (val item = src.item) {
                                    is HomeItem.FolderItem -> {
                                        viewModel.dropFolderInDock(item, dropTarget.index, fromHomeItemId = item.id)
                                    }
                                    else -> draggedApp?.let { app ->
                                        viewModel.dropAppInDock(app.key, dropTarget.index, fromHomeItemId = item.id)
                                    }
                                }
                            }
                            is DragSource.Dock -> {
                                viewModel.dropAppInDock(src.app.key, dropTarget.index, fromDockIndex = src.index)
                            }
                            is DragSource.DockFolder -> {
                                viewModel.dropFolderInDock(src.folder, dropTarget.index, fromDockIndex = src.index)
                            }
                            is DragSource.Folder -> {
                                viewModel.dropAppInDock(src.app.key, dropTarget.index, fromFolderId = src.folderId)
                                activeFolderId = null
                            }
                            is DragSource.Drawer -> {
                                viewModel.dropAppInDock(src.app.key, dropTarget.index)
                                scope.launch {
                                    focusSearchOnOpen = false
                                    drawerAnim.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                        }
                    }
                    is DropTarget.HomeCell,
                    is DropTarget.MergeIntoFolder,
                    is DropTarget.AddToFolder -> {
                        val (page, row, col) = when (dropTarget) {
                            is DropTarget.HomeCell -> Triple(dropTarget.page, dropTarget.row, dropTarget.col)
                            is DropTarget.MergeIntoFolder -> Triple(dropTarget.page, dropTarget.row, dropTarget.col)
                            is DropTarget.AddToFolder -> Triple(dropTarget.page, dropTarget.row, dropTarget.col)
                            else -> Triple(currentHomePage, 0, 0)
                        }
                        val mergeTargetId = (dropTarget as? DropTarget.MergeIntoFolder)?.targetItemId
                        val addToFolderId = (dropTarget as? DropTarget.AddToFolder)?.folderId

                        when (val src = session.source) {
                            is DragSource.Home -> viewModel.moveHomeItem(src.item.id, page, row, col)
                            is DragSource.Dock -> viewModel.dropDockAppOnHome(
                                dockIndex = src.index,
                                page = page,
                                row = row,
                                col = col,
                                mergeTargetId = mergeTargetId,
                                addToFolderId = addToFolderId
                            )
                            is DragSource.DockFolder -> viewModel.dropDockFolderOnHome(src.index, page, row, col)
                            is DragSource.Folder -> {
                                viewModel.dropFolderAppOnHome(
                                    folderId = src.folderId,
                                    appKey = src.app.key,
                                    page = page,
                                    row = row,
                                    col = col,
                                    mergeTargetId = mergeTargetId,
                                    addToFolderId = addToFolderId
                                )
                                activeFolderId = null
                            }
                            is DragSource.Drawer -> {
                                viewModel.dropDrawerAppOnHome(
                                    appKey = src.app.key,
                                    page = page,
                                    row = row,
                                    col = col,
                                    mergeTargetId = mergeTargetId,
                                    addToFolderId = addToFolderId
                                )
                                scope.launch {
                                    focusSearchOnOpen = false
                                    drawerAnim.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                        }
                    }
                    null -> Unit
                }
            }
        }
    }

    LaunchedEffect(homeTrigger) {
        if (homeTrigger > 0) {
            activeSettingsPage = null
            showAiAssistant = false
            aiIsListening = false
            showHomeOptions = false
            showAddWidgetSheet = false
            activeFolderId = null
            addAppToFolderId = null
            resizingItemId = null
            dragSession = null
            contextTargetApp = null
            contextTargetPinnedShortcut = null
            contextTargetFolder = null
            contextTargetWidget = null
            customizeTargetApp = null
            focusSearchOnOpen = false
            goToHomePageTick++
            drawerAnim.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium))
        }
    }

    LaunchedEffect(prefsTrigger) {
        if (prefsTrigger > 0) {
            showAiAssistant = false
            activeSettingsPage = SettingsPage.MAIN
        }
    }

    val voiceEngine = remember(context) { HerVoiceEngine(context) }
    val voiceState by voiceEngine.state.collectAsState()

    DisposableEffect(voiceEngine) {
        onDispose {
            voiceEngine.shutdown()
        }
    }

    LaunchedEffect(voiceState.errorText) {
        val err = voiceState.errorText
        if (!err.isNullOrBlank()) {
            aiVoiceHint = err
            delay(3000)
            if (aiVoiceHint == err) aiVoiceHint = null
            voiceEngine.clearError()
        }
    }

    fun speakAiText(msgId: String, text: String) {
        if (text.isBlank()) return
        voiceEngine.speak(
            messageId = msgId,
            rawText = text,
            style = settings.aiVoiceStyle,
            speed = settings.aiVoiceSpeed
        )
    }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        } else null
    }

    fun handleAiActionReply(reply: com.herlauncher.app.data.AiParsedReply, matchedApp: AppInfo?) {
        val shouldAutoSpeak = !reply.isError && reply.reply.isNotBlank() && when (settings.aiVoiceReplyMode) {
            AiVoiceReplyMode.ALWAYS -> true
            AiVoiceReplyMode.VOICE_ONLY -> aiLastPromptFromVoice
            AiVoiceReplyMode.MANUAL -> false
        }
        if (shouldAutoSpeak) {
            val lastId = viewModel.aiMessages.value.lastOrNull()?.id ?: UUID.randomUUID().toString()
            speakAiText(msgId = lastId, text = reply.reply)
        }
        if (matchedApp != null) {
            scope.launch {
                delay(320)
                aiExitConfirmArmed = false
                showAiAssistant = false
                launchAppSmooth(matchedApp, view, null)
            }
        } else if (reply.action == AiActionType.OPEN_SETTINGS) {
            aiExitConfirmArmed = false
            showAiAssistant = false
            activeSettingsPage = SettingsPage.MAIN
        } else if (reply.action == AiActionType.OPEN_STYLE) {
            aiExitConfirmArmed = false
            showAiAssistant = false
            activeSettingsPage = SettingsPage.WALLPAPER_STYLE
        } else if (reply.action == AiActionType.SET_TIMER) {
            val intent = if (reply.timerSeconds > 0) {
                Intent(AlarmClock.ACTION_SET_TIMER)
                    .putExtra(AlarmClock.EXTRA_LENGTH, reply.timerSeconds)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            } else {
                Intent(AlarmClock.ACTION_SHOW_TIMERS)
            }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }.onFailure {
                runCatching {
                    context.startActivity(
                        Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        } else if (reply.action == AiActionType.SET_ALARM) {
            val intent = if (reply.alarmHour in 0..23 && reply.alarmMinute in 0..59) {
                Intent(AlarmClock.ACTION_SET_ALARM)
                    .putExtra(AlarmClock.EXTRA_HOUR, reply.alarmHour)
                    .putExtra(AlarmClock.EXTRA_MINUTES, reply.alarmMinute)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            } else {
                Intent(AlarmClock.ACTION_SHOW_ALARMS)
            }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        } else if (reply.action == AiActionType.WEB_SEARCH && reply.searchQuery.isNotBlank()) {
            val q = android.net.Uri.encode(reply.searchQuery)
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=$q"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }

    fun dispatchAiPrompt(promptText: String, fromVoice: Boolean = false) {
        val clean = promptText.trim()
        if (clean.isEmpty()) return
        aiLastPromptFromVoice = fromVoice
        voiceEngine.stop()
        aiVoiceHint = null
        viewModel.sendAiMessage(clean, ::handleAiActionReply)
    }

    fun showVoiceHintBriefly(msg: String) {
        aiVoiceHint = msg
        scope.launch {
            delay(3000)
            if (aiVoiceHint == msg) aiVoiceHint = null
        }
    }

    fun forceCloseAiOverlay() {
        aiExitConfirmArmed = false
        aiVoiceCancelled = true
        aiIsListening = false
        aiVoicePartial = ""
        aiVoiceRms = 0f
        aiVoiceHint = null
        runCatching { speechRecognizer?.cancel() }
        voiceEngine.stop()
        viewModel.cancelAiRequest()
        showAiAssistant = false
    }

    fun requestCloseAiOverlay() {
        if (aiIsListening) {
            aiVoiceCancelled = true
            aiIsListening = false
            aiVoicePartial = ""
            aiVoiceRms = 0f
            runCatching { speechRecognizer?.cancel() }
            return
        }
        if (aiExitConfirmArmed) {
            forceCloseAiOverlay()
        } else {
            aiExitConfirmArmed = true
            scope.launch {
                delay(2200)
                aiExitConfirmArmed = false
            }
        }
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (!aiVoiceCancelled) {
                    aiIsListening = true
                    aiVoiceHint = null
                }
            }
            override fun onBeginningOfSpeech() {
                aiVoiceHint = null
            }
            override fun onRmsChanged(rmsdB: Float) {
                if (aiIsListening) {
                    aiVoiceRms = ((rmsdB + 2f) / 10f).coerceIn(0f, 1f)
                }
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                aiVoiceRms = 0f
                if (aiIsListening && !aiVoiceCancelled) {
                    aiVoiceHint = "Распознаю..."
                }
            }
            override fun onError(error: Int) {
                val session = aiVoiceSessionId
                val wasCancelled = aiVoiceCancelled
                val spoken = aiVoicePartial.trim()
                aiIsListening = false
                aiVoiceRms = 0f
                aiVoicePartial = ""
                if (wasCancelled || aiDispatchedVoiceSessionId == session) {
                    aiVoiceHint = null
                    return
                }
                if (spoken.isNotEmpty() && error != SpeechRecognizer.ERROR_CLIENT) {
                    aiDispatchedVoiceSessionId = session
                    aiVoiceHint = null
                    dispatchAiPrompt(spoken, fromVoice = true)
                    return
                }
                val errText = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "Не расслышал — нажмите микрофон и скажите чуть громче"
                    SpeechRecognizer.ERROR_AUDIO ->
                        "Микрофон занят или недоступен"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Нет сети для распознавания речи"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Нужно разрешение на микрофон"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                        "Микрофон перезапускается — нажмите ещё раз"
                    else -> null
                }
                if (errText != null) showVoiceHintBriefly(errText) else aiVoiceHint = null
            }
            override fun onResults(results: Bundle?) {
                val session = aiVoiceSessionId
                val wasCancelled = aiVoiceCancelled
                val partialFallback = aiVoicePartial.trim()
                aiIsListening = false
                aiVoiceRms = 0f
                aiVoicePartial = ""
                aiVoiceHint = null
                if (wasCancelled || aiDispatchedVoiceSessionId == session) return
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty().ifEmpty { partialFallback }
                if (spoken.isNotEmpty()) {
                    aiDispatchedVoiceSessionId = session
                    dispatchAiPrompt(spoken, fromVoice = true)
                } else {
                    showVoiceHintBriefly("Не расслышал — попробуйте ещё раз")
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                if (aiVoiceCancelled || !aiIsListening) return
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull { !it.isNullOrBlank() }
                if (!partial.isNullOrBlank()) {
                    aiVoicePartial = partial.trim()
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            runCatching { speechRecognizer?.destroy() }
        }
    }

    fun startSpeechListening() {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            showVoiceHintBriefly("Голосовой ввод недоступен на устройстве — напишите текст")
            return
        }
        voiceEngine.stop()
        runCatching { recognizer.cancel() }
        aiVoiceSessionId++
        aiVoiceCancelled = false
        aiVoicePartial = ""
        aiVoiceRms = 0f
        aiVoiceHint = null
        aiIsListening = true
        val listenIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
        }
        runCatching { recognizer.startListening(listenIntent) }.onFailure {
            aiIsListening = false
            showVoiceHintBriefly("Не удалось запустить микрофон")
        }
    }

    fun cancelSpeechListening() {
        aiVoiceCancelled = true
        aiIsListening = false
        aiVoicePartial = ""
        aiVoiceRms = 0f
        aiVoiceHint = null
        runCatching { speechRecognizer?.cancel() }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSpeechListening()
        } else {
            aiIsListening = false
            showVoiceHintBriefly("Разрешите микрофон или напишите запрос текстом")
        }
    }

    fun toggleSpeechListening() {
        if (aiIsListening) {
            val session = aiVoiceSessionId
            val spokenSoFar = aiVoicePartial.trim()
            aiIsListening = false
            aiVoiceRms = 0f
            aiVoicePartial = ""
            if (spokenSoFar.isNotEmpty() && aiDispatchedVoiceSessionId != session) {
                aiDispatchedVoiceSessionId = session
                aiVoiceCancelled = true
                runCatching { speechRecognizer?.cancel() }
                aiVoiceHint = null
                dispatchAiPrompt(spokenSoFar, fromVoice = true)
            } else {
                aiVoiceHint = "Распознаю..."
                runCatching { speechRecognizer?.stopListening() }
            }
        } else {
            val hasAudio = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasAudio) {
                startSpeechListening()
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    fun openAiOverlay(startListening: Boolean, initialPrompt: String? = null) {
        if (!settings.aiEnabled) {
            activeSettingsPage = SettingsPage.AI_ASSISTANT
            return
        }
        showAiAssistant = true
        viewModel.refreshAiTrialStatus()
        if (!initialPrompt.isNullOrBlank()) {
            dispatchAiPrompt(initialPrompt, fromVoice = false)
        } else if (startListening) {
            toggleSpeechListening()
        }
    }

    HerLauncherTheme(settings = settings, effectiveSeedArgb = effectiveSeedArgb) { scheme, isDark ->
        LaunchedEffect(
            allApps.size,
            settings.iconShape,
            settings.iconThemeMode,
            settings.activeIconPackPackage,
            effectiveSeedArgb,
            isDark
        ) {
            if (allApps.isNotEmpty()) {
                viewModel.prewarmAppIcons(scheme, isDark)
            }
        }

        val isDraggingFromDrawer = isDragging && dragSession?.source is DragSource.Drawer
        val isDrawerOpen by remember { derivedStateOf { drawerAnim.value > 0.5f && !isDraggingFromDrawer } }
        val isDrawerVisible by remember { derivedStateOf { drawerAnim.value > 0.01f || dragSession?.source is DragSource.Drawer } }
        val isDrawerFullyOpen by remember { derivedStateOf { drawerAnim.value > 0.96f } }
        val isHomeVisible by remember { derivedStateOf { drawerAnim.value < 0.985f || dragSession != null } }
        val isDrawerPartiallyActive by remember { derivedStateOf { drawerAnim.value > 0.05f } }
        val isOpaqueSurfaceOpen = activeSettingsPage != null || isDrawerOpen

        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            val lightIcons = if (isOpaqueSurfaceOpen) !isDark else false
            controller.isAppearanceLightStatusBars = lightIcons
            controller.isAppearanceLightNavigationBars = lightIcons
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (settings.hideStatusBar && !isOpaqueSurfaceOpen) {
                controller.hide(WindowInsetsCompat.Type.statusBars())
            } else {
                controller.show(WindowInsetsCompat.Type.statusBars())
            }
        }

        BackHandler(
            enabled = customizeTargetApp != null ||
                contextTargetWidget != null ||
                contextTargetPinnedShortcut != null ||
                contextTargetFolder != null ||
                contextTargetApp != null ||
                addAppToFolderId != null ||
                resizingItemId != null ||
                activeFolder != null ||
                showAddWidgetSheet ||
                showHomeOptions ||
                dragSession != null ||
                activeSettingsPage != null ||
                showAiAssistant ||
                isDrawerPartiallyActive
        ) {
            when {
                customizeTargetApp != null -> customizeTargetApp = null
                contextTargetWidget != null -> contextTargetWidget = null
                contextTargetPinnedShortcut != null -> contextTargetPinnedShortcut = null
                contextTargetFolder != null -> contextTargetFolder = null
                contextTargetApp != null -> contextTargetApp = null
                addAppToFolderId != null -> addAppToFolderId = null
                resizingItemId != null -> resizingItemId = null
                activeFolder != null -> activeFolderId = null
                showAddWidgetSheet -> showAddWidgetSheet = false
                showHomeOptions -> showHomeOptions = false
                dragSession != null -> dragSession = null
                activeSettingsPage != null -> activeSettingsPage = null
                showAiAssistant -> requestCloseAiOverlay()
                isDrawerPartiallyActive -> scope.launch {
                    focusSearchOnOpen = false
                    drawerAnim.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                }
            }
        }

        val latestOnDragPointerRoot = rememberUpdatedState(onDragPointerRoot)
        val latestOnDragEnd = rememberUpdatedState(onDragEnd)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { rootWindowTopLeft = it.boundsInWindow().topLeft }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var endedNormally = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                val session = latestDragSession.value
                                if (!change.pressed) {
                                    if (session != null) {
                                        change.consume()
                                        latestOnDragEnd.value.invoke()
                                    }
                                    endedNormally = true
                                    break
                                }
                                if (session != null) {
                                    val nextRoot = latestRootTopLeft.value + change.position
                                    if (nextRoot != session.pointerRootOffset) {
                                        latestOnDragPointerRoot.value.invoke(nextRoot)
                                    }
                                }
                            }
                        } finally {
                            if (!endedNormally && latestDragSession.value != null) {
                                dragSession = null
                            }
                        }
                    }
                }
        ) {
            if (isHomeVisible) {
                if (!settings.debugCheckerboard && opticalBackdrop != null) {
                    Image(
                        bitmap = opticalBackdrop!!,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val minPage = if (settings.enableSmartFeedPage) -1f else 0f
                                val maxPage = (layout.pageCount - 1).coerceAtLeast(0).toFloat()
                                val centerPage = (minPage + maxPage) * 0.5f
                                val halfSpan = ((maxPage - minPage) * 0.5f).coerceAtLeast(1f)
                                val normalizedParallax = ((pagerScrollPosition - centerPage) / halfSpan).coerceIn(-1f, 1f)
                                val pStrength = settings.wallpaperParallax.coerceIn(0f, 1f)
                                val wz = wallpaperZoomAnim.value * (1f + 0.09f * pStrength)
                                scaleX = wz
                                scaleY = wz
                                translationX = -normalizedParallax * screenWidthPx * 0.042f * pStrength
                            }
                    )
                }

                // Subtle contrast vignette + optional dark-theme wallpaper dim
                val darkDimAlpha = if (isDark && settings.dimWallpaperInDark) 0.24f else 0f
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.16f + darkDimAlpha),
                                    Color.Black.copy(alpha = darkDimAlpha * 0.85f),
                                    Color.Black.copy(alpha = 0.14f + darkDimAlpha)
                                )
                            )
                        )
                )

                HomeScreen(
                    layout = layout,
                    appMap = appMap,
                    notificationBadges = notificationBadges,
                    systemWidgetController = viewModel.systemWidgetController,
                    settings = settings,
                    isDark = isDark,
                    weather = weather,
                    mediaState = mediaState,
                    torchEnabled = torchEnabled,
                    torchAvailable = torchAvailable,
                    deviceSnapshot = deviceSnapshot,
                    blurredBackdrop = blurredBackdrop,
                    iconEngine = viewModel.iconEngine,
                    dragSession = dragSession,
                    activeDropTarget = activeDropTarget,
                    resizingItemId = resizingItemId,
                    goToHomePageTick = goToHomePageTick,
                    onResizeWidget = viewModel::resizeWidget,
                    onFinishResize = { resizingItemId = null },
                    onRegisterGridBounds = { gridBounds = it },
                    onRegisterDockBounds = { dockBounds = it },
                    onRegisterTopBarBounds = { remove, info, uninstall ->
                        topRemoveBounds = remove
                        topInfoBounds = info
                        topUninstallBounds = uninstall
                    },
                    onDragStartHomeItem = { item, app, startOffset ->
                        dragSession = DragSession(
                            source = DragSource.Home(item),
                            app = app,
                            homeItem = item,
                            pointerRootOffset = startOffset,
                            startRootOffset = startOffset
                        )
                    },
                    onDragStartDockApp = { idx, app, startOffset ->
                        dragSession = DragSession(
                            source = DragSource.Dock(idx, app),
                            app = app,
                            homeItem = null,
                            pointerRootOffset = startOffset,
                            startRootOffset = startOffset
                        )
                    },
                    onDragStartDockFolder = { idx, folder, startOffset ->
                        dragSession = DragSession(
                            source = DragSource.DockFolder(idx, folder),
                            app = null,
                            homeItem = folder,
                            pointerRootOffset = startOffset,
                            startRootOffset = startOffset
                        )
                    },
                    onDragDelta = onDragDelta,
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel,
                    getDisplayLabel = viewModel::getDisplayLabel,
                    onLaunchApp = ::launchAppSmooth,
                    onLaunchPinnedShortcut = { shortcut, bounds ->
                        viewModel.launchPinnedShortcut(shortcut, bounds)
                    },
                    onSwipeUpApp = { app ->
                        val targetKey = settings.customSwipeUpByKey[app.key]
                        val targetApp = targetKey?.let { appMap[it] }
                        if (targetApp != null) {
                            launchAppSmooth(targetApp, null, null)
                        }
                    },
                    onOpenFolder = { folder -> activeFolderId = folder.id },
                    onUpdateQuickNote = viewModel::updateQuickNote,
                    onUpdateSmartNote = viewModel::updateSmartFeedNote,
                    onToggleTorch = { viewModel.deviceToolsController.toggleTorch() },
                    onOpenInternet = { viewModel.deviceToolsController.openInternetPanel() },
                    onOpenBluetooth = { viewModel.deviceToolsController.openBluetoothSettings() },
                    onOpenVolume = { viewModel.deviceToolsController.openVolumePanel() },
                    onTogglePlayPause = { viewModel.mediaControllerManager.togglePlayPause() },
                    onSkipNext = { viewModel.mediaControllerManager.skipNext() },
                    onSkipPrev = { viewModel.mediaControllerManager.skipPrevious() },
                    onOpenPlayerApp = { viewModel.mediaControllerManager.openPlayerApp() },
                    onRefreshWeather = {
                        if (settings.weatherCity.isNotBlank()) {
                            viewModel.refreshWeather(settings.weatherCity)
                        } else {
                            activeSettingsPage = SettingsPage.HOME_GESTURES
                        }
                    },
                    onLongPressEmptySpace = {
                        if (latestDragSession.value == null) showHomeOptions = true
                    },
                    onDoubleTapEmptySpace = {
                        when (settings.doubleTapAction) {
                            DoubleTapAction.LOCK_SCREEN -> {
                                if (!viewModel.lockScreen() && !HerLockAccessibilityService.isEnabled(context)) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            }
                            DoubleTapAction.ASSISTANT -> openAiOverlay(startListening = false)
                            DoubleTapAction.SEARCH -> scope.launch {
                                focusSearchOnOpen = true
                                drawerAnim.animateTo(
                                    1f,
                                    spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                            DoubleTapAction.NOTIFICATIONS -> viewModel.expandNotificationShade()
                            DoubleTapAction.NONE -> Unit
                        }
                    },
                    onOpenSearch = {
                        scope.launch {
                            focusSearchOnOpen = true
                            drawerAnim.animateTo(
                                1f,
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    },
                    onVoiceSearch = {
                        if (settings.aiEnabled) {
                            openAiOverlay(startListening = true)
                        } else {
                            val voiceIntent = Intent(RecognizerIntent.ACTION_WEB_SEARCH)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(voiceIntent) }
                                .onFailure {
                                    scope.launch {
                                        focusSearchOnOpen = true
                                        drawerAnim.animateTo(1f)
                                    }
                                }
                        }
                    },
                    onOpenAiAssistant = { openAiOverlay(startListening = false) },
                    onOpenStyle = { activeSettingsPage = SettingsPage.WALLPAPER_STYLE },
                    onOpenSettings = { activeSettingsPage = SettingsPage.MAIN },
                    onDragDrawerDelta = { deltaY ->
                        scope.launch {
                            val next = (drawerAnim.value - deltaY / (screenHeightPx * 0.42f)).coerceIn(0f, 1f)
                            drawerAnim.snapTo(next)
                        }
                    },
                    onDragDrawerEnd = { totalDragY ->
                        scope.launch {
                            val target = when {
                                totalDragY < -90f -> 1f
                                totalDragY > 90f -> 0f
                                drawerAnim.value >= 0.38f -> 1f
                                else -> 0f
                            }
                            if (target == 0f) focusSearchOnOpen = false
                            drawerAnim.animateTo(
                                target,
                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    },
                    onSwipeDownAction = {
                        when (settings.swipeDownAction) {
                            SwipeDownAction.NOTIFICATIONS -> viewModel.expandNotificationShade()
                            SwipeDownAction.SEARCH -> scope.launch {
                                focusSearchOnOpen = true
                                drawerAnim.animateTo(
                                    1f,
                                    spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                            SwipeDownAction.ASSISTANT -> openAiOverlay(startListening = false)
                            SwipeDownAction.NONE -> Unit
                        }
                    },
                    currentPageChanged = { currentHomePage = it },
                    onScrollPositionChanged = { pagerScrollPosition = it },
                    screenWidthPx = screenWidthPx,
                    wallpaperBackdrop = opticalBackdrop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = if (isDraggingFromDrawer) 0f else drawerAnim.value
                            val drawerScale = 1f - p * 0.06f
                            val combinedScale = drawerScale * homeScaleAnim.value
                            transformOrigin = launchPivot
                            scaleX = combinedScale
                            scaleY = combinedScale
                            alpha = (1f - p) * homeAlphaAnim.value
                        }
                )
            }

            // Pixel App Drawer Overlay with Floating Liquid Glass Bar
            DrawerOverlay(
                isVisible = isDrawerVisible,
                isFullyOpen = isDrawerFullyOpen,
                hiddenForDragOut = isDraggingFromDrawer,
                drawerProgressProvider = { drawerAnim.value },
                focusSearchOnOpen = focusSearchOnOpen,
                apps = visibleDrawerApps,
                hiddenApps = hiddenDrawerApps,
                notificationBadges = notificationBadges,
                layout = layout,
                settings = settings,
                isDark = isDark,
                iconEngine = viewModel.iconEngine,
                getDisplayLabel = viewModel::getDisplayLabel,
                onLaunchApp = ::launchAppSmooth,
                onDragStartApp = { app, startOffset ->
                    dragSession = DragSession(
                        source = DragSource.Drawer(app),
                        app = app,
                        homeItem = null,
                        pointerRootOffset = startOffset,
                        startRootOffset = startOffset
                    )
                },
                onDragApp = onDragDelta,
                onDragEndApp = onDragEnd,
                onDragCancelApp = onDragCancel,
                onOpenSettings = { activeSettingsPage = SettingsPage.MAIN },
                onOpenAiAssistant = {
                    scope.launch {
                        focusSearchOnOpen = false
                        drawerAnim.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                        openAiOverlay(startListening = false)
                    }
                },
                onAskAiWithQuery = { query ->
                    scope.launch {
                        focusSearchOnOpen = false
                        drawerAnim.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                        openAiOverlay(startListening = false, initialPrompt = query)
                    }
                },
                onCloseDrawer = {
                    scope.launch {
                        focusSearchOnOpen = false
                        drawerAnim.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                    }
                },
                onDragDrawerDelta = { deltaY ->
                    scope.launch {
                        val next = (drawerAnim.value - deltaY / (screenHeightPx * 0.42f)).coerceIn(0f, 1f)
                        drawerAnim.snapTo(next)
                    }
                },
                onDragDrawerEnd = { totalDragY ->
                    scope.launch {
                        val target = if (totalDragY > 100f || drawerAnim.value < 0.65f) 0f else 1f
                        if (target == 0f) focusSearchOnOpen = false
                        drawerAnim.animateTo(
                            target,
                            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                        )
                    }
                },
                wallpaperBackdrop = opticalBackdrop,
                blurredBackdrop = blurredBackdrop
            )

            // Folder Expand Modal
            FolderModalOverlay(
                folder = activeFolder,
                hiddenDuringDrag = isDraggingFromFolderOutside,
                appMap = appMap,
                notificationBadges = notificationBadges,
                iconEngine = viewModel.iconEngine,
                settings = settings,
                isDark = isDark,
                getDisplayLabel = viewModel::getDisplayLabel,
                onCardBoundsChanged = { folderCardBounds = it },
                onDismiss = { activeFolderId = null },
                onRename = { newTitle ->
                    activeFolder?.let { viewModel.renameFolder(it.id, newTitle) }
                },
                onReorderApp = { fromIdx, toIdx ->
                    activeFolder?.let { viewModel.reorderFolderApp(it.id, fromIdx, toIdx) }
                },
                onLaunchApp = ::launchAppSmooth,
                onDragAppStart = { app, startOffset ->
                    activeFolder?.let { folder ->
                        dragSession = DragSession(
                            source = DragSource.Folder(folder.id, app),
                            app = app,
                            homeItem = null,
                            pointerRootOffset = startOffset,
                            startRootOffset = startOffset
                        )
                    }
                },
                onDragApp = onDragDelta,
                onDragAppEnd = onDragEnd,
                onDragAppCancel = onDragCancel,
                onRequestAddApp = {
                    activeFolder?.let { addAppToFolderId = it.id }
                },
                wallpaperBackdrop = opticalBackdrop,
                blurredBackdrop = blurredBackdrop
            )

            // Expanded Pixel Settings & Liquid Glass Wallpaper & Style Overlay
            AiAssistantOverlay(
                visible = showAiAssistant,
                messages = aiMessages,
                isThinking = aiIsThinking,
                isListening = aiIsListening,
                voicePartialText = aiVoicePartial,
                voiceRmsLevel = aiVoiceRms,
                voiceStatusHint = aiVoiceHint,
                exitConfirmArmed = aiExitConfirmArmed,
                voicePlayback = voiceState,
                settings = settings,
                isDark = isDark,
                iconEngine = viewModel.iconEngine,
                getDisplayLabel = viewModel::getDisplayLabel,
                onDismiss = ::requestCloseAiOverlay,
                onSendPrompt = { text -> dispatchAiPrompt(text, fromVoice = false) },
                onRegenerateLast = { viewModel.regenerateLastAiMessage(::handleAiActionReply) },
                onStopGenerating = { viewModel.cancelAiRequest() },
                onToggleListening = ::toggleSpeechListening,
                onCancelListening = ::cancelSpeechListening,
                onSpeakMessage = { msg -> speakAiText(msg.id, msg.text) },
                onLaunchAppFromMessage = { app ->
                    aiExitConfirmArmed = false
                    voiceEngine.stop()
                    showAiAssistant = false
                    launchAppSmooth(app, view, null)
                },
                onClearChat = {
                    voiceEngine.stop()
                    viewModel.clearAiChat()
                },
                onOpenAiSettings = {
                    aiExitConfirmArmed = false
                    cancelSpeechListening()
                    voiceEngine.stop()
                    showAiAssistant = false
                    activeSettingsPage = SettingsPage.AI_ASSISTANT
                },
                wallpaperBackdrop = opticalBackdrop,
                blurredBackdrop = blurredBackdrop
            )

            // Expanded Pixel Settings & Liquid Glass Wallpaper & Style Overlay
            AnimatedVisibility(
                visible = activeSettingsPage != null,
                enter = slideInVertically(
                    initialOffsetY = { it / 6 },
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut()
            ) {
                activeSettingsPage?.let { startPage ->
                    SettingsScreen(
                        initialPage = startPage,
                        settings = settings,
                        isDark = isDark,
                        isDefaultHome = isDefaultHome,
                        appVersionName = viewModel.appVersionName,
                        pageCount = layout.pageCount,
                        updateState = updateState,
                        allApps = allApps,
                        iconPacks = iconPacks,
                        wallpaperSeeds = wallpaperSeeds,
                        wallpaperBackdrop = previewBackdrop,
                        blurredBackdrop = blurredBackdrop,
                        getDisplayLabel = viewModel::getDisplayLabel,
                        onRequestDefaultHomeIntent = viewModel::openDefaultHomeSelector,
                        onRefreshDefaultHome = viewModel::refreshDefaultHomeStatus,
                        onRefreshIconPacks = viewModel::refreshIconPacks,
                        onApplyPreset = viewModel::applyStylePreset,
                        onSetThemeMode = viewModel::setThemeMode,
                        onSetDarkScheduleHours = viewModel::setDarkScheduleHours,
                        onSetPaletteSource = viewModel::setPaletteSource,
                        onSetPaletteStyle = viewModel::setPaletteStyle,
                        onSetSeedColor = viewModel::setSeedColor,
                        onSetIconShape = viewModel::setIconShape,
                        onSetIconThemeMode = viewModel::setIconThemeMode,
                        onSetIconScale = viewModel::setIconScale,
                        onSetFolderPreviewStyle = viewModel::setFolderPreviewStyle,
                        onSetActiveIconPack = viewModel::setActiveIconPack,
                        onSetGridSize = viewModel::setGridSize,
                        onSetDrawerColumns = viewModel::setDrawerColumns,
                        onSetHomeMainPage = viewModel::setHomeMainPage,
                        onSetLockHomeLayout = viewModel::setLockHomeLayout,
                        onSetShowHomeLabels = viewModel::setShowHomeLabels,
                        onSetShowDrawerLabels = viewModel::setShowDrawerLabels,
                        onSetShowAtAGlance = viewModel::setShowAtAGlance,
                        onSetHomeHeaderStyle = viewModel::setHomeHeaderStyle,
                        onSetShowWeather = viewModel::setShowWeather,
                        onSetShowMediaInHeader = viewModel::setShowMediaInHeader,
                        onSetWeatherCity = viewModel::setWeatherCity,
                        onSetEnableSmartFeedPage = viewModel::setEnableSmartFeedPage,
                        onSetSmartFeedShowMedia = viewModel::setSmartFeedShowMedia,
                        onSetSmartFeedShowControls = viewModel::setSmartFeedShowControls,
                        onSetSmartFeedShowNote = viewModel::setSmartFeedShowNote,
                        onSetShowSearchInDock = viewModel::setShowSearchInDock,
                        onSetShowSuggestedApps = viewModel::setShowSuggestedApps,
                        onSetShowDrawerCategories = viewModel::setShowDrawerCategories,
                        onSetHideHiddenTabCompletely = viewModel::setHideHiddenTabCompletely,
                        onSetLockHiddenWithBiometrics = viewModel::setLockHiddenWithBiometrics,
                        onSetSearchContactsEnabled = viewModel::setSearchContactsEnabled,
                        onSetSearchSettingsEnabled = viewModel::setSearchSettingsEnabled,
                        onSetEnterLaunchesFirstResult = viewModel::setEnterLaunchesFirstResult,
                        onSetHideKeyboardOnScroll = viewModel::setHideKeyboardOnScroll,
                        onSetSwipeDownAction = viewModel::setSwipeDownAction,
                        onSetDoubleTapAction = viewModel::setDoubleTapAction,
                        onSetShowNotificationDots = viewModel::setShowNotificationDots,
                        onSetAppAnimationStyle = viewModel::setAppAnimationStyle,
                        onSetPageTransitionStyle = viewModel::setPageTransitionStyle,
                        onSetAnimationSpeed = viewModel::setAnimationSpeed,
                        onSetWallpaperZoomOnLaunch = viewModel::setWallpaperZoomOnLaunch,
                        onSetWallpaperParallax = viewModel::setWallpaperParallax,
                        onSetDimWallpaperInDark = viewModel::setDimWallpaperInDark,
                        onSetDebugCheckerboard = viewModel::setDebugCheckerboard,
                        onSetHideStatusBar = viewModel::setHideStatusBar,
                        onSetGlassWidgets = viewModel::setGlassWidgets,
                        onUpdateGlass = viewModel::updateGlassDock,
                        onSetAiEnabled = viewModel::setAiEnabled,
                        onSetAiProvider = viewModel::setAiProvider,
                        onSetAiModel = viewModel::setAiModel,
                        onSetAiApiKey = viewModel::setAiApiKey,
                        onSetAiBaseUrl = viewModel::setAiBaseUrl,
                        onSetAiCatMoodAuto = viewModel::setAiCatMoodAuto,
                        onSetAiCatSoundEnabled = viewModel::setAiCatSoundEnabled,
                        onSetAiSpeakReplies = viewModel::setAiSpeakReplies,
                        voicePlayback = voiceState,
                        onSetAiVoiceStyle = viewModel::setAiVoiceStyle,
                        onSetAiVoiceReplyMode = viewModel::setAiVoiceReplyMode,
                        onSetAiVoiceSpeed = { spd ->
                            viewModel.setAiVoiceSpeed(spd)
                            voiceEngine.setSpeedLive(spd)
                        },
                        onPreviewAiVoice = { style ->
                            voiceEngine.previewVoice(style, settings.aiVoiceSpeed)
                        },
                        onRefreshAiTrialStatus = viewModel::refreshAiTrialStatus,
                        onOpenAiAssistantNow = { openAiOverlay(startListening = false) },
                        onPickWallpaper = viewModel::pickWallpaperFromUri,
                        onClearCustomWallpaperBg = viewModel::clearCustomWallpaperBackground,
                        onToggleHiddenApp = viewModel::toggleHiddenApp,
                        onExportFullBackup = viewModel::exportFullBackupJson,
                        onImportBackup = viewModel::importLayoutJson,
                        onResetLayout = viewModel::resetHomeLayout,
                        onCheckUpdate = viewModel::checkForUpdate,
                        onDownloadAndInstallUpdate = viewModel::downloadAndInstallUpdate,
                        onInstallDownloadedUpdate = viewModel::installDownloadedUpdate,
                        onOpenWidgetsSheet = { showAddWidgetSheet = true },
                        onClose = { activeSettingsPage = null }
                    )
                }
            }

            // Floating Icon Overlay following user's finger during drag
            val activeSession = dragSession
            if (activeSession != null && activeSession.hasEnteredDrag) {
                val localOffset = activeSession.pointerRootOffset - rootWindowTopLeft
                val floatingLabel = when {
                    activeSession.app != null -> viewModel.getDisplayLabel(activeSession.app)
                    activeSession.homeItem is HomeItem.PinnedShortcut -> activeSession.homeItem.label
                    activeSession.homeItem is HomeItem.FolderItem -> activeSession.homeItem.title.ifBlank { "Папка" }
                    activeSession.homeItem is HomeItem.BuiltInWidget -> activeSession.homeItem.widgetType.title
                    activeSession.homeItem is HomeItem.SystemWidget -> "Виджет"
                    else -> ""
                }
                FloatingDragIcon(
                    app = activeSession.app,
                    label = floatingLabel,
                    iconEngine = viewModel.iconEngine,
                    settings = settings,
                    isDark = isDark,
                    modifier = Modifier.offset {
                        IntOffset(
                            (localOffset.x - floatingHalfSizePx).roundToInt(),
                            (localOffset.y - floatingHalfSizePx - floatingLiftPx).roundToInt()
                        )
                    }
                )
            }
        }

        // Bottom Sheets
        contextTargetApp?.let { req ->
            val shortcuts = remember(req.app.key) { viewModel.getAppShortcuts(req.app) }
            AppActionSheet(
                app = req.app,
                displayLabel = viewModel.getDisplayLabel(req.app),
                shortcuts = shortcuts,
                notificationBadge = if (settings.showNotificationDots) notificationBadges[req.app.packageName] else null,
                isOnHomeGrid = req.homeItem != null,
                isInDock = req.app.key in layout.dockKeys,
                folderContextId = req.folderId,
                iconEngine = viewModel.iconEngine,
                settings = settings,
                isDark = isDark,
                onDismiss = { contextTargetApp = null },
                onLaunchShortcut = { viewModel.launchShortcut(it) },
                onAddToHome = {
                    viewModel.addAppToHome(req.app, currentHomePage)
                    scope.launch { drawerAnim.animateTo(0f) }
                },
                onRemoveFromHome = { req.homeItem?.let { viewModel.removeHomeItem(it.id) } },
                onRemoveFromFolder = { req.folderId?.let { fId -> viewModel.removeAppFromFolder(fId, req.app.key) } },
                onToggleDock = { viewModel.toggleDockApp(req.app.key) },
                onCustomize = { customizeTargetApp = req.app },
                onHideApp = { viewModel.toggleHiddenApp(req.app.key) },
                onAppInfo = { viewModel.openAppInfo(req.app) },
                onUninstall = { viewModel.requestUninstall(req.app) }
            )
        }

        contextTargetFolder?.let { (folder, dockIdx) ->
            FolderActionSheet(
                folder = folder,
                isHomeFolder = dockIdx == null,
                onDismiss = { contextTargetFolder = null },
                onOpen = { activeFolderId = folder.id },
                onRename = { newName -> viewModel.renameFolder(folder.id, newName) },
                onToggleLarge = {
                    viewModel.toggleFolderLarge(folder.id) { ok ->
                        if (!ok) {
                            Toast.makeText(
                                context,
                                "На этой странице нет свободного места 2×2",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                },
                onRemove = {
                    if (dockIdx != null) viewModel.removeFromDockAt(dockIdx)
                    else viewModel.removeHomeItem(folder.id)
                }
            )
        }

        contextTargetPinnedShortcut?.let { shortcut ->
            PinnedShortcutActionSheet(
                shortcut = shortcut,
                onDismiss = { contextTargetPinnedShortcut = null },
                onOpen = { viewModel.launchPinnedShortcut(shortcut, null) },
                onRemove = { viewModel.removeHomeItem(shortcut.id) }
            )
        }

        contextTargetWidget?.let { widget ->
            WidgetActionSheet(
                widget = widget,
                onDismiss = { contextTargetWidget = null },
                onStartResize = { resizingItemId = widget.id },
                onRemove = { viewModel.removeHomeItem(widget.id) }
            )
        }

        customizeTargetApp?.let { app ->
            CustomizeAppSheet(
                app = app,
                currentLabel = viewModel.getDisplayLabel(app),
                hasCustomIcon = settings.customIconUriByKey.containsKey(app.key),
                swipeUpAppLabel = settings.customSwipeUpByKey[app.key]?.let { key ->
                    appMap[key]?.let(viewModel::getDisplayLabel)
                },
                allApps = allApps,
                getDisplayLabel = viewModel::getDisplayLabel,
                onDismiss = { customizeTargetApp = null },
                onSaveLabel = { viewModel.setCustomAppLabel(app.key, it) },
                onPickCustomIcon = { uri -> viewModel.setCustomAppIconFromUri(app.key, uri) },
                onResetIcon = { viewModel.clearCustomAppIcon(app.key) },
                onSetSwipeUpApp = { targetKey -> viewModel.setCustomSwipeUpApp(app.key, targetKey) }
            )
        }

        if (showHomeOptions) {
            HomeOptionsSheet(
                isLayoutLocked = settings.lockHomeLayout,
                canRemoveCurrentPage = viewModel.canRemovePage(currentHomePage),
                onDismiss = { showHomeOptions = false },
                onOpenWallpaperAndStyle = { activeSettingsPage = SettingsPage.WALLPAPER_STYLE },
                onOpenWidgets = { showAddWidgetSheet = true },
                onToggleLockLayout = { viewModel.setLockHomeLayout(!settings.lockHomeLayout) },
                onAddPage = viewModel::addPage,
                onRemoveCurrentPage = { viewModel.removeEmptyPage(currentHomePage) },
                onOpenSettings = { activeSettingsPage = SettingsPage.MAIN }
            )
        }

        if (showAddWidgetSheet) {
            AddWidgetSheet(
                systemWidgets = installedSystemWidgets,
                isDark = isDark,
                refractionStrength = settings.glassDock.refractionStrength,
                onDismiss = { showAddWidgetSheet = false },
                onSelectBuiltInWidget = { widgetType ->
                    viewModel.addBuiltInWidget(widgetType, currentHomePage)
                },
                onSelectSystemWidget = { entry ->
                    requestAddSystemWidget(entry)
                }
            )
        }

        addAppToFolderId?.let { folderId ->
            AppPickerSheet(
                apps = allApps,
                getDisplayLabel = viewModel::getDisplayLabel,
                onDismiss = { addAppToFolderId = null },
                onPick = { app -> viewModel.addAppToFolder(folderId, app.key) }
            )
        }
    }
}
