package com.herlauncher.app.ui.components

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.data.MediaPlaybackState
import com.herlauncher.app.data.WeatherState
import com.herlauncher.app.model.GlassDockSettings
import com.herlauncher.app.model.HomeHeaderStyle
import com.herlauncher.app.model.LauncherSettings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AtAGlanceWidget(
    weather: WeatherState?,
    showWeather: Boolean,
    showMedia: Boolean = true,
    mediaState: MediaPlaybackState = MediaPlaybackState(),
    headerStyle: HomeHeaderStyle = HomeHeaderStyle.PIXEL_AT_A_GLANCE,
    onTogglePlayPause: () -> Unit = {},
    onSkipNext: () -> Unit = {},
    onOpenPlayer: () -> Unit = {},
    onWallpaperSurface: Boolean,
    modifier: Modifier = Modifier,
    settings: LauncherSettings? = null,
    isDark: Boolean = false,
    wallpaperBackdrop: ImageBitmap? = null,
    blurredBackdrop: ImageBitmap? = null,
    parallaxOffsetPx: Float = 0f
) {
    val context = LocalContext.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            val millisIntoMinute = nowMs % 60_000L
            delay((60_000L - millisIntoMinute).coerceAtLeast(1000L))
        }
    }

    val locale = remember { Locale("ru") }
    val dateLabel = remember(nowMs / 60_000L) {
        SimpleDateFormat("EEE, d MMMM", locale)
            .format(Date(nowMs))
            .replaceFirstChar { it.titlecase(locale) }
    }
    val timeLabel = remember(nowMs / 60_000L) {
        SimpleDateFormat("HH:mm", locale).format(Date(nowMs))
    }

    val nextAlarm = remember(nowMs / 60_000L) {
        runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            val trigger = am?.nextAlarmClock?.triggerTime ?: return@runCatching null
            SimpleDateFormat("HH:mm", locale).format(Date(trigger))
        }.getOrNull()
    }

    val batteryStatus = remember(nowMs / 30_000L) {
        runCatching {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
            pct to charging
        }.getOrNull()
    }

    fun openCalendar() {
        runCatching {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                val cal = Intent(Intent.ACTION_VIEW)
                    .setData(CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(cal)
            }
        }
    }

    fun openAlarms() {
        runCatching {
            context.startActivity(
                Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    val scheme = MaterialTheme.colorScheme
    val glass = settings?.glassDock ?: GlassDockSettings()
    val useCrystal = glass.enabled && (wallpaperBackdrop != null || blurredBackdrop != null)
    val useTwoGlassHeader = glass.enabled && glass.twoGlassEnabled
    val textColor = when {
        useTwoGlassHeader -> if (isDark) Color.White else scheme.onSurface
        onWallpaperSurface -> Color.White
        else -> scheme.onSurface
    }
    val shadow = if (onWallpaperSurface && !useTwoGlassHeader) {
        Shadow(Color.Black.copy(alpha = 0.42f), Offset(0f, 1.5f), 6f)
    } else null

    when (headerStyle) {
        HomeHeaderStyle.COMPACT -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val pillInner: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier
                            .clickable { openCalendar() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (useCrystal && isDark) Color.White else scheme.primary
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (useCrystal && isDark) Color.White.copy(alpha = 0.90f) else scheme.onSurface
                        )
                        if (showWeather && weather != null) {
                            Text(
                                text = "· ${weather.tempCelsius}°",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (useCrystal && isDark) Color.White.copy(alpha = 0.78f) else scheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (useCrystal) {
                    CrystalGlassSurface(
                        shape = CircleShape,
                        cornerRadiusDp = 24f,
                        glass = glass,
                        isDark = isDark,
                        backdrop = wallpaperBackdrop,
                        blurredBackdrop = blurredBackdrop,
                        tintColor = if (isDark) Color(0xFF10131C) else Color.White,
                        elevationDp = 6.dp,
                        parallaxOffsetPx = parallaxOffsetPx
                    ) { pillInner() }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = scheme.surfaceContainerHigh.copy(alpha = 0.68f)
                    ) { pillInner() }
                }

                if (showMedia && mediaState.isActive) {
                    CompactMediaChip(
                        mediaState = mediaState,
                        glass = glass,
                        isDark = isDark,
                        useCrystal = useCrystal,
                        wallpaperBackdrop = wallpaperBackdrop,
                        blurredBackdrop = blurredBackdrop,
                        parallaxOffsetPx = parallaxOffsetPx,
                        onTogglePlayPause = onTogglePlayPause,
                        onOpenPlayer = onOpenPlayer
                    )
                }
            }
        }

        HomeHeaderStyle.EXPRESSIVE_CLOCK -> {
            val headerContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (useTwoGlassHeader) 16.dp else 22.dp,
                            vertical = if (useTwoGlassHeader) 12.dp else 4.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = if (useTwoGlassHeader) 42.sp else 46.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-1.4).sp,
                                shadow = shadow
                            ),
                            color = textColor,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { openAlarms() }
                        )

                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { openCalendar() }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    shadow = shadow
                                ),
                                color = textColor
                            )
                            if (showWeather && weather != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (weather.isClearOrSunny) Icons.Outlined.WbSunny else Icons.Outlined.Cloud,
                                        contentDescription = null,
                                        tint = if (weather.isClearOrSunny) Color(0xFFFFD166) else textColor.copy(alpha = 0.88f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${weather.tempCelsius}° · ${weather.description}",
                                        style = MaterialTheme.typography.labelMedium.copy(shadow = shadow),
                                        color = textColor.copy(alpha = 0.90f)
                                    )
                                }
                            }
                        }
                    }

                    EditorialStatusRow(
                        weather = null,
                        showWeather = false,
                        nextAlarm = nextAlarm,
                        batteryStatus = batteryStatus,
                        showMedia = showMedia,
                        mediaState = mediaState,
                        textColor = textColor,
                        shadow = shadow,
                        glass = glass,
                        isDark = isDark,
                        useCrystal = useCrystal,
                        wallpaperBackdrop = wallpaperBackdrop,
                        blurredBackdrop = blurredBackdrop,
                        parallaxOffsetPx = parallaxOffsetPx,
                        onOpenAlarms = ::openAlarms,
                        onTogglePlayPause = onTogglePlayPause,
                        onOpenPlayer = onOpenPlayer
                    )
                }
            }

            if (useTwoGlassHeader) {
                CrystalGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    cornerRadiusDp = 26f,
                    glass = glass.copy(opacity = (glass.opacity * 0.82f).coerceIn(0.12f, 0.42f)),
                    isDark = isDark,
                    backdrop = wallpaperBackdrop,
                    blurredBackdrop = blurredBackdrop,
                    tintColor = if (isDark) Color(0xFF10131C) else Color.White,
                    elevationDp = 8.dp,
                    parallaxOffsetPx = parallaxOffsetPx,
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) { headerContent() }
            } else {
                Box(modifier = modifier.fillMaxWidth()) { headerContent() }
            }
        }

        HomeHeaderStyle.MEDIA_FOCUS -> {
            val cardContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (useCrystal && isDark) Color.White else scheme.onSurface,
                            modifier = Modifier.clickable { openCalendar() }
                        )
                        if (showWeather && weather != null) {
                            Text(
                                text = "${weather.tempCelsius}° · ${weather.description}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (useCrystal && isDark) Color.White.copy(alpha = 0.82f) else scheme.primary
                            )
                        }
                    }

                    if (showMedia && mediaState.isActive) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenPlayer() }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(scheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                if (mediaState.artwork != null) {
                                    Image(
                                        bitmap = mediaState.artwork,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(36.dp)
                                    )
                                } else {
                                    Icon(
                                        Icons.Outlined.MusicNote,
                                        contentDescription = null,
                                        tint = scheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mediaState.title,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (useCrystal && isDark) Color.White else scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (mediaState.artist.isNotBlank()) {
                                    Text(
                                        text = mediaState.artist,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (useCrystal && isDark) Color.White.copy(alpha = 0.72f) else scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = if (mediaState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    tint = if (useCrystal && isDark) Color.White else scheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = onSkipNext, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = Icons.Outlined.SkipNext,
                                    contentDescription = null,
                                    tint = if (useCrystal && isDark) Color.White.copy(alpha = 0.85f) else scheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
            ) {
                if (useCrystal) {
                    CrystalGlassSurface(
                        shape = RoundedCornerShape(26.dp),
                        cornerRadiusDp = 26f,
                        glass = glass,
                        isDark = isDark,
                        backdrop = wallpaperBackdrop,
                        blurredBackdrop = blurredBackdrop,
                        tintColor = if (isDark) Color(0xFF10131C) else Color.White,
                        elevationDp = 8.dp,
                        parallaxOffsetPx = parallaxOffsetPx,
                        modifier = Modifier.fillMaxWidth()
                    ) { cardContent() }
                } else {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = scheme.surfaceContainerHigh.copy(alpha = 0.74f),
                        modifier = Modifier.fillMaxWidth()
                    ) { cardContent() }
                }
            }
        }

        HomeHeaderStyle.PIXEL_AT_A_GLANCE -> {
            val pixelHeaderInner: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (useTwoGlassHeader) 16.dp else 22.dp,
                            vertical = if (useTwoGlassHeader) 12.dp else 6.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (useTwoGlassHeader) 22.sp else 24.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = (-0.4).sp,
                            shadow = shadow
                        ),
                        color = textColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { openCalendar() }
                            .padding(vertical = 2.dp)
                    )

                    EditorialStatusRow(
                        weather = weather,
                        showWeather = showWeather,
                        nextAlarm = nextAlarm,
                        batteryStatus = batteryStatus,
                        showMedia = showMedia,
                        mediaState = mediaState,
                        textColor = textColor,
                        shadow = shadow,
                        glass = glass,
                        isDark = isDark,
                        useCrystal = useCrystal,
                        wallpaperBackdrop = wallpaperBackdrop,
                        blurredBackdrop = blurredBackdrop,
                        parallaxOffsetPx = parallaxOffsetPx,
                        onOpenAlarms = ::openAlarms,
                        onTogglePlayPause = onTogglePlayPause,
                        onOpenPlayer = onOpenPlayer
                    )
                }
            }

            if (useTwoGlassHeader) {
                CrystalGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    cornerRadiusDp = 24f,
                    glass = glass.copy(opacity = (glass.opacity * 0.82f).coerceIn(0.12f, 0.42f)),
                    isDark = isDark,
                    backdrop = wallpaperBackdrop,
                    blurredBackdrop = blurredBackdrop,
                    tintColor = if (isDark) Color(0xFF10131C) else Color.White,
                    elevationDp = 8.dp,
                    parallaxOffsetPx = parallaxOffsetPx,
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) { pixelHeaderInner() }
            } else {
                Box(modifier = modifier.fillMaxWidth()) { pixelHeaderInner() }
            }
        }
    }
}

