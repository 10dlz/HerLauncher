package com.herlauncher.app.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.herlauncher.app.model.PaletteSource
import com.herlauncher.app.model.PaletteStyle
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates authentic Material You (Material 3) ColorSchemes using perceptual OKLCH tonal math.
 * Produces tinted surfaces, containers, and expressive accents matching Google Pixel Android 13+.
 */
object MonetColorEngine {

    fun buildColorScheme(
        context: Context,
        seedArgb: Int,
        style: PaletteStyle,
        source: PaletteSource,
        isDark: Boolean
    ): ColorScheme {
        if (source == PaletteSource.WALLPAPER_SYSTEM &&
            style == PaletteStyle.TONAL_SPOT &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            return if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        return generateFromSeed(seedArgb, style, isDark)
    }

    fun generateFromSeed(
        seedArgb: Int,
        style: PaletteStyle,
        isDark: Boolean
    ): ColorScheme {
        val (_, baseC, baseH) = argbToOklch(seedArgb)

        val primaryHue = baseH
        val secondaryHue: Float
        val tertiaryHue: Float
        val primaryChroma: Float
        val secondaryChroma: Float
        val tertiaryChroma: Float
        val neutralChroma: Float
        val neutralVarChroma: Float

        when (style) {
            PaletteStyle.TONAL_SPOT -> {
                secondaryHue = primaryHue
                tertiaryHue = (primaryHue + 60f) % 360f
                primaryChroma = max(baseC, 0.11f).coerceAtMost(0.155f)
                secondaryChroma = 0.048f
                tertiaryChroma = 0.075f
                neutralChroma = 0.012f
                neutralVarChroma = 0.022f
            }
            PaletteStyle.VIBRANT -> {
                secondaryHue = (primaryHue + 18f) % 360f
                tertiaryHue = (primaryHue + 60f) % 360f
                primaryChroma = max(baseC * 1.15f, 0.15f).coerceAtMost(0.20f)
                secondaryChroma = 0.085f
                tertiaryChroma = 0.11f
                neutralChroma = 0.016f
                neutralVarChroma = 0.028f
            }
            PaletteStyle.PASTEL -> {
                secondaryHue = (primaryHue + 24f) % 360f
                tertiaryHue = (primaryHue + 54f) % 360f
                primaryChroma = 0.088f
                secondaryChroma = 0.052f
                tertiaryChroma = 0.065f
                neutralChroma = 0.014f
                neutralVarChroma = 0.020f
            }
            PaletteStyle.EXPRESSIVE -> {
                secondaryHue = (primaryHue + 120f) % 360f
                tertiaryHue = (primaryHue + 210f) % 360f
                primaryChroma = max(baseC, 0.135f).coerceAtMost(0.18f)
                secondaryChroma = 0.075f
                tertiaryChroma = 0.105f
                neutralChroma = 0.015f
                neutralVarChroma = 0.026f
            }
            PaletteStyle.MONOCHROME -> {
                secondaryHue = primaryHue
                tertiaryHue = primaryHue
                primaryChroma = 0f
                secondaryChroma = 0f
                tertiaryChroma = 0f
                neutralChroma = 0f
                neutralVarChroma = 0f
            }
        }

        val errorHue = 26f
        val errorChroma = if (style == PaletteStyle.MONOCHROME) 0.02f else 0.16f

        return if (!isDark) {
            lightColorScheme(
                primary = tone(primaryHue, primaryChroma, 0.48f),
                onPrimary = Color.White,
                primaryContainer = tone(primaryHue, primaryChroma * 0.85f, 0.90f),
                onPrimaryContainer = tone(primaryHue, primaryChroma * 0.95f, 0.24f),
                inversePrimary = tone(primaryHue, primaryChroma * 0.85f, 0.80f),
                secondary = tone(secondaryHue, secondaryChroma, 0.50f),
                onSecondary = Color.White,
                secondaryContainer = tone(secondaryHue, secondaryChroma * 0.9f, 0.90f),
                onSecondaryContainer = tone(secondaryHue, secondaryChroma, 0.25f),
                tertiary = tone(tertiaryHue, tertiaryChroma, 0.50f),
                onTertiary = Color.White,
                tertiaryContainer = tone(tertiaryHue, tertiaryChroma * 0.9f, 0.90f),
                onTertiaryContainer = tone(tertiaryHue, tertiaryChroma, 0.24f),
                background = tone(primaryHue, neutralChroma, 0.985f),
                onBackground = tone(primaryHue, neutralChroma, 0.18f),
                surface = tone(primaryHue, neutralChroma, 0.985f),
                onSurface = tone(primaryHue, neutralChroma, 0.18f),
                surfaceVariant = tone(primaryHue, neutralVarChroma, 0.91f),
                onSurfaceVariant = tone(primaryHue, neutralVarChroma, 0.40f),
                surfaceTint = tone(primaryHue, primaryChroma, 0.48f),
                inverseSurface = tone(primaryHue, neutralChroma, 0.25f),
                inverseOnSurface = tone(primaryHue, neutralChroma, 0.95f),
                error = tone(errorHue, errorChroma, 0.50f),
                onError = Color.White,
                errorContainer = tone(errorHue, errorChroma * 0.7f, 0.92f),
                onErrorContainer = tone(errorHue, errorChroma, 0.26f),
                outline = tone(primaryHue, neutralVarChroma, 0.56f),
                outlineVariant = tone(primaryHue, neutralVarChroma, 0.82f),
                scrim = Color.Black,
                surfaceBright = tone(primaryHue, neutralChroma, 0.99f),
                surfaceDim = tone(primaryHue, neutralChroma, 0.89f),
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = tone(primaryHue, neutralChroma, 0.965f),
                surfaceContainer = tone(primaryHue, neutralChroma, 0.945f),
                surfaceContainerHigh = tone(primaryHue, neutralChroma, 0.925f),
                surfaceContainerHighest = tone(primaryHue, neutralChroma, 0.905f)
            )
        } else {
            darkColorScheme(
                primary = tone(primaryHue, primaryChroma * 0.88f, 0.82f),
                onPrimary = tone(primaryHue, primaryChroma, 0.27f),
                primaryContainer = tone(primaryHue, primaryChroma * 0.9f, 0.36f),
                onPrimaryContainer = tone(primaryHue, primaryChroma * 0.85f, 0.92f),
                inversePrimary = tone(primaryHue, primaryChroma, 0.48f),
                secondary = tone(secondaryHue, secondaryChroma * 0.95f, 0.80f),
                onSecondary = tone(secondaryHue, secondaryChroma, 0.27f),
                secondaryContainer = tone(secondaryHue, secondaryChroma, 0.36f),
                onSecondaryContainer = tone(secondaryHue, secondaryChroma * 0.9f, 0.90f),
                tertiary = tone(tertiaryHue, tertiaryChroma * 0.9f, 0.82f),
                onTertiary = tone(tertiaryHue, tertiaryChroma, 0.27f),
                tertiaryContainer = tone(tertiaryHue, tertiaryChroma, 0.36f),
                onTertiaryContainer = tone(tertiaryHue, tertiaryChroma * 0.9f, 0.90f),
                background = tone(primaryHue, neutralChroma, 0.16f),
                onBackground = tone(primaryHue, neutralChroma, 0.92f),
                surface = tone(primaryHue, neutralChroma, 0.16f),
                onSurface = tone(primaryHue, neutralChroma, 0.92f),
                surfaceVariant = tone(primaryHue, neutralVarChroma, 0.34f),
                onSurfaceVariant = tone(primaryHue, neutralVarChroma, 0.80f),
                surfaceTint = tone(primaryHue, primaryChroma * 0.88f, 0.82f),
                inverseSurface = tone(primaryHue, neutralChroma, 0.91f),
                inverseOnSurface = tone(primaryHue, neutralChroma, 0.24f),
                error = tone(errorHue, errorChroma * 0.75f, 0.82f),
                onError = tone(errorHue, errorChroma, 0.25f),
                errorContainer = tone(errorHue, errorChroma, 0.35f),
                onErrorContainer = tone(errorHue, errorChroma * 0.75f, 0.92f),
                outline = tone(primaryHue, neutralVarChroma, 0.60f),
                outlineVariant = tone(primaryHue, neutralVarChroma, 0.36f),
                scrim = Color.Black,
                surfaceBright = tone(primaryHue, neutralChroma, 0.31f),
                surfaceDim = tone(primaryHue, neutralChroma, 0.16f),
                surfaceContainerLowest = tone(primaryHue, neutralChroma, 0.12f),
                surfaceContainerLow = tone(primaryHue, neutralChroma, 0.19f),
                surfaceContainer = tone(primaryHue, neutralChroma, 0.215f),
                surfaceContainerHigh = tone(primaryHue, neutralChroma, 0.25f),
                surfaceContainerHighest = tone(primaryHue, neutralChroma, 0.285f)
            )
        }
    }

    /**
     * Produces a vivid Pixel-style accent banner color (like Android 13 Settings top banner).
     */
    fun bannerContainerColor(scheme: ColorScheme, isDark: Boolean): Color {
        return if (isDark) scheme.primary else scheme.primaryContainer
    }

    fun onBannerContainerColor(scheme: ColorScheme, isDark: Boolean): Color {
        return if (isDark) scheme.onPrimary else scheme.onPrimaryContainer
    }

    private fun tone(hueDeg: Float, chroma: Float, lightness: Float): Color {
        // Binary search chroma down until inside sRGB gamut so hues stay clean and clip-free.
        var c = chroma.coerceAtLeast(0f)
        val rad = Math.toRadians(hueDeg.toDouble())
        val cosH = cos(rad).toFloat()
        val sinH = sin(rad).toFloat()

        repeat(10) {
            val rgb = oklchToLinearRgb(lightness, c, cosH, sinH)
            if (rgb[0] in 0f..1f && rgb[1] in 0f..1f && rgb[2] in 0f..1f) {
                return linearRgbToColor(rgb[0], rgb[1], rgb[2])
            }
            c *= 0.82f
        }
        val clamped = oklchToLinearRgb(lightness, c, cosH, sinH)
        return linearRgbToColor(
            clamped[0].coerceIn(0f, 1f),
            clamped[1].coerceIn(0f, 1f),
            clamped[2].coerceIn(0f, 1f)
        )
    }

    private fun oklchToLinearRgb(l: Float, c: Float, cosH: Float, sinH: Float): FloatArray {
        val a = c * cosH
        val b = c * sinH
        val l_ = l + 0.39633778f * a + 0.21580376f * b
        val m_ = l - 0.105561346f * a - 0.06385417f * b
        val s_ = l - 0.08948418f * a - 1.2914855f * b

        val l3 = l_ * l_ * l_
        val m3 = m_ * m_ * m_
        val s3 = s_ * s_ * s_

        val r = +4.0767417f * l3 - 3.3077116f * m3 + 0.23096994f * s3
        val g = -1.268438f * l3 + 2.6097574f * m3 - 0.34131938f * s3
        val bl = -0.0041960863f * l3 - 0.7034186f * m3 + 1.7076147f * s3
        return floatArrayOf(r, g, bl)
    }

    private fun linearRgbToColor(r: Float, g: Float, b: Float): Color {
        return Color(
            red = linearToSrgb(r),
            green = linearToSrgb(g),
            blue = linearToSrgb(b),
            alpha = 1f
        )
    }

    private fun argbToOklch(argb: Int): Triple<Float, Float, Float> {
        val color = Color(argb)
        val r = srgbToLinear(color.red)
        val g = srgbToLinear(color.green)
        val b = srgbToLinear(color.blue)

        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)

        val bigL = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s
        val a = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
        val okB = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s

        val c = sqrt(a * a + okB * okB)
        var h = Math.toDegrees(atan2(okB.toDouble(), a.toDouble())).toFloat()
        if (h < 0f) h += 360f
        return Triple(bigL, c, h)
    }

    private fun srgbToLinear(v: Float): Float =
        if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)

    private fun linearToSrgb(v: Float): Float {
        val clamped = v.coerceIn(0f, 1f)
        return if (clamped <= 0.0031308f) {
            12.92f * clamped
        } else {
            1.055f * clamped.pow(1f / 2.4f) - 0.055f
        }
    }

    fun schemeSignature(scheme: ColorScheme, isDark: Boolean): String {
        return "${scheme.primaryContainer.toArgb()}_${scheme.onPrimaryContainer.toArgb()}_${scheme.surfaceContainerHighest.toArgb()}_$isDark"
    }
}
