package com.herlauncher.app.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import com.herlauncher.app.model.LauncherSettings
import com.herlauncher.app.model.ThemeMode

private val PixelShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

private val PixelTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 56.sp,
        lineHeight = 62.sp,
        letterSpacing = (-1.2).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 21.sp,
        lineHeight = 27.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 23.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun resolveIsDark(
    themeMode: ThemeMode,
    darkStartHour: Int = 21,
    darkEndHour: Int = 7
): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SCHEDULE -> {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (darkStartHour > darkEndHour) {
            hour >= darkStartHour || hour < darkEndHour
        } else {
            hour in darkStartHour until darkEndHour
        }
    }
}

@Composable
fun HerLauncherTheme(
    settings: LauncherSettings,
    effectiveSeedArgb: Int,
    content: @Composable (colorScheme: ColorScheme, isDark: Boolean) -> Unit
) {
    val context = LocalContext.current
    val isDark = resolveIsDark(
        themeMode = settings.themeMode,
        darkStartHour = settings.darkScheduleStartHour,
        darkEndHour = settings.darkScheduleEndHour
    )
    val targetScheme = MonetColorEngine.buildColorScheme(
        context = context,
        seedArgb = effectiveSeedArgb,
        style = settings.paletteStyle,
        source = settings.paletteSource,
        isDark = isDark
    )

    val animatedScheme = animateColorScheme(targetScheme)

    MaterialTheme(
        colorScheme = animatedScheme,
        shapes = PixelShapes,
        typography = PixelTypography
    ) {
        content(animatedScheme, isDark)
    }
}

@Composable
private fun animColor(target: Color): Color {
    val color by animateColorAsState(
        targetValue = target,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "monet_color"
    )
    return color
}

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    return target.copy(
        primary = animColor(target.primary),
        onPrimary = animColor(target.onPrimary),
        primaryContainer = animColor(target.primaryContainer),
        onPrimaryContainer = animColor(target.onPrimaryContainer),
        secondary = animColor(target.secondary),
        onSecondary = animColor(target.onSecondary),
        secondaryContainer = animColor(target.secondaryContainer),
        onSecondaryContainer = animColor(target.onSecondaryContainer),
        tertiary = animColor(target.tertiary),
        onTertiary = animColor(target.onTertiary),
        tertiaryContainer = animColor(target.tertiaryContainer),
        onTertiaryContainer = animColor(target.onTertiaryContainer),
        background = animColor(target.background),
        onBackground = animColor(target.onBackground),
        surface = animColor(target.surface),
        onSurface = animColor(target.onSurface),
        surfaceVariant = animColor(target.surfaceVariant),
        onSurfaceVariant = animColor(target.onSurfaceVariant),
        surfaceContainerLowest = animColor(target.surfaceContainerLowest),
        surfaceContainerLow = animColor(target.surfaceContainerLow),
        surfaceContainer = animColor(target.surfaceContainer),
        surfaceContainerHigh = animColor(target.surfaceContainerHigh),
        surfaceContainerHighest = animColor(target.surfaceContainerHighest),
        outline = animColor(target.outline),
        outlineVariant = animColor(target.outlineVariant)
    )
}
