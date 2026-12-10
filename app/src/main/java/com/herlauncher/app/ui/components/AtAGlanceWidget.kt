package com.herlauncher.app.ui.components

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.data.MediaPlaybackState
import com.herlauncher.app.data.WeatherState
import com.herlauncher.app.model.HomeHeaderStyle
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val locale = remember { Locale("ru") }
    val dateLabel = remember(nowMs / 60_000L) {
        val raw = SimpleDateFormat("EEEE, d MMM", locale).format(Date(nowMs))
        raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }
    val timeLabel = remember(nowMs / 60_000L) {
        SimpleDateFormat("HH:mm", locale).format(Date(nowMs))
    }

    val nextAlarm = remember(nowMs / 60_000L) {
        runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val trigger = am.nextAlarmClock?.triggerTime ?: return@runCatching null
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

    val textColor = if (onWallpaperSurface) Color.White else MaterialTheme.colorScheme.onSurface
    val shadow = if (onWallpaperSurface) {
        Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), 5f)
    } else null
    val scheme = MaterialTheme.colorScheme

    when (headerStyle) {
        HomeHeaderStyle.COMPACT -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh.copy(alpha = 0.62f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { openCalendar() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.primary
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onSurface
                        )
                        if (showWeather && weather != null) {
                            Text(
                                text = "${weather.tempCelsius}°",
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (showMedia && mediaState.isActive) {
                    CompactMediaChip(
                        mediaState = mediaState,
                        onTogglePlayPause = onTogglePlayPause,
                        onOpenPlayer = onOpenPlayer
                    )
                }
            }
        }

        HomeHeaderStyle.EXPRESSIVE_CLOCK -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Medium,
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
                                fontWeight = FontWeight.Medium,
                                shadow = shadow
                            ),
                            color = textColor
                        )
                        if (showWeather && weather != null) {
                            Text(
                                text = "${weather.tempCelsius}°C · ${weather.description}",
                                style = MaterialTheme.typography.labelMedium.copy(shadow = shadow),
                                color = textColor.copy(alpha = 0.88f)
                            )
                        }
                    }
                }

                StatusChipsRow(
                    weather = null,
                    showWeather = false,
                    nextAlarm = nextAlarm,
                    batteryStatus = batteryStatus,
                    showMedia = showMedia,
                    mediaState = mediaState,
                    onOpenAlarms = ::openAlarms,
                    onTogglePlayPause = onTogglePlayPause,
                    onOpenPlayer = onOpenPlayer,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        HomeHeaderStyle.MEDIA_FOCUS -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Normal,
                            shadow = shadow
                        ),
                        color = textColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { openCalendar() }
                    )
                    if (showWeather && weather != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHigh.copy(alpha = 0.62f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (weather.isClearOrSunny) Icons.Outlined.WbSunny else Icons.Outlined.Cloud,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${weather.tempCelsius}°C",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurface
                            )
                        }
                    }
                }

                if (showMedia && mediaState.isActive) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = scheme.surfaceContainerHigh.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                            .clickable { onOpenPlayer() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(scheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                if (mediaState.artwork != null) {
                                    Image(
                                        bitmap = mediaState.artwork,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(34.dp)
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
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (mediaState.artist.isNotBlank()) {
                                    Text(
                                        text = mediaState.artist,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = if (mediaState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = onSkipNext, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = Icons.Outlined.SkipNext,
                                    contentDescription = null,
                                    tint = scheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        HomeHeaderStyle.PIXEL_AT_A_GLANCE -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 6.dp)
            ) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Normal,
                        shadow = shadow
                    ),
                    color = textColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { openCalendar() }
                        .padding(vertical = 2.dp)
                )

                StatusChipsRow(
                    weather = weather,
                    showWeather = showWeather,
                    nextAlarm = nextAlarm,
                    batteryStatus = batteryStatus,
                    showMedia = showMedia,
                    mediaState = mediaState,
                    onOpenAlarms = ::openAlarms,
                    onTogglePlayPause = onTogglePlayPause,
                    onOpenPlayer = onOpenPlayer,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusChipsRow(
    weather: WeatherState?,
    showWeather: Boolean,
    nextAlarm: String?,
    batteryStatus: Pair<Int, Boolean>?,
    showMedia: Boolean,
    mediaState: MediaPlaybackState,
    onOpenAlarms: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.horizontalScroll(rememberScrollState())
    ) {
        AnimatedVisibility(visible = showWeather && weather != null, enter = fadeIn(), exit = fadeOut()) {
            weather?.let { w ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.58f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = if (w.isClearOrSunny) Icons.Outlined.WbSunny else Icons.Outlined.Cloud,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "${w.tempCelsius}°C · ${w.description}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (nextAlarm != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.58f))
                    .clickable { onOpenAlarms() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Alarm,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = nextAlarm,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (batteryStatus != null && batteryStatus.second && batteryStatus.first >= 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BatteryChargingFull,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "${batteryStatus.first}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        if (showMedia && mediaState.isActive) {
            CompactMediaChip(
                mediaState = mediaState,
                onTogglePlayPause = onTogglePlayPause,
                onOpenPlayer = onOpenPlayer
            )
        }
    }
}

@Composable
private fun CompactMediaChip(
    mediaState: MediaPlaybackState,
    onTogglePlayPause: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(scheme.primaryContainer.copy(alpha = 0.88f))
            .clickable { onOpenPlayer() }
            .padding(start = 8.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
    ) {
        Icon(
            imageVector = if (mediaState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
            contentDescription = null,
            tint = scheme.onPrimaryContainer,
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .clickable { onTogglePlayPause() }
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = mediaState.title.take(20),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
