package com.herlauncher.app.icons

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.alpha
import androidx.core.graphics.blue
import androidx.core.graphics.green
import androidx.core.graphics.red
import com.herlauncher.app.data.IconPackRepository
import com.herlauncher.app.model.AppInfo
import com.herlauncher.app.model.IconShape
import com.herlauncher.app.model.IconThemeMode
import com.herlauncher.app.theme.MonetColorEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class IconEngine(
    private val context: Context,
    private val iconPackRepository: IconPackRepository
) {
    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val cache = LruCache<String, ImageBitmap>(320)
    private val renderGate = Semaphore(permits = 3)

    fun clearCache() {
        cache.evictAll()
    }

    fun buildCacheKey(
        appKey: String,
        iconShape: IconShape,
        iconThemeMode: IconThemeMode,
        activeIconPack: String?,
        customIconUri: String?,
        colorScheme: ColorScheme,
        isDark: Boolean,
        sizePx: Int = 128
    ): String {
        val signature = MonetColorEngine.schemeSignature(colorScheme, isDark)
        return "$appKey|${iconShape.name}|${iconThemeMode.name}|${activeIconPack.orEmpty()}|${customIconUri.orEmpty()}|$signature|$sizePx"
    }

    fun getCachedIcon(cacheKey: String): ImageBitmap? = cache.get(cacheKey)

    suspend fun loadIconBitmap(
        app: AppInfo,
        iconShape: IconShape,
        iconThemeMode: IconThemeMode,
        activeIconPack: String?,
        customIconUri: String?,
        colorScheme: ColorScheme,
        isDark: Boolean,
        sizePx: Int = 128
    ): ImageBitmap = withContext(Dispatchers.IO) {
        val cacheKey = buildCacheKey(
            appKey = app.key,
            iconShape = iconShape,
            iconThemeMode = iconThemeMode,
            activeIconPack = activeIconPack,
            customIconUri = customIconUri,
            colorScheme = colorScheme,
            isDark = isDark,
            sizePx = sizePx
        )
        cache.get(cacheKey)?.let { return@withContext it }

        renderGate.withPermit {
            cache.get(cacheKey)?.let { return@withPermit it }

            val bgColor = colorScheme.primaryContainer.toArgb()
            val fgColor = colorScheme.onPrimaryContainer.toArgb()
            val fallbackPlateColor = colorScheme.surfaceContainerHigh.toArgb()

            val bitmap = runCatching {
                renderIconInternal(
                    app = app,
                    iconShape = iconShape,
                    iconThemeMode = iconThemeMode,
                    activeIconPack = activeIconPack,
                    customIconUri = customIconUri,
                    bgColor = bgColor,
                    fgColor = fgColor,
                    fallbackPlateColor = fallbackPlateColor,
                    sizePx = sizePx
                )
            }.getOrElse {
                renderFallbackLetterIcon(app.label, iconShape, bgColor, fgColor, sizePx)
            }

            val imageBitmap = bitmap.asImageBitmap()
            cache.put(cacheKey, imageBitmap)
            imageBitmap
        }
    }

    suspend fun prewarmIcons(
        apps: List<AppInfo>,
        iconShape: IconShape,
        iconThemeMode: IconThemeMode,
        activeIconPack: String?,
        customIcons: Map<String, String>,
        colorScheme: ColorScheme,
        isDark: Boolean
    ) = withContext(Dispatchers.IO) {
        for ((index, app) in apps.withIndex()) {
            loadIconBitmap(
                app = app,
                iconShape = iconShape,
                iconThemeMode = iconThemeMode,
                activeIconPack = activeIconPack,
                customIconUri = customIcons[app.key],
                colorScheme = colorScheme,
                isDark = isDark,
                sizePx = 128
            )
            if (index % 6 == 0) yield()
        }
    }

    private fun renderIconInternal(
        app: AppInfo,
        iconShape: IconShape,
        iconThemeMode: IconThemeMode,
        activeIconPack: String?,
        customIconUri: String?,
        bgColor: Int,
        fgColor: Int,
        fallbackPlateColor: Int,
        sizePx: Int
    ): Bitmap {
        if (!customIconUri.isNullOrBlank()) {
            loadBitmapFromUri(customIconUri, sizePx)?.let { customBmp ->
                return clipBitmapToShape(customBmp, iconShape, sizePx)
            }
        }

        if (!activeIconPack.isNullOrBlank()) {
            val packDrawable = iconPackRepository.getDrawableForComponent(activeIconPack, app.componentName)
            if (packDrawable != null) {
                return if (iconThemeMode == IconThemeMode.FORCE_MATERIAL_YOU) {
                    renderSmartMonochrome(packDrawable, isAdaptiveLayer = false, iconShape, bgColor, fgColor, sizePx)
                } else {
                    renderOriginalDrawable(packDrawable, iconShape, fallbackPlateColor, sizePx)
                }
            }
        }

        val rawDrawable = runCatching {
            val info = launcherApps.resolveActivity(
                Intent().setComponent(app.componentName),
                app.userHandle
            )
            info?.getIcon(0) ?: context.packageManager.getActivityIcon(app.componentName)
        }.getOrElse {
            runCatching { context.packageManager.getApplicationIcon(app.packageName) }
                .getOrElse { context.packageManager.defaultActivityIcon }
        }

        if (iconThemeMode != IconThemeMode.ORIGINAL && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (rawDrawable is AdaptiveIconDrawable) {
                val monochrome = runCatching { rawDrawable.monochrome }.getOrNull()
                if (monochrome != null) {
                    return renderNativeMonochrome(monochrome, iconShape, bgColor, fgColor, sizePx)
                }
            }
        }

        if (iconThemeMode == IconThemeMode.FORCE_MATERIAL_YOU) {
            val layerDrawable = if (rawDrawable is AdaptiveIconDrawable) {
                rawDrawable.foreground ?: rawDrawable
            } else {
                rawDrawable
            }
            return renderSmartMonochrome(
                drawable = layerDrawable,
                isAdaptiveLayer = rawDrawable is AdaptiveIconDrawable && rawDrawable.foreground != null,
                iconShape = iconShape,
                bgColor = bgColor,
                fgColor = fgColor,
                sizePx = sizePx
            )
        }

        return renderOriginalDrawable(rawDrawable, iconShape, fallbackPlateColor, sizePx)
    }

    private fun renderNativeMonochrome(
        monochrome: Drawable,
        iconShape: IconShape,
        bgColor: Int,
        fgColor: Int,
        sizePx: Int
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val clipPath = IconShapeHelper.createAndroidPath(iconShape, sizePx.toFloat())
        canvas.clipPath(clipPath)
        canvas.drawColor(bgColor)

        val inset = (sizePx * 0.25f).toInt()
        val copy = monochrome.constantState?.newDrawable()?.mutate() ?: monochrome.mutate()
        copy.colorFilter = PorterDuffColorFilter(fgColor, PorterDuff.Mode.SRC_IN)
        copy.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
        copy.draw(canvas)
        return out
    }

    private fun renderSmartMonochrome(
        drawable: Drawable,
        isAdaptiveLayer: Boolean,
        iconShape: IconShape,
        bgColor: Int,
        fgColor: Int,
        sizePx: Int
    ): Bitmap {
        val sample = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val sampleCanvas = Canvas(sample)
        val copy = drawable.constantState?.newDrawable()?.mutate() ?: drawable.mutate()

        if (isAdaptiveLayer) {
            val extra = (sizePx * 0.25f).toInt()
            copy.setBounds(-extra, -extra, sizePx + extra, sizePx + extra)
        } else {
            val pad = (sizePx * 0.16f).toInt()
            copy.setBounds(pad, pad, sizePx - pad, sizePx - pad)
        }
        copy.draw(sampleCanvas)

        val pixels = IntArray(sizePx * sizePx)
        sample.getPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        sample.recycle()

        var transparentCount = 0
        var opaqueCount = 0
        var edgeLumSum = 0f
        var edgeSamples = 0
        val centerMin = (sizePx * 0.18f).toInt()
        val centerMax = (sizePx * 0.82f).toInt()

        for (y in 0 until sizePx step 2) {
            for (x in 0 until sizePx step 2) {
                val p = pixels[y * sizePx + x]
                val a = p.alpha
                if (a < 36) {
                    transparentCount++
                } else {
                    opaqueCount++
                    if (x < centerMin || x > centerMax || y < centerMin || y > centerMax) {
                        edgeLumSum += luminance(p)
                        edgeSamples++
                    }
                }
            }
        }

        val totalSampled = (transparentCount + opaqueCount).coerceAtLeast(1)
        val opaqueRatio = opaqueCount.toFloat() / totalSampled.toFloat()
        val avgEdgeLum = if (edgeSamples > 0) edgeLumSum / edgeSamples else 0.5f

        var minLum = 1f
        var maxLum = 0f
        if (opaqueCount > 0) {
            for (i in pixels.indices step 4) {
                val p = pixels[i]
                if (p.alpha > 48) {
                    val l = luminance(p)
                    if (l < minLum) minLum = l
                    if (l > maxLum) maxLum = l
                }
            }
        }
        val lumSpan = maxLum - minLum
        val isOpaqueBadgeWithSymbol = opaqueRatio > 0.50f && lumSpan > 0.22f

        val fgR = Color.red(fgColor)
        val fgG = Color.green(fgColor)
        val fgB = Color.blue(fgColor)

        for (i in pixels.indices) {
            val p = pixels[i]
            val a = p.alpha
            if (a < 16) {
                pixels[i] = 0
                continue
            }

            val outAlpha = if (isOpaqueBadgeWithSymbol) {
                val l = luminance(p)
                val contrastFromEdge = abs(l - avgEdgeLum)
                val normalized = ((contrastFromEdge - 0.12f) / 0.42f).coerceIn(0f, 1f)
                val shaped = if (normalized > 0.18f) {
                    (0.28f + normalized * 0.72f).coerceIn(0f, 1f)
                } else {
                    0.14f
                }
                (a * shaped).toInt().coerceIn(0, 255)
            } else if (lumSpan > 0.45f && opaqueRatio > 0.30f) {
                val l = luminance(p)
                val factor = (0.45f + 0.55f * (1f - abs(l - avgEdgeLum) * 0.3f)).coerceIn(0.45f, 1f)
                (a * factor).toInt().coerceIn(0, 255)
            } else {
                a
            }
            pixels[i] = Color.argb(outAlpha, fgR, fgG, fgB)
        }

        val glyphBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        glyphBitmap.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)

        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.clipPath(IconShapeHelper.createAndroidPath(iconShape, sizePx.toFloat()))
        canvas.drawColor(bgColor)
        canvas.drawBitmap(glyphBitmap, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        glyphBitmap.recycle()
        return out
    }

    private fun renderOriginalDrawable(
        drawable: Drawable,
        iconShape: IconShape,
        fallbackPlateColor: Int,
        sizePx: Int
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.clipPath(IconShapeHelper.createAndroidPath(iconShape, sizePx.toFloat()))

        val copy = drawable.constantState?.newDrawable()?.mutate() ?: drawable.mutate()
        if (copy is AdaptiveIconDrawable) {
            val extra = (sizePx * 0.25f).toInt()
            copy.background?.let { bg ->
                bg.setBounds(-extra, -extra, sizePx + extra, sizePx + extra)
                bg.draw(canvas)
            } ?: canvas.drawColor(fallbackPlateColor)
            copy.foreground?.let { fg ->
                fg.setBounds(-extra, -extra, sizePx + extra, sizePx + extra)
                fg.draw(canvas)
            }
        } else {
            canvas.drawColor(fallbackPlateColor)
            val pad = (sizePx * 0.14f).toInt()
            copy.setBounds(pad, pad, sizePx - pad, sizePx - pad)
            copy.draw(canvas)
        }
        return out
    }

    private fun renderFallbackLetterIcon(
        label: String,
        iconShape: IconShape,
        bgColor: Int,
        fgColor: Int,
        sizePx: Int
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.clipPath(IconShapeHelper.createAndroidPath(iconShape, sizePx.toFloat()))
        canvas.drawColor(bgColor)

        val letter = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            textSize = sizePx * 0.44f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val yPos = (sizePx / 2f) - ((paint.descent() + paint.ascent()) / 2f)
        canvas.drawText(letter, sizePx / 2f, yPos, paint)
        return out
    }

    private fun clipBitmapToShape(src: Bitmap, iconShape: IconShape, sizePx: Int): Bitmap {
        val safeSrc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && src.config == Bitmap.Config.HARDWARE) {
            src.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            src
        }
        val scale = max(sizePx.toFloat() / safeSrc.width.coerceAtLeast(1), sizePx.toFloat() / safeSrc.height.coerceAtLeast(1))
        val scaledW = (safeSrc.width * scale).toInt().coerceAtLeast(sizePx)
        val scaledH = (safeSrc.height * scale).toInt().coerceAtLeast(sizePx)
        val scaled = Bitmap.createScaledBitmap(safeSrc, scaledW, scaledH, true)

        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawPath(IconShapeHelper.createAndroidPath(iconShape, sizePx.toFloat()), maskPaint)

        val srcLeft = (scaledW - sizePx) / 2
        val srcTop = (scaledH - sizePx) / 2
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(
            scaled,
            Rect(srcLeft, srcTop, srcLeft + sizePx, srcTop + sizePx),
            Rect(0, 0, sizePx, sizePx),
            paint
        )
        if (scaled !== safeSrc) scaled.recycle()
        return out
    }

    private fun loadBitmapFromUri(uriStr: String, targetSize: Int): Bitmap? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            if (uriStr.startsWith("/")) {
                val raw = BitmapFactory.decodeFile(uriStr, opts) ?: return null
                return downscaleIfNeeded(raw, targetSize)
            }
            val uri = Uri.parse(uriStr)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream, null, opts) ?: return null
                downscaleIfNeeded(raw, targetSize)
            }
        }.getOrNull()
    }

    private fun downscaleIfNeeded(raw: Bitmap, targetSize: Int): Bitmap {
        val minSide = min(raw.width, raw.height).coerceAtLeast(1)
        val ratio = targetSize.toFloat() / minSide.toFloat()
        return if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * ratio).toInt().coerceAtLeast(1),
                (raw.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            raw
        }
    }

    suspend fun copyCustomIconToStorage(appKey: String, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "custom_icons").apply { mkdirs() }
            val file = File(dir, "${appKey.hashCode()}.png")
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@withContext null
            val scaled = downscaleIfNeeded(decoded, 192)
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            file.absolutePath
        }.getOrNull()
    }

    private fun luminance(argb: Int): Float {
        return (0.2126f * argb.red + 0.7152f * argb.green + 0.0722f * argb.blue) / 255f
    }
}
