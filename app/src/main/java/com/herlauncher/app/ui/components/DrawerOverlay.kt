package com.herlauncher.app.ui.components

import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.icons.IconEngine
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.LauncherLayout
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.service.AppNotificationBadge
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
    onCloseDrawer: () -> Unit,
    onDragDrawerDelta: (Float) -> Unit,
    onDragDrawerEnd: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isVisible && !hiddenForDragOut) return

    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val gridState = rememberLazyGridState()
    val focusRequester = remember { FocusRequester() }

    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }

    val drawerTabs = remember(hiddenApps.isNotEmpty()) {
        buildList {
            add(LiquidGlassTab("all", "Все", Icons.Outlined.Apps))
            add(LiquidGlassTab("frequent", "Частые", Icons.Outlined.History))
            if (hiddenApps.isNotEmpty()) {
                add(LiquidGlassTab("hidden", "Скрытые", Icons.Outlined.VisibilityOff))
            }
        }
    }
    val safeSelectedTab = selectedTab.coerceIn(0, drawerTabs.lastIndex)

    LaunchedEffect(isFullyOpen, focusSearchOnOpen) {
        if (isFullyOpen && focusSearchOnOpen && !hiddenForDragOut) {
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    LaunchedEffect(hiddenForDragOut) {
        if (hiddenForDragOut) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    val sortedApps = remember(apps, settings.customLabels) {
        apps.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { getDisplayLabel(it) })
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

    val activeSourceApps = remember(safeSelectedTab, sortedApps, frequentApps, hiddenApps) {
        when (safeSelectedTab) {
            1 -> frequentApps
            2 -> hiddenApps.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { getDisplayLabel(it) })
            else -> sortedApps
        }
    }

    val filteredApps = remember(activeSourceApps, searchQuery, settings.customLabels) {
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
    val bgColor = if (isFullyOpen) scheme.surfaceContainerLowest else scheme.surfaceContainerLowest.copy(alpha = 0.96f)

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
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Pull-down handle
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
                    .padding(top = 8.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(scheme.onSurfaceVariant.copy(alpha = 0.35f))
                )
            }

            // Pixel Search Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Поиск",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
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
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = onCloseDrawer,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Свернуть",
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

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

            // Inline Calculator Card
            AnimatedVisibility(visible = mathResult != null, enter = fadeIn(), exit = fadeOut()) {
                mathResult?.let { ans ->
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
                                imageVector = Icons.Outlined.Calculate,
                                contentDescription = null,
                                tint = scheme.onPrimaryContainer
                            )
                            Text(
                                text = "= $ans",
                                style = MaterialTheme.typography.headlineMedium,
                                color = scheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // App Grid + Fast Alphabetical Scrubber
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val showSuggestions = searchQuery.isBlank() &&
                    safeSelectedTab == 0 &&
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

                    if (searchQuery.isNotBlank()) {
                        item(key = "web_search", span = { GridItemSpan(maxLineSpan) }) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = scheme.secondaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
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
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Public,
                                        contentDescription = null,
                                        tint = scheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "Искать «$searchQuery»",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = scheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Alphabetical scrubber
                if (letters.size > 3 && searchQuery.isBlank() && safeSelectedTab == 0) {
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

                if (searchQuery.isBlank()) {
                    LiquidGlassSegmentedBar(
                        tabs = drawerTabs,
                        selectedIndex = safeSelectedTab,
                        onSelectIndex = { idx ->
                            selectedTab = idx
                            scope.launch { gridState.scrollToItem(0) }
                        },
                        isDark = isDark,
                        refractionStrength = settings.glassDock.refractionStrength,
                        barHeight = 56.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(if (drawerTabs.size == 2) 0.68f else 0.86f)
                            .padding(bottom = 8.dp)
                    )
                }
            }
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
    return if (res % 1.0 == 0.0) res.toLong().toString() else "%.2f".format(res)
}