@Composable
private fun EditorialStatusRow(
    weather: WeatherState?,
    showWeather: Boolean,
    nextAlarm: String?,
    batteryStatus: Pair<Int, Boolean>?,
    showMedia: Boolean,
    mediaState: MediaPlaybackState,
    textColor: Color,
    shadow: Shadow?,
    glass: GlassDockSettings,
    isDark: Boolean,
    useCrystal: Boolean,
    wallpaperBackdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap?,
    parallaxOffsetPx: Float,
    onOpenAlarms: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val hasInlineInfo = (showWeather && weather != null) ||
        nextAlarm != null ||
        (batteryStatus != null && batteryStatus.second && batteryStatus.first >= 0)
    val hasMedia = showMedia && mediaState.isActive
    if (!hasInlineInfo && !hasMedia) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (hasInlineInfo) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                if (showWeather && weather != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (weather.isClearOrSunny) Icons.Outlined.WbSunny else Icons.Outlined.Cloud,
                            contentDescription = null,
                            tint = if (weather.isClearOrSunny) Color(0xFFFFD166) else textColor.copy(alpha = 0.9f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${weather.tempCelsius}°C · ${weather.description}",
                            style = MaterialTheme.typography.labelLarge.copy(shadow = shadow),
                            color = textColor.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (nextAlarm != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenAlarms)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Alarm,
                            contentDescription = null,
                            tint = textColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = nextAlarm,
                            style = MaterialTheme.typography.labelMedium.copy(shadow = shadow),
                            color = textColor.copy(alpha = 0.86f)
                        )
                    }
                }
                if (batteryStatus != null && batteryStatus.second && batteryStatus.first >= 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BatteryChargingFull,
                            contentDescription = null,
                            tint = Color(0xFF7CE7AC),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${batteryStatus.first}%",
                            style = MaterialTheme.typography.labelMedium.copy(shadow = shadow),
                            color = Color(0xFF9DF2C2)
                        )
                    }
                }
            }
        }

        if (hasMedia) {
            CompactMediaChip(
                mediaState = mediaState,
                glass = glass,
                isDark = isDark,
                useCrystal = useCrystal,
                wallpaperBackdrop = wallpaperBackdrop,
                blurredBackdrop = blurredBackdrop,
                parallaxOffsetPx = parallaxOffsetPx,
                onTogglePlayPause = onTogglePlayPause,
                onOpenPlayer = onOpenPlayer
            )
        }
    }
}

