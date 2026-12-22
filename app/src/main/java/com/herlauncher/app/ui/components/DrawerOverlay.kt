package com.herlauncher.app.ui.components

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Rect
import android.net.Uri
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shop
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.R
import com.herlauncher.app.data.BiometricAuthHelper
import com.herlauncher.app.data.QuickContactResult
import com.herlauncher.app.data.UniversalSearchProvider
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.service.AppNotificationBadge
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class DrawerFilterKind {
    ALL, GAMES, MEDIA, SOCIAL, FREQUENT, HIDDEN
}

@Composable
fun DrawerOverlay(
    isVisible: Boolean,
    isFullyOpen: Boolean,
    hiddenForDragOut: Boolean,
    drawerProgressProvider: () -> Float,
    focusSearchOnOpen: Boolean,
    apps: List<AppInfo>,
    hiddenApps: List<AppInfo>,
    notificationBadges: Map<String, AppNotificationBadge>,
    layout: LauncherLayout,
    settings: LauncherSettings,
    isDark: Boolean,
    iconEngine: IconEngine,
    getDisplayLabel: (AppInfo) -> String,
    onLaunchApp: (AppInfo, View, Rect?) -> Unit,
    onDragStartApp: (AppInfo, Offset) -> Unit,
    onDragApp: (Offset) -> Unit,
    onDragEndApp: () -> Unit,
    onDragCancelApp: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAiAssistant: () -> Unit = {},
    onAskAiWithQuery: (String) -> Unit = {},
    onCloseDrawer: () -> Unit,
    onDragDrawerDelta: (Float) -> Unit,
    onDragDrawerEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
    wallpaperBackdrop: ImageBitmap? = null,
    blurredBackdrop: ImageBitmap? = null
) {
    if (!isVisible && !hiddenForDragOut) return

    val context = LocalContext.current
    val hostView = LocalView.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val gridState = rememberLazyGridState()
    val focusRequester = remember { FocusRequester() }

    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    var hiddenUnlocked by remember { mutableStateOf(false) }
    var secretHiddenTriggered by remember { mutableStateOf(false) }
    var matchingContacts by remember { mutableStateOf<List<QuickContactResult>>(emptyList()) }

    val sortedApps = remember(apps, settings.customLabels) {
        apps.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { getDisplayLabel(it) })
    }

    val gameApps = remember(sortedApps) {
        sortedApps.filter { it.category == ApplicationInfo.CATEGORY_GAME }
    }
    val mediaApps = remember(sortedApps) {
        sortedApps.filter {
            it.category == ApplicationInfo.CATEGORY_AUDIO ||
                it.category == ApplicationInfo.CATEGORY_VIDEO ||
                it.category == ApplicationInfo.CATEGORY_IMAGE
        }
    }
    val socialApps = remember(sortedApps) {
        sortedApps.filter { it.category == ApplicationInfo.CATEGORY_SOCIAL }
    }

    val drawerTabsWithKind = remember(
        hiddenApps.isNotEmpty(),
        settings.showDrawerCategories,
        settings.hideHiddenTabCompletely,
        gameApps.isNotEmpty(),
        mediaApps.isNotEmpty(),
        socialApps.isNotEmpty()
    ) {
        buildList {
            add(DrawerFilterKind.ALL to LiquidGlassTab("all", "Все", Icons.Outlined.Apps))
            if (settings.showDrawerCategories) {
                if (socialApps.isNotEmpty()) {
                    add(DrawerFilterKind.SOCIAL to LiquidGlassTab("social", "Связь", Icons.Outlined.Forum))
                }
                if (mediaApps.isNotEmpty()) {
                    add(DrawerFilterKind.MEDIA to LiquidGlassTab("media", "Медиа", Icons.Outlined.PlayCircleOutline))
                }
                if (gameApps.isNotEmpty()) {
                    add(DrawerFilterKind.GAMES to LiquidGlassTab("games", "Игры", Icons.Outlined.SportsEsports))
                }
            }
            add(DrawerFilterKind.FREQUENT to LiquidGlassTab("frequent", "Частые", Icons.Outlined.History))
            if (hiddenApps.isNotEmpty() && !settings.hideHiddenTabCompletely) {
                add(DrawerFilterKind.HIDDEN to LiquidGlassTab("hidden", "Скрытые", Icons.Outlined.VisibilityOff))
            }
        }
    }
    val drawerTabs = remember(drawerTabsWithKind) { drawerTabsWithKind.map { it.second } }
    val safeSelectedTab = selectedTab.coerceIn(0, drawerTabsWithKind.lastIndex)
    val activeFilterKind = drawerTabsWithKind[safeSelectedTab].first

    fun unlockHiddenWithPrompt(onGranted: () -> Unit) {
        if (!settings.lockHiddenWithBiometrics || hiddenUnlocked) {
            hiddenUnlocked = true
            onGranted()
        } else {
            BiometricAuthHelper.authenticate(
                context = context,
                title = "Скрытые приложения",
                subtitle = "Подтвердите личность для доступа",
                onSuccess = {
                    hiddenUnlocked = true
                    onGranted()
                },
                onError = {}
            )
        }
    }

    LaunchedEffect(isFullyOpen, focusSearchOnOpen) {
        if (isFullyOpen && focusSearchOnOpen && !hiddenForDragOut) {
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
        if (!isVisible) {
            hiddenUnlocked = false
            secretHiddenTriggered = false
            selectedTab = 0
        }
    }

    LaunchedEffect(hiddenForDragOut) {
        if (hiddenForDragOut) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    LaunchedEffect(gridState.isScrollInProgress, settings.hideKeyboardOnScroll) {
        if (gridState.isScrollInProgress && settings.hideKeyboardOnScroll) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    LaunchedEffect(searchQuery, settings.searchContactsEnabled) {
        val q = searchQuery.trim()
        if (settings.searchContactsEnabled && q.length >= 2) {
            matchingContacts = UniversalSearchProvider.searchContacts(context, q)
        } else {
            matchingContacts = emptyList()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    val frequentApps = remember(sortedApps, layout.appLaunchCounts, layout.recentAppKeys) {
        val byKey = sortedApps.associateBy { it.key }
        buildList {
            for (k in layout.recentAppKeys) {
                byKey[k]?.let { if (it !in this) add(it) }
            }
            layout.appLaunchCounts.entries
                .sortedByDescending { it.value }
                .mapNotNull { byKey[it.key] }
                .forEach { if (it !in this) add(it) }
            if (isEmpty()) addAll(sortedApps.take(12))
        }
    }

    val isSecretHiddenPhrase = remember(searchQuery, settings.hideHiddenTabCompletely) {
        val q = searchQuery.trim().lowercase()
        q == "скрытые" || q == "hidden"
    }

    LaunchedEffect(isSecretHiddenPhrase) {
        if (isSecretHiddenPhrase && hiddenApps.isNotEmpty()) {
            unlockHiddenWithPrompt { secretHiddenTriggered = true }
        } else {
            secretHiddenTriggered = false
        }
    }

    val activeSourceApps = remember(
        activeFilterKind,
        sortedApps,
        socialApps,
        mediaApps,
        gameApps,
        frequentApps,
        hiddenApps,
        hiddenUnlocked,
        secretHiddenTriggered
    ) {
        when {
            secretHiddenTriggered -> hiddenApps.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { getDisplayLabel(it) })
            activeFilterKind == DrawerFilterKind.SOCIAL -> socialApps
            activeFilterKind == DrawerFilterKind.MEDIA -> mediaApps
            activeFilterKind == DrawerFilterKind.GAMES -> gameApps
            activeFilterKind == DrawerFilterKind.FREQUENT -> frequentApps
            activeFilterKind == DrawerFilterKind.HIDDEN -> {
                if (!settings.lockHiddenWithBiometrics || hiddenUnlocked) {
                    hiddenApps.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { getDisplayLabel(it) })
                } else emptyList()
            }
            else -> sortedApps
        }
    }

    val filteredApps = remember(activeSourceApps, searchQuery, settings.customLabels, secretHiddenTriggered) {
        if (secretHiddenTriggered) return@remember activeSourceApps
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            activeSourceApps
        } else {
            val translit = qwertyToCyrillicOrLatin(q)
            activeSourceApps.filter { app ->
                val label = getDisplayLabel(app)
                label.contains(q, ignoreCase = true) ||
                    label.contains(translit, ignoreCase = true) ||
                    app.packageName.contains(q, ignoreCase = true)
            }
        }
    }

    val suggestedApps = remember(sortedApps, layout.appLaunchCounts, layout.recentAppKeys, settings.drawerColumns) {
        val byKey = sortedApps.associateBy { it.key }
        val ranked = buildList {
            for (k in layout.recentAppKeys) {
                byKey[k]?.let { add(it) }
            }
            val topUsed = layout.appLaunchCounts.entries
                .sortedByDescending { it.value }
                .mapNotNull { byKey[it.key] }
            for (app in topUsed) {
                if (app !in this) add(app)
            }
            for (app in sortedApps) {
                if (size >= settings.drawerColumns) break
                if (app !in this) add(app)
            }
        }
        ranked.take(settings.drawerColumns)
    }

    val mathResult = remember(searchQuery) { evaluateSimpleMath(searchQuery) }
    val convertedUnit = remember(searchQuery) { UniversalSearchProvider.convertUnits(searchQuery) }
    val matchingSettings = remember(searchQuery, settings.searchSettingsEnabled) {
        if (settings.searchSettingsEnabled) UniversalSearchProvider.searchSettings(searchQuery) else emptyList()
    }

    val letterIndexMap = remember(sortedApps, settings.customLabels) {
        val map = linkedMapOf<Char, Int>()
        sortedApps.forEachIndexed { idx, app ->
            val first = getDisplayLabel(app).firstOrNull()?.uppercaseChar() ?: '#'
            val key = if (first.isLetter()) first else '#'
            if (!map.containsKey(key)) map[key] = idx
        }
        map
    }
    val letters = remember(letterIndexMap) { letterIndexMap.keys.toList() }
    var activeScrubLetter by remember { mutableStateOf<Char?>(null) }

    val topCorner = if (isFullyOpen) 0.dp else 28.dp
    val drawerMedium = blurredBackdrop ?: wallpaperBackdrop
    val bgColor = if (drawerMedium != null) {
        if (isDark) Color(0xFF0C0F18).copy(alpha = 0.72f)
        else scheme.surfaceContainerLowest.copy(alpha = 0.80f)
    } else {
        if (isDark) Color(0xFF0D1018).copy(alpha = 0.84f)
        else scheme.surfaceContainerLowest.copy(alpha = 0.90f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                if (hiddenForDragOut) {
                    alpha = 0f
                    translationY = size.height
                } else {
                    val p = drawerProgressProvider().coerceIn(0f, 1f)
                    alpha = p
                    translationY = (1f - p) * size.height * 0.28f
                }
            }
            .clip(RoundedCornerShape(topStart = topCorner, topEnd = topCorner))
            .background(bgColor)
    ) {
        if (drawerMedium != null) {
            Image(
                bitmap = drawerMedium,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Swipe-down gesture top strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var dragSum = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragSum = 0f },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                dragSum += dragAmount
                                onDragDrawerDelta(dragAmount)
                            },
                            onDragEnd = { onDragDrawerEnd(dragSum) },
                            onDragCancel = { onDragDrawerEnd(0f) }
                        )
                    }
                    .height(14.dp)
            )

            // Crystal Liquid Glass Search Pill + Settings Orb
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val searchInner: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = if (isDark && drawerMedium != null) Color.White.copy(alpha = 0.88f) else scheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Поиск",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isDark && drawerMedium != null) Color.White.copy(alpha = 0.65f) else scheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        if (settings.enterLaunchesFirstResult && filteredApps.isNotEmpty()) {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            onLaunchApp(filteredApps.first(), hostView, null)
                                        } else if (searchQuery.isNotBlank()) {
                                            runCatching {
                                                val url = "https://www.google.com/search?q=${Uri.encode(searchQuery)}"
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        }
                                    }
                                ),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = if (isDark && drawerMedium != null) Color.White else scheme.onSurface
                                ),
                                cursorBrush = SolidColor(scheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Очистить",
                                    tint = if (isDark && drawerMedium != null) Color.White.copy(alpha = 0.80f) else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            if (settings.aiEnabled) {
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
                                        contentDescription = "HerAi",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(25.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            IconButton(
                                onClick = onCloseDrawer,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Свернуть",
                                    tint = if (isDark && drawerMedium != null) Color.White.copy(alpha = 0.78f) else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                if (settings.glassDock.enabled) {
                    CrystalGlassSurface(
                        shape = CircleShape,
                        cornerRadiusDp = 26f,
                        glass = settings.glassDock,
                        isDark = isDark,
                        backdrop = wallpaperBackdrop ?: blurredBackdrop,
                        blurredBackdrop = blurredBackdrop,
                        tintColor = if (isDark) Color(0xFF141824) else Color.White,
                        elevationDp = 8.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) { searchInner() }

                    CrystalGlassSurface(
                        shape = CircleShape,
                        cornerRadiusDp = 25f,
                        glass = settings.glassDock,
                        isDark = isDark,
                        backdrop = wallpaperBackdrop ?: blurredBackdrop,
                        blurredBackdrop = blurredBackdrop,
                        tintColor = scheme.primaryContainer,
                        elevationDp = 8.dp,
                        modifier = Modifier
                            .size(50.dp)
                            .clickable { onOpenSettings() }
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Настройки",
                                tint = if (isDark) Color.White else scheme.onPrimaryContainer,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = scheme.surfaceContainerHigh,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) { searchInner() }

                    Surface(
                        shape = CircleShape,
                        color = scheme.primaryContainer,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .clickable { onOpenSettings() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Настройки",
                                tint = scheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Inline Calculator / Unit Converter Card
            val instantAnswer = mathResult?.let { "= $it" } ?: convertedUnit
            AnimatedVisibility(visible = instantAnswer != null, enter = fadeIn(), exit = fadeOut()) {
                instantAnswer?.let { ans ->
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = scheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (mathResult != null) Icons.Outlined.Calculate else Icons.Outlined.SwapHoriz,
                                contentDescription = null,
                                tint = scheme.onPrimaryContainer
                            )
                            Text(
                                text = ans,
                                style = MaterialTheme.typography.headlineMedium,
                                color = scheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Locked Hidden Apps Prompt
            if (activeFilterKind == DrawerFilterKind.HIDDEN && settings.lockHiddenWithBiometrics && !hiddenUnlocked) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = scheme.surfaceContainerLow,
                        modifier = Modifier
                            .padding(horizontal = 32.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .clickable { unlockHiddenWithPrompt {} }
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(32.dp))
                            Text("Скрытые приложения", style = MaterialTheme.typography.titleMedium)
                            Text("Нажмите, чтобы разблокировать", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val showSuggestions = searchQuery.isBlank() &&
                        activeFilterKind == DrawerFilterKind.ALL &&
                        settings.showSuggestedAppsInDrawer &&
                        suggestedApps.isNotEmpty()

                    val suggestionsHeaderOffset = if (showSuggestions) 2 else 0

                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(settings.drawerColumns),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 34.dp,
                            top = 10.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (showSuggestions) {
                            item(key = "suggestions_row", span = { GridItemSpan(maxLineSpan) }) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = scheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        suggestedApps.forEach { app ->
                                            AppIconTile(
                                                app = app,
                                                displayLabel = getDisplayLabel(app),
                                                iconEngine = iconEngine,
                                                settings = settings,
                                                isDark = isDark,
                                                showLabel = settings.showDrawerLabels,
                                                onWallpaperSurface = false,
                                                hasNotificationDot = notificationBadges.containsKey(app.packageName),
                                                onLaunch = { v, rect -> onLaunchApp(app, v, rect) },
                                                onDragStart = { offset -> onDragStartApp(app, offset) },
                                                onDrag = onDragApp,
                                                onDragEnd = onDragEndApp,
                                                onDragCancel = onDragCancelApp,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "suggestions_divider", span = { GridItemSpan(maxLineSpan) }) {
                                HorizontalDivider(
                                    color = scheme.outlineVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        items(filteredApps, key = { it.key }) { app ->
                            AppIconTile(
                                app = app,
                                displayLabel = getDisplayLabel(app),
                                iconEngine = iconEngine,
                                settings = settings,
                                isDark = isDark,
                                showLabel = settings.showDrawerLabels,
                                onWallpaperSurface = false,
                                hasNotificationDot = notificationBadges.containsKey(app.packageName),
                                onLaunch = { v, rect -> onLaunchApp(app, v, rect) },
                                onDragStart = { offset -> onDragStartApp(app, offset) },
                                onDrag = onDragApp,
                                onDragEnd = onDragEndApp,
                                onDragCancel = onDragCancelApp,
                                modifier = Modifier.animateItem()
                            )
                        }

                        if (matchingContacts.isNotEmpty() && searchQuery.isNotBlank()) {
                            items(matchingContacts, key = { "c_${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { contact ->
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = scheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = contact.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = contact.phoneNumber,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = scheme.onSurfaceVariant
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(
                                                onClick = { UniversalSearchProvider.smsContact(context, contact.phoneNumber) },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(Icons.Outlined.Sms, contentDescription = null, tint = scheme.primary)
                                            }
                                            IconButton(
                                                onClick = { UniversalSearchProvider.dialContact(context, contact.phoneNumber) },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(Icons.Outlined.Call, contentDescription = null, tint = scheme.primary)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (matchingSettings.isNotEmpty() && searchQuery.isNotBlank()) {
                            items(matchingSettings, key = { "s_${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { sc ->
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = scheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(sc.action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(Icons.Outlined.Settings, contentDescription = null, tint = scheme.primary)
                                        Column {
                                            Text(sc.title, style = MaterialTheme.typography.titleSmall)
                                            Text(sc.subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }

                        if (searchQuery.isNotBlank() && !secretHiddenTriggered) {
                            item(key = "web_search", span = { GridItemSpan(maxLineSpan) }) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (settings.aiEnabled && searchQuery.trim().length >= 2) {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = scheme.primaryContainer,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(20.dp))
                                                .clickable {
                                                    val q = searchQuery.trim()
                                                    focusManager.clearFocus()
                                                    keyboardController?.hide()
                                                    onAskAiWithQuery(q)
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Image(
                                                    painter = painterResource(id = R.drawable.cat_hermax_main),
                                                    contentDescription = "HerAi",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Спросить HerAi: «${searchQuery.trim()}»",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = scheme.onPrimaryContainer,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "Котик HerMax ответит или откроет действие",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = scheme.onPrimaryContainer.copy(alpha = 0.78f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = scheme.secondaryContainer,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(20.dp))
                                                .clickable {
                                                    runCatching {
                                                        val url = "https://www.google.com/search?q=${Uri.encode(searchQuery)}"
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        )
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Public,
                                                    contentDescription = null,
                                                    tint = scheme.onSecondaryContainer,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Google: «${searchQuery.trim()}»",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = scheme.onSecondaryContainer,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = scheme.surfaceContainerHigh,
                                            modifier = Modifier
                                                .weight(0.78f)
                                                .clip(RoundedCornerShape(20.dp))
                                                .clickable {
                                                    UniversalSearchProvider.openPlayStoreSearch(context, searchQuery)
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Shop,
                                                    contentDescription = null,
                                                    tint = scheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Play Маркет",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (letters.size > 3 && searchQuery.isBlank() && activeFilterKind == DrawerFilterKind.ALL) {
                        var scrubberHeight by remember { mutableIntStateOf(1) }
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight(0.84f)
                                .width(26.dp)
                                .padding(end = 4.dp)
                                .onSizeChanged { scrubberHeight = it.height.coerceAtLeast(1) }
                                .pointerInput(letters, letterIndexMap, suggestionsHeaderOffset) {
                                    detectVerticalDragGestures(
                                        onDragStart = { offset ->
                                            val idx = ((offset.y / scrubberHeight) * letters.size)
                                                .roundToInt().coerceIn(0, letters.lastIndex)
                                            val ch = letters[idx]
                                            if (activeScrubLetter != ch) {
                                                activeScrubLetter = ch
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val targetIdx = (letterIndexMap[ch] ?: 0) + suggestionsHeaderOffset
                                                scope.launch { gridState.scrollToItem(targetIdx) }
                                            }
                                        },
                                        onVerticalDrag = { change, _ ->
                                            change.consume()
                                            val idx = ((change.position.y / scrubberHeight) * letters.size)
                                                .roundToInt().coerceIn(0, letters.lastIndex)
                                            val ch = letters[idx]
                                            if (activeScrubLetter != ch) {
                                                activeScrubLetter = ch
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val targetIdx = (letterIndexMap[ch] ?: 0) + suggestionsHeaderOffset
                                                scope.launch { gridState.scrollToItem(targetIdx) }
                                            }
                                        },
                                        onDragEnd = { activeScrubLetter = null },
                                        onDragCancel = { activeScrubLetter = null }
                                    )
                                },
                            verticalArrangement = Arrangement.SpaceEvenly,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val step = maxOf(1, letters.size / 18)
                            letters.filterIndexed { i, _ -> i % step == 0 }.forEach { ch ->
                                Text(
                                    text = ch.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = if (activeScrubLetter == ch) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (activeScrubLetter == ch) scheme.primary else scheme.onSurfaceVariant,
                                    modifier = Modifier.clickable {
                                        val targetIdx = (letterIndexMap[ch] ?: 0) + suggestionsHeaderOffset
                                        scope.launch { gridState.animateScrollToItem(targetIdx) }
                                    }
                                )
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = activeScrubLetter != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 44.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 28.dp,
                                topEnd = 28.dp,
                                bottomStart = 28.dp,
                                bottomEnd = 6.dp
                            ),
                            color = scheme.primary,
                            tonalElevation = 6.dp,
                            modifier = Modifier.size(58.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = activeScrubLetter?.toString().orEmpty(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = scheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (searchQuery.isBlank() && drawerTabs.size > 1) {
            LiquidGlassSegmentedBar(
                tabs = drawerTabs,
                selectedIndex = safeSelectedTab,
                onSelectIndex = { idx ->
                    val targetKind = drawerTabsWithKind.getOrNull(idx)?.first
                    if (targetKind == DrawerFilterKind.HIDDEN && settings.lockHiddenWithBiometrics && !hiddenUnlocked) {
                        unlockHiddenWithPrompt {
                            selectedTab = idx
                            scope.launch { gridState.scrollToItem(0) }
                        }
                    } else {
                        selectedTab = idx
                        scope.launch { gridState.scrollToItem(0) }
                    }
                },
                isDark = isDark,
                refractionStrength = settings.glassDock.refractionStrength,
                barHeight = 56.dp,
                backdrop = wallpaperBackdrop ?: blurredBackdrop,
                blurredBackdrop = blurredBackdrop,
                chromaticDispersion = settings.glassDock.chromaticDispersion,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .fillMaxWidth(if (drawerTabs.size == 2) 0.68f else 0.92f)
                    .padding(bottom = 10.dp)
            )
        }
    }
}

private fun qwertyToCyrillicOrLatin(input: String): String {
    val eng = "`qwertyuiop[]asdfghjkl;'zxcvbnm,."
    val rus = "ёйцукенгшщзхъфывапролджэячсмитьбю"
    return buildString {
        for (ch in input.lowercase()) {
            val idxEng = eng.indexOf(ch)
            val idxRus = rus.indexOf(ch)
            when {
                idxEng >= 0 -> append(rus[idxEng])
                idxRus >= 0 -> append(eng[idxRus])
                else -> append(ch)
            }
        }
    }
}

private fun evaluateSimpleMath(raw: String): String? {
    val expr = raw.replace(" ", "").replace("×", "*").replace("÷", "/")
    if (expr.isBlank() || !expr.any { it in "+-*/" }) return null
    val match = Regex("^(-?\\d+(?:\\.\\d+)?)([+\\-*/])(-?\\d+(?:\\.\\d+)?)$").matchEntire(expr) ?: return null
    val a = match.groupValues[1].toDoubleOrNull() ?: return null
    val op = match.groupValues[2]
    val b = match.groupValues[3].toDoubleOrNull() ?: return null
    val res = when (op) {
        "+" -> a + b
        "-" -> a - b
        "*" -> a * b
        "/" -> if (b != 0.0) a / b else return null
        else -> return null
    }
    return if (res % 1.0 == 0.0) res.toLong().toString()
    else String.format(java.util.Locale.US, "%.4f", res).trimEnd('0').trimEnd('.')
}
