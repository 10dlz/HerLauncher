package com.herlauncher.app.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

data class ExtractedWallpaperPalette(
    val primarySeed: Int,
    val candidateSeeds: List<Int>
)

class WallpaperHelper(private val context: Context) {

    private val customWallpaperFile = File(context.filesDir, "custom_wallpaper.jpg")

    fun getSystemWallpaperSeedColors(): ExtractedWallpaperPalette {
        val fallback = ExtractedWallpaperPalette(
            primarySeed = 0xFF4C8BF5.toInt(),
            candidateSeeds = listOf(0xFF4C8BF5.toInt(), 0xFFD88C9A.toInt(), 0xFFA7C957.toInt(), 0xFF9B89D9.toInt())
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return fallback

        return runCatching {
            val wm = WallpaperManager.getInstance(context)
            val colors = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) ?: return fallback
            val candidates = buildList {
                add(colors.primaryColor.toArgb())
                colors.secondaryColor?.let { add(it.toArgb()) }
                colors.tertiaryColor?.let { add(it.toArgb()) }
            }.distinct()
            if (candidates.isEmpty()) fallback else ExtractedWallpaperPalette(candidates.first(), candidates)
        }.getOrDefault(fallback)
    }

    suspend fun loadSystemWallpaperBitmapIfPermitted(maxDim: Int = 1080): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            val drawable = wm.drawable ?: return@withContext null
            val intrW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxDim
            val intrH = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxDim
            val ratio = (maxDim.toFloat() / maxOf(intrW, intrH).toFloat()).coerceAtMost(1f)
            val targetW = (intrW * ratio).toInt().coerceAtLeast(1)
            val targetH = (intrH * ratio).toInt().coerceAtLeast(1)

            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, targetW, targetH)
            drawable.draw(canvas)
            bmp
        }.getOrNull()
    }

    suspend fun importCustomWallpaperFromUri(uri: Uri, applyAsSystemWallpaper: Boolean): Pair<String, Bitmap>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 1280)
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext null

                val scaled = scaleBitmapDown(ensureSoftwareBitmap(decoded), 1280)
                context.filesDir.listFiles { _, name ->
                    name.startsWith("custom_wallpaper") && name.endsWith(".jpg")
                }?.forEach { oldFile -> runCatching { oldFile.delete() } }

                val destFile = File(context.filesDir, "custom_wallpaper_${System.currentTimeMillis()}.jpg")
                FileOutputStream(destFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                if (applyAsSystemWallpaper) {
                    runCatching {
                        WallpaperManager.getInstance(context).setBitmap(scaled)
                    }
                }
                destFile.absolutePath to scaled
            }.getOrNull()
        }

    fun hasStaticSystemWallpaper(): Boolean {
        return runCatching {
            WallpaperManager.getInstance(context).wallpaperInfo == null
        }.getOrDefault(true)
    }

    suspend fun loadSavedCustomWallpaper(path: String?): Bitmap? = withContext(Dispatchers.IO) {
        val target = path?.let { File(it) } ?: customWallpaperFile
        if (!target.exists()) return@withContext null
        runCatching {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            BitmapFactory.decodeFile(target.absolutePath, opts)?.let { ensureSoftwareBitmap(it) }
        }.getOrNull()
    }

    /**
     * Pre-blurs a downscaled copy of the wallpaper once on a background thread so
     * Glass surfaces never pay a live RenderEffect GPU blur cost at 120Hz.
     */
    suspend fun createPreBlurredBackdrop(source: Bitmap, blurRadiusDp: Float): Bitmap = withContext(Dispatchers.IO) {
        val small = scaleBitmapDown(ensureSoftwareBitmap(source), 360)
        val radius = (blurRadiusDp * 0.65f).toInt().coerceIn(0, 22)
        if (radius <= 0) return@withContext small
        fastBoxBlur(small, radius)
    }

    /**
     * Creates a smooth Monet-derived silk chromatic gradient bitmap used only as an internal
     * glass optical medium when Android restricts reading the raw WallpaperManager bitmap.
     */
    fun createAmbientSilkBackdrop(
        seeds: List<Int>,
        isDark: Boolean,
        width: Int = 540,
        height: Int = 1170
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val primary = seeds.getOrNull(0) ?: 0xFF4C8BF5.toInt()
        val secondary = seeds.getOrNull(1) ?: ColorUtils.blendARGB(primary, 0xFFEC4899.toInt(), 0.45f)
        val tertiary = seeds.getOrNull(2) ?: ColorUtils.blendARGB(primary, 0xFF06B6D4.toInt(), 0.45f)

        val baseTop = if (isDark) ColorUtils.blendARGB(primary, 0xFF0B0E18.toInt(), 0.72f)
        else ColorUtils.blendARGB(primary, 0xFFF4F6FA.toInt(), 0.48f)
        val baseMid = if (isDark) ColorUtils.blendARGB(secondary, 0xFF101322.toInt(), 0.62f)
        else ColorUtils.blendARGB(secondary, 0xFFE9EFF8.toInt(), 0.36f)
        val baseBot = if (isDark) ColorUtils.blendARGB(tertiary, 0xFF090C14.toInt(), 0.68f)
        else ColorUtils.blendARGB(tertiary, 0xFFEEF2FA.toInt(), 0.42f)

        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(baseTop, baseMid, baseBot),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), basePaint)

        fun drawLobe(cx: Float, cy: Float, radius: Float, argb: Int, alpha: Int) {
            val c = ColorUtils.setAlphaComponent(argb, alpha)
            val trans = ColorUtils.setAlphaComponent(argb, 0)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, radius, intArrayOf(c, trans), null, Shader.TileMode.CLAMP)
            }
            canvas.drawCircle(cx, cy, radius, p)
        }

        drawLobe(width * 0.18f, height * 0.24f, width * 0.78f, primary, if (isDark) 150 else 195)
        drawLobe(width * 0.85f, height * 0.46f, width * 0.74f, secondary, if (isDark) 140 else 185)
        drawLobe(width * 0.38f, height * 0.82f, width * 0.86f, tertiary, if (isDark) 160 else 190)
        return bmp
    }

    fun extractSeedsFromBitmap(bitmap: Bitmap): ExtractedWallpaperPalette {
        val sample = scaleBitmapDown(ensureSoftwareBitmap(bitmap), 128)
        val palette = Palette.from(sample).maximumColorCount(12).generate()
        val candidates = buildList {
            palette.vibrantSwatch?.rgb?.let { add(it) }
            palette.dominantSwatch?.rgb?.let { add(it) }
            palette.mutedSwatch?.rgb?.let { add(it) }
            palette.lightVibrantSwatch?.rgb?.let { add(it) }
            palette.darkVibrantSwatch?.rgb?.let { add(it) }
        }.distinct()
        val primary = candidates.firstOrNull() ?: 0xFF4C8BF5.toInt()
        return ExtractedWallpaperPalette(
            primarySeed = primary,
            candidateSeeds = if (candidates.isEmpty()) listOf(primary) else candidates
        )
    }

    private fun ensureSoftwareBitmap(bmp: Bitmap): Bitmap {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == Bitmap.Config.HARDWARE) {
            bmp.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bmp
        }
    }

    private fun calculateInSampleSize(w: Int, h: Int, reqMax: Int): Int {
        var inSampleSize = 1
        val maxSide = max(w, h)
        if (maxSide > reqMax) {
            while ((maxSide / inSampleSize) > reqMax) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, nw, nh, true)
    }

    private fun fastBoxBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)

        // Two-pass separable box blur produces smooth Gaussian-like frosted backdrop
        repeat(2) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOff = y * w
                for (x in 0 until w) {
                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    var count = 0
                    val xStart = (x - radius).coerceAtLeast(0)
                    val xEnd = (x + radius).coerceAtMost(w - 1)
                    for (kx in xStart..xEnd) {
                        val c = pix[rowOff + kx]
                        rSum += (c shr 16) and 0xFF
                        gSum += (c shr 8) and 0xFF
                        bSum += c and 0xFF
                        count++
                    }
                    tmp[rowOff + x] = (0xFF shl 24) or ((rSum / count) shl 16) or ((gSum / count) shl 8) or (bSum / count)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                for (y in 0 until h) {
                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    var count = 0
                    val yStart = (y - radius).coerceAtLeast(0)
                    val yEnd = (y + radius).coerceAtMost(h - 1)
                    for (ky in yStart..yEnd) {
                        val c = tmp[ky * w + x]
                        rSum += (c shr 16) and 0xFF
                        gSum += (c shr 8) and 0xFF
                        bSum += c and 0xFF
                        count++
                    }
                    pix[y * w + x] = (0xFF shl 24) or ((rSum / count) shl 16) or ((gSum / count) shl 8) or (bSum / count)
                }
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pix, 0, w, 0, 0, w, h)
        }
    }
}