@Composable
private fun CompactMediaChip(
    mediaState: MediaPlaybackState,
    glass: GlassDockSettings,
    isDark: Boolean,
    useCrystal: Boolean,
    wallpaperBackdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap?,
    parallaxOffsetPx: Float,
    onTogglePlayPause: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val inner: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable { onOpenPlayer() }
                .padding(start = 9.dp, end = 10.dp, top = 5.dp, bottom = 5.dp)
        ) {
            Icon(
                imageVector = if (mediaState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = null,
                tint = if (useCrystal && isDark) Color.White else scheme.primary,
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .clickable { onTogglePlayPause() }
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = mediaState.title.take(18),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = if (useCrystal && isDark) Color.White else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (useCrystal) {
        CrystalGlassSurface(
            shape = CircleShape,
            cornerRadiusDp = 18f,
            glass = glass,
            isDark = isDark,
            backdrop = wallpaperBackdrop,
            blurredBackdrop = blurredBackdrop,
            tintColor = if (isDark) Color(0xFF121622) else Color.White,
            elevationDp = 4.dp,
            parallaxOffsetPx = parallaxOffsetPx
        ) { inner() }
    } else {
        Surface(
            shape = CircleShape,
            color = scheme.primaryContainer.copy(alpha = 0.88f)
        ) { inner() }
    }
}
