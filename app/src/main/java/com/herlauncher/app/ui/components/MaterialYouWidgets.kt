package com.herlauncher.app.ui.components

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.AlarmClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.data.MediaPlaybackState
import com.herlauncher.app.data.WeatherState
import com.herlauncher.app.model.BuiltInWidgetType
import com.herlauncher.app.model.GlassDockSettings
import com.herlauncher.app.model.HomeItem
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaterialYouWidgetCard(
    widget: HomeItem.BuiltInWidget,
    useGlassSurface: Boolean = true,
    isDark: Boolean = false,
    isHiddenForDrag: Boolean = false,
    weather: WeatherState? = null,
    weatherCity: String = "",
    mediaState: MediaPlaybackState = MediaPlaybackState(),
    torchEnabled: Boolean = false,
    torchAvailable: Boolean = false,
    onRefreshWeather: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onTogglePlayPause: () -> Unit = {},
    onSkipNext: () -> Unit = {},
    onSkipPrev: () -> Unit = {},
    onOpenPlayer: () -> Unit = {},
    onToggleTorch: () -> Unit = {},
    onOpenInternet: () -> Unit = {},
    onOpenBluetooth: () -> Unit = {},
    onOpenVolume: () -> Unit = {},
    onDragStart: (Offset) -> Unit = {},
    onDrag: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onUpdateNote: (String) -> Unit,
    modifier: Modifier = Modifier,
    glassSettings: GlassDockSettings = GlassDockSettings(),
    wallpaperBackdrop: ImageBitmap? = null,
    blurredBackdrop: ImageBitmap? = null,
    parallaxOffsetPx: Float = 0f
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showNoteEditor by remember { mutableStateOf(false) }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium),
        label = "widget_scale"
    )
    var widgetLayoutCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

    val glassAlpha = if (useGlassSurface) (if (isDark) 0.72f else 0.78f) else 0.94f
    val glassRim = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) 0.28f else 0.72f),
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            Color.White.copy(alpha = if (isDark) 0.08f else 0.24f)
        )
    )

    val clickAction: (() -> Unit)? = when (widget.widgetType) {
        BuiltInWidgetType.CLOCK_DIGITAL,
        BuiltInWidgetType.CLOCK_ANALOG -> {
            {
                runCatching {
                    context.startActivity(
                        Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }
        BuiltInWidgetType.CALENDAR_COMPACT -> {
            {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_MAIN)
                            .addCategory(Intent.CATEGORY_APP_CALENDAR)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }
        BuiltInWidgetType.WEATHER_CARD -> {
            {
                if (weatherCity.isBlank()) onOpenSettings() else onRefreshWeather()
            }
        }
        BuiltInWidgetType.QUICK_NOTE -> {
            { showNoteEditor = true }
        }
        BuiltInWidgetType.MEDIA_PLAYER,
        BuiltInWidgetType.QUICK_CONTROLS,
        BuiltInWidgetType.BATTERY_DEVICE -> null
    }

    val latestClickAction by rememberUpdatedState(clickAction)
    val cardModifier = modifier
        .fillMaxSize()
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            alpha = if (isHiddenForDrag) 0f else 1f
        }
        .onGloballyPositioned { widgetLayoutCoords = it }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = { latestClickAction?.invoke() }
        )
        .pointerInput(widget.id) {
            detectDragGesturesAfterLongPress(
                onDragStart = { localOffset ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val coords = widgetLayoutCoords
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

    val widgetTintColor = when (widget.widgetType) {
        BuiltInWidgetType.CLOCK_ANALOG -> MaterialTheme.colorScheme.primaryContainer
        BuiltInWidgetType.QUICK_NOTE -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    val widgetContent: @Composable () -> Unit = {
        when (widget.widgetType) {
            BuiltInWidgetType.CLOCK_DIGITAL -> DigitalPixelClockContent()
            BuiltInWidgetType.CLOCK_ANALOG -> AnalogScallopedClockContent()
            BuiltInWidgetType.WEATHER_CARD -> WeatherWidgetContent(weather = weather, weatherCity = weatherCity)
            BuiltInWidgetType.MEDIA_PLAYER -> MediaPlayerWidgetContent(
                mediaState = mediaState,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onSkipPrev = onSkipPrev,
                onOpenPlayer = onOpenPlayer
            )
            BuiltInWidgetType.QUICK_CONTROLS -> QuickControlsWidgetContent(
                torchEnabled = torchEnabled,
                torchAvailable = torchAvailable,
                onToggleTorch = onToggleTorch,
                onOpenInternet = onOpenInternet,
                onOpenBluetooth = onOpenBluetooth,
                onOpenVolume = onOpenVolume
            )
            BuiltInWidgetType.CALENDAR_COMPACT -> CompactCalendarContent()
            BuiltInWidgetType.BATTERY_DEVICE -> BatteryWidgetContent()
            BuiltInWidgetType.QUICK_NOTE -> QuickNoteContent(widget.noteText)
        }
    }

    if (useGlassSurface && glassSettings.enabled && (wallpaperBackdrop != null || blurredBackdrop != null)) {
        CrystalGlassSurface(
            shape = RoundedCornerShape(28.dp),
            cornerRadiusDp = 28f,
            glass = glassSettings,
            isDark = isDark,
            backdrop = wallpaperBackdrop,
            blurredBackdrop = blurredBackdrop,
            tintColor = widgetTintColor,
            elevationDp = 8.dp,
            parallaxOffsetPx = parallaxOffsetPx,
            modifier = cardModifier
        ) {
            widgetContent()
        }
    } else {
        Surface(
            modifier = cardModifier
                .clip(RoundedCornerShape(28.dp))
                .then(
                    if (useGlassSurface) Modifier.border(1.dp, glassRim, RoundedCornerShape(28.dp))
                    else Modifier
                ),
            shape = RoundedCornerShape(28.dp),
            color = widgetTintColor.copy(alpha = glassAlpha),
            tonalElevation = if (useGlassSurface) 0.dp else 3.dp
        ) {
            widgetContent()
        }
    }

    if (showNoteEditor) {
        var draft by remember(widget.noteText) { mutableStateOf(widget.noteText) }
        ModalBottomSheet(
            onDismissRequest = { showNoteEditor = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Заметка", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Текст заметки") },
                    maxLines = 4,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onUpdateNote(draft.trim())
                        showNoteEditor = false
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Сохранить") }
            }
        }
    }
}

@Composable
private fun DigitalPixelClockContent() {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val locale = remember { Locale("ru") }
    val date = remember(nowMs / 1000L) { Date(nowMs) }
    val hours = remember(nowMs / 1000L) { SimpleDateFormat("HH", locale).format(date) }
    val minutes = remember(nowMs / 1000L) { SimpleDateFormat("mm", locale).format(date) }
    val subDate = remember(nowMs / 60_000L) {
        SimpleDateFormat("EEE, d MMMM", locale).format(date)
            .replaceFirstChar { it.titlecase(locale) }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = hours,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 44.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = ":",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = minutes,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = subDate,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AnalogScallopedClockContent() {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val cal = remember(nowMs / 1000L) {
        Calendar.getInstance().apply { timeInMillis = nowMs }
    }
    val hour = cal.get(Calendar.HOUR)
    val minute = cal.get(Calendar.MINUTE)
    val second = cal.get(Calendar.SECOND)

    val faceColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val hourColor = MaterialTheme.colorScheme.onPrimaryContainer
    val minuteColor = MaterialTheme.colorScheme.primary
    val accentColor = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = minOf(cx, cy) * 0.90f

            // Signature Material You 12-lobe scalloped clock face
            val path = Path()
            val lobes = 12
            val steps = 120
            for (i in 0..steps) {
                val theta = (i.toDouble() / steps) * Math.PI * 2.0
                val wave = 1.0 + 0.055 * cos(lobes * theta)
                val px = cx + (r * wave * cos(theta)).toFloat()
                val py = cy + (r * wave * sin(theta)).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path = path, color = faceColor)

            // Hour hand
            val hourAngle = Math.toRadians(((hour + minute / 60.0) * 30.0) - 90.0)
            drawLine(
                color = hourColor,
                start = Offset(cx, cy),
                end = Offset(
                    cx + (r * 0.48f * cos(hourAngle)).toFloat(),
                    cy + (r * 0.48f * sin(hourAngle)).toFloat()
                ),
                strokeWidth = r * 0.11f,
                cap = StrokeCap.Round
            )

            // Minute hand
            val minAngle = Math.toRadians((minute * 6.0) - 90.0)
            drawLine(
                color = minuteColor,
                start = Offset(cx, cy),
                end = Offset(
                    cx + (r * 0.72f * cos(minAngle)).toFloat(),
                    cy + (r * 0.72f * sin(minAngle)).toFloat()
                ),
                strokeWidth = r * 0.08f,
                cap = StrokeCap.Round
            )

            // Second dot
            val secAngle = Math.toRadians((second * 6.0) - 90.0)
            drawCircle(
                color = accentColor,
                radius = r * 0.065f,
                center = Offset(
                    cx + (r * 0.78f * cos(secAngle)).toFloat(),
                    cy + (r * 0.78f * sin(secAngle)).toFloat()
                )
            )
            drawCircle(color = hourColor, radius = r * 0.07f, center = Offset(cx, cy))
        }
    }
}

@Composable
private fun CompactCalendarContent() {
    val cal = remember { Calendar.getInstance() }
    val locale = remember { Locale("ru") }
    val monthHeader = remember {
        SimpleDateFormat("LLLL yyyy", locale).format(cal.time)
            .replaceFirstChar { it.titlecase(locale) }
    }
    val today = cal.get(Calendar.DAY_OF_MONTH)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

    // First day offset (Monday = 0)
    val firstCal = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val rawDow = firstCal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2..Sat=7
    val startOffset = (rawDow + 5) % 7

    val cells = remember(today, daysInMonth, startOffset) {
        val list = MutableList<Int?>(startOffset) { null }
        for (d in 1..daysInMonth) list += d
        list
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = monthHeader,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("П", "В", "С", "Ч", "П", "С", "В").forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val rows = cells.chunked(7).take(5)
            for (rowDays in rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (col in 0 until 7) {
                        val day = rowDays.getOrNull(col)
                        val isToday = day == today
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (day != null) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isToday) MaterialTheme.colorScheme.primary
                                            else androidx.compose.ui.graphics.Color.Transparent
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = day.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = if (isToday) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface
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

@Composable
private fun BatteryWidgetContent() {
    val context = LocalContext.current
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            tick++
            delay(20_000L)
        }
    }

    val (pct, charging) = remember(tick) {
        runCatching {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: 85
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val percent = if (level >= 0 && scale > 0) (level * 100) / scale else 85
            percent to isCharging
        }.getOrDefault(85 to false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = if (charging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Material You thick capsule progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((pct / 100f).coerceIn(0.06f, 1f))
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun QuickNoteContent(noteText: String) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.EditNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = noteText.ifBlank { "Заметка" },
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (noteText.isBlank()) {
                    MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WeatherWidgetContent(
    weather: WeatherState?,
    weatherCity: String
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(scheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (weather?.isClearOrSunny != false) Icons.Outlined.WbSunny else Icons.Outlined.Cloud,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            if (weather != null) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Обновить",
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (weather != null) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${weather.tempCelsius}°",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = scheme.onSurface
                )
                Text(
                    text = weather.description,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = scheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = weather.city,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Погода",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface
                )
                Text(
                    text = if (weatherCity.isBlank()) "Нажмите, чтобы выбрать город" else "Нажмите для обновления",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MediaPlayerWidgetContent(
    mediaState: MediaPlaybackState,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val artBmp = mediaState.artwork
    val hasTrack = mediaState.isActive || mediaState.title.isNotBlank()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(scheme.primaryContainer)
                .clickable(onClick = onOpenPlayer),
            contentAlignment = Alignment.Center
        ) {
            if (artBmp != null) {
                Image(
                    bitmap = artBmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.MusicNote,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenPlayer)
            ) {
                Text(
                    text = mediaState.title.ifBlank { "Нет активного трека" },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mediaState.artist.ifBlank { if (hasTrack) "Музыка" else "Нажмите на обложку для плеера" },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.surfaceContainerHighest.copy(alpha = 0.72f),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onSkipPrev)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.SkipPrevious,
                            contentDescription = "Назад",
                            tint = scheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = scheme.primary,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (mediaState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (mediaState.isPlaying) "Пауза" else "Играть",
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = scheme.surfaceContainerHighest.copy(alpha = 0.72f),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onSkipNext)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.SkipNext,
                            contentDescription = "Далее",
                            tint = scheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickControlsWidgetContent(
    torchEnabled: Boolean,
    torchAvailable: Boolean,
    onToggleTorch: () -> Unit,
    onOpenInternet: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenVolume: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme

    @Composable
    fun QuickControlButton(
        icon: ImageVector,
        label: String,
        active: Boolean = false,
        enabled: Boolean = true,
        onClick: () -> Unit,
        modifier: Modifier = Modifier
    ) {
        Surface(
            shape = CircleShape,
            color = if (active) scheme.primary else scheme.surfaceContainerHighest.copy(alpha = 0.65f),
            modifier = modifier
                .height(44.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled, onClick = onClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) scheme.onPrimary else scheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickControlButton(
            icon = if (torchEnabled) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
            label = "Фонарик",
            active = torchEnabled,
            enabled = torchAvailable,
            onClick = onToggleTorch,
            modifier = Modifier.weight(1f)
        )
        QuickControlButton(
            icon = Icons.Outlined.Wifi,
            label = "Интернет",
            onClick = onOpenInternet,
            modifier = Modifier.weight(1f)
        )
        QuickControlButton(
            icon = Icons.Outlined.Bluetooth,
            label = "Bluetooth",
            onClick = onOpenBluetooth,
            modifier = Modifier.weight(1f)
        )
        QuickControlButton(
            icon = Icons.AutoMirrored.Outlined.VolumeUp,
            label = "Звук",
            onClick = onOpenVolume,
            modifier = Modifier.weight(1f)
        )
    }
}
