package com.herlauncher.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herlauncher.app.model.GlassDockSettings
import com.herlauncher.app.model.GlassStyle
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Thick optical Liquid Glass lens shader (Android 13 / API 33+):
 * SDF rounded rect with cylindrical meniscus (`shift = maxShift * (1 - sqrt(1 - x^2))`),
 * bezel ≈ half panel height, 40dp max shift, near-zero blur,
 * visible edge-only RGB dispersion (0.85x / 1.0x / 1.15x of shift),
 * <=5% tint, and thin bright top-left & bottom-right specular rim.
 */
private const val LIQUID_CRYSTAL_CARD_AGSL = """
uniform shader composable;
uniform float2 size;
uniform float cornerRadius;
uniform float bezelPx;
uniform float maxShiftPx;
uniform float blurPx;
uniform float rimPx;
uniform float maxChromaPx;
uniform float4 tintColor;
uniform float rimEnabled;
uniform float hasBackdrop;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 sdfNormal(float2 p, float2 b, float r) {
    float2 eps = float2(1.5, 0.0);
    float dx = sdRoundBox(p + eps.xy, b, r) - sdRoundBox(p - eps.xy, b, r);
    float dy = sdRoundBox(p + eps.yx, b, r) - sdRoundBox(p - eps.yx, b, r);
    return normalize(float2(dx, dy) + float2(1e-5, 0.0));
}

half4 sampleBlur(float2 coord, float r) {
    float2 hi = max(size - float2(1.0), float2(1.0));
    float2 c = clamp(coord, float2(0.0), hi);
    if (r <= 0.25) return composable.eval(c);
    float d = r * 0.7071;
    half4 acc = composable.eval(c) * 0.20;
    acc += composable.eval(clamp(coord + float2(r, 0.0), float2(0.0), hi)) * 0.11;
    acc += composable.eval(clamp(coord - float2(r, 0.0), float2(0.0), hi)) * 0.11;
    acc += composable.eval(clamp(coord + float2(0.0, r), float2(0.0), hi)) * 0.11;
    acc += composable.eval(clamp(coord - float2(0.0, r), float2(0.0), hi)) * 0.11;
    acc += composable.eval(clamp(coord + float2(d, d), float2(0.0), hi)) * 0.09;
    acc += composable.eval(clamp(coord + float2(-d, d), float2(0.0), hi)) * 0.09;
    acc += composable.eval(clamp(coord + float2(d, -d), float2(0.0), hi)) * 0.09;
    acc += composable.eval(clamp(coord + float2(-d, -d), float2(0.0), hi)) * 0.09;
    return acc;
}

half4 main(float2 fragCoord) {
    if (size.x <= 2.0 || size.y <= 2.0) {
        return composable.eval(fragCoord);
    }

    float2 hs = size * 0.5;
    float r = clamp(cornerRadius, 1.0, min(hs.x, hs.y));
    float2 p = fragCoord - hs;
    float d = sdRoundBox(p, hs, r);
    if (d > 1.0) {
        return half4(0.0);
    }

    float inside = 1.0 - smoothstep(-1.0, 1.0, d);
    float depth = max(0.0, -d);
    float2 n = sdfNormal(p, hs, r);

    float effBezel = max(min(bezelPx, min(size.x, size.y) * 0.5), 1.0);
    float x = 1.0 - clamp(depth / effBezel, 0.0, 1.0);
    float arc = 1.0 - sqrt(max(0.0, 1.0 - x * x));
    float shift = maxShiftPx * (arc * arc);

    // Chromatic aberration ONLY where glass bends (shift > 0):
    // sample R, G, B at 0.85, 1.0, 1.15 of primary radial shift.
    float spread = maxChromaPx > 0.01 ? 0.15 : 0.0;
    float2 boundsMax = max(size - float2(0.5), float2(0.5));
    float2 coordR = clamp(fragCoord - n * (shift * (1.0 - spread)), float2(0.5), boundsMax);
    float2 coordG = clamp(fragCoord - n * shift, float2(0.5), boundsMax);
    float2 coordB = clamp(fragCoord - n * (shift * (1.0 + spread)), float2(0.5), boundsMax);

    half4 colR = blurPx > 0.25 ? sampleBlur(coordR, blurPx) : composable.eval(coordR);
    half4 colG = blurPx > 0.25 ? sampleBlur(coordG, blurPx) : composable.eval(coordG);
    half4 colB = blurPx > 0.25 ? sampleBlur(coordB, blurPx) : composable.eval(coordB);
    float3 rgb = float3(colR.r, colG.g, colB.b);

    float tintAlpha = clamp(tintColor.a, 0.0, 0.45);
    rgb = mix(rgb, tintColor.rgb, tintAlpha);

    if (rimEnabled > 0.5 && rimPx > 0.0) {
        float rimBand = (1.0 - smoothstep(0.0, rimPx, depth)) * inside;
        float diag = (-n.x - n.y) * 0.70710678;
        float topLeft = pow(clamp(diag, 0.0, 1.0), 2.2);
        float botRight = pow(clamp(-diag, 0.0, 1.0), 2.2);
        float rimLight = clamp((0.06 + topLeft * 0.80 + botRight * 0.70) * rimBand, 0.0, 0.90);
        rgb = mix(rgb, float3(1.0), rimLight);
    }

    return half4(clamp(rgb, 0.0, 1.0), inside);
}
"""

/**
 * AGSL Liquid Glass refractive lens + metaball stretch shader (Android 13 / API 33+).
 * Used by LiquidGlassSegmentedBar, Search/Cat droplet bridge, and drag magnification lens.
 */
private const val LIQUID_LENS_AGSL = """
uniform shader composable;
uniform float2 size;
uniform float2 lensCenter;
uniform float2 lensHalfSize;
uniform float activeAmount;
uniform float refraction;
uniform float chromatic;
uniform float isDark;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 sdfLensNormal(float2 rel, float2 b, float r) {
    float2 eps = float2(1.8, 0.0);
    float dx = sdRoundBox(rel + eps.xy, b, r) - sdRoundBox(rel - eps.xy, b, r);
    float dy = sdRoundBox(rel + eps.yx, b, r) - sdRoundBox(rel - eps.yx, b, r);
    return normalize(float2(dx, dy) + float2(1e-5, 0.0));
}

half4 main(float2 fragCoord) {
    if (activeAmount <= 0.01 || size.x <= 1.0 || size.y <= 1.0) {
        return composable.eval(fragCoord);
    }

    float2 hs = max(lensHalfSize, float2(4.0));
    float radius = min(hs.x, hs.y);
    float2 rel = fragCoord - lensCenter;
    float d = sdRoundBox(rel, hs, radius);

    if (d > 2.5) {
        return composable.eval(fragCoord);
    }

    float inside = 1.0 - smoothstep(-1.5, 1.5, d);
    float depth = max(0.0, -d);
    float meniscus = exp(-depth / max(8.0, radius * 0.44)) * inside;
    float2 n = sdfLensNormal(rel, hs, radius);

    float centerPull = -0.052 * activeAmount * refraction * (1.0 - meniscus);
    float2 edgeOffset = n * meniscus * (18.0 * refraction * activeAmount);
    float2 hi = max(size - float2(1.0), float2(1.0));
    float2 baseCoord = clamp(fragCoord + rel * centerPull - edgeOffset, float2(0.0), hi);

    // Subtle edge-only RGB shift (no fake cyan/amber rainbow overlays)
    float spread = meniscus * 0.20 * activeAmount * chromatic;
    float2 dispVec = edgeOffset * spread;

    half4 colR = composable.eval(clamp(baseCoord + dispVec, float2(0.0), hi));
    half4 colG = composable.eval(baseCoord);
    half4 colB = composable.eval(clamp(baseCoord - dispVec, float2(0.0), hi));

    float3 rgb = float3(colR.r, colG.g, colB.b);

    float rim = (1.0 - smoothstep(0.0, 2.6, depth)) * inside;
    float diag = (-n.x - n.y) * 0.70710678;
    float topLeft = pow(clamp(diag, 0.0, 1.0), 2.2);
    float botRight = pow(clamp(-diag, 0.0, 1.0), 2.2);
    float spec = rim * (0.08 + topLeft * 0.62 + botRight * 0.45) * activeAmount;

    rgb = clamp(mix(rgb, float3(1.0), clamp(spec, 0.0, 0.65)), 0.0, 1.0);
    return half4(rgb * colG.a, colG.a);
}
"""

/**
 * Unified AGSL optical Liquid Glass + Smooth-Min (drop coalescence) shader (API 33+):
 * Combines the dock panel and circular/stretched search button via one unified SDF (`sminPoly`),
 * applying identical physical lens refraction (`bezel` ≈ half panel height, `maxShift = 40dp`,
 * `0.85 / 1.0 / 1.15` RGB edge-only dispersion, ~0 blur, <=5% tint, crisp top-left & bottom-right rim).
 */
private const val LIQUID_METABALL_BRIDGE_AGSL = """
uniform shader composable;
uniform float2 size;
uniform float4 pillRect;    // left, top, right, bottom (px)
uniform float4 orbCenterR;  // cx, cy, fallbackR, mergeSmoothKPx (px)
uniform float2 orbRadii;    // rx, ry (px)
uniform float pillCornerRadius;
uniform float bezelPx;
uniform float maxShiftPx;
uniform float blurPx;
uniform float rimPx;
uniform float maxChromaPx;
uniform float4 tintColor;
uniform float rimEnabled;
uniform float hasBackdrop;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float sdEllipseApprox(float2 p, float2 r) {
    float2 sr = max(r, float2(1.0));
    float2 np = p / sr;
    float k0 = length(np);
    if (k0 < 1e-4) return -min(sr.x, sr.y);
    float k1 = length(p / (sr * sr));
    return k0 * (k0 - 1.0) / max(k1, 1e-4);
}

float sminPoly(float a, float b, float k) {
    if (k <= 0.05) return min(a, b);
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float sdDual(float2 frag) {
    float2 pCenter = (pillRect.xy + pillRect.zw) * 0.5;
    float2 pHalf = max((pillRect.zw - pillRect.xy) * 0.5, float2(1.0));
    float r = min(pillCornerRadius, min(pHalf.x, pHalf.y));
    float dPill = sdRoundBox(frag - pCenter, pHalf, r);
    float2 activeR = max(orbRadii, float2(max(orbCenterR.z, 1.0)));
    float dOrb = sdEllipseApprox(frag - orbCenterR.xy, activeR);
    return sminPoly(dPill, dOrb, orbCenterR.w);
}

half4 main(float2 fragCoord) {
    if (size.x <= 2.0 || size.y <= 2.0) return half4(0.0);
    float d = sdDual(fragCoord);
    if (d > 1.5) return half4(0.0);

    float inside = 1.0 - smoothstep(-1.0, 1.0, d);
    float depth = max(0.0, -d);
    float2 eps = float2(1.0, 0.0);
    float2 grad = float2(
        sdDual(fragCoord + eps.xy) - sdDual(fragCoord - eps.xy),
        sdDual(fragCoord + eps.yx) - sdDual(fragCoord - eps.yx)
    ) / (2.0 * eps.x);
    float gradLen = length(grad);
    float2 n = gradLen > 1e-4 ? (grad / gradLen) : float2(0.0, -1.0);
    float saddleFade = smoothstep(0.0, 0.45, gradLen);

    float2 pHalf = max((pillRect.zw - pillRect.xy) * 0.5, float2(1.0));
    float2 activeR = max(orbRadii, float2(max(orbCenterR.z, 1.0)));
    float effBezel = max(min(bezelPx, min(pHalf.y, min(activeR.x, activeR.y))), 1.0);
    float x = 1.0 - clamp(depth / effBezel, 0.0, 1.0);
    float arc = 1.0 - sqrt(max(0.0, 1.0 - x * x));
    float shift = maxShiftPx * (arc * arc) * saddleFade;

    float tintAlpha = clamp(tintColor.a, 0.0, 0.05);
    float3 rgb = tintColor.rgb;
    float rimContrib = 0.0;

    if (hasBackdrop > 0.5) {
        // Chromatic aberration ONLY where glass bends (shift > 0):
        // sample R, G, B at 0.85, 1.0, 1.15 of primary radial shift.
        float spread = maxChromaPx > 0.01 ? 0.15 : 0.0;
        float2 boundsMax = max(size - float2(0.5), float2(0.5));
        float2 coordR = clamp(fragCoord - n * (shift * (1.0 - spread)), float2(0.5), boundsMax);
        float2 coordG = clamp(fragCoord - n * shift, float2(0.5), boundsMax);
        float2 coordB = clamp(fragCoord - n * (shift * (1.0 + spread)), float2(0.5), boundsMax);

        half4 colR = composable.eval(coordR);
        half4 colG = composable.eval(coordG);
        half4 colB = composable.eval(coordB);
        rgb = float3(colR.r, colG.g, colB.b);
        rgb = mix(rgb, tintColor.rgb, tintAlpha);
    }

    if (rimEnabled > 0.5 && rimPx > 0.0) {
        float rimBand = (1.0 - smoothstep(0.0, rimPx, depth)) * inside;
        float diag = (-n.x - n.y) * 0.70710678;
        float topLeft = pow(clamp(diag, 0.0, 1.0), 2.2);
        float botRight = pow(clamp(-diag, 0.0, 1.0), 2.2);
        rimContrib = clamp((0.06 + topLeft * 0.80 + botRight * 0.70) * rimBand, 0.0, 0.90);
        rgb = mix(rgb, float3(1.0), rimContrib);
    }

    float outAlpha = hasBackdrop > 0.5
        ? inside
        : clamp(max(tintAlpha, rimContrib), 0.0, 0.92) * inside;
    return half4(clamp(rgb, 0.0, 1.0) * outAlpha, outAlpha);
}
"""

private object CheckerboardCache {
    @Volatile
    private var cachedCellPx: Int = -1
    @Volatile
    private var cachedShader: BitmapShader? = null
    private val localMatrix = Matrix()
    private val fillPaint = Paint().apply { isFilterBitmap = false }

    fun draw(canvas: android.graphics.Canvas, width: Float, height: Float, originX: Float, originY: Float, cellPx: Int) {
        var shader = cachedShader
        if (shader == null || cachedCellPx != cellPx) {
            synchronized(this) {
                if (cachedShader == null || cachedCellPx != cellPx) {
                    val tileSide = cellPx * 2
                    val tile = Bitmap.createBitmap(tileSide, tileSide, Bitmap.Config.ARGB_8888)
                    val c = android.graphics.Canvas(tile)
                    val p = Paint()
                    p.color = 0xFFE7ECF2.toInt()
                    c.drawRect(0f, 0f, tileSide.toFloat(), tileSide.toFloat(), p)
                    p.color = 0xFF232934.toInt()
                    c.drawRect(cellPx.toFloat(), 0f, tileSide.toFloat(), cellPx.toFloat(), p)
                    c.drawRect(0f, cellPx.toFloat(), cellPx.toFloat(), tileSide.toFloat(), p)
                    p.color = 0x40141820
                    p.strokeWidth = 1f
                    c.drawLine(0f, 0f, tileSide.toFloat(), 0f, p)
                    c.drawLine(0f, cellPx.toFloat(), tileSide.toFloat(), cellPx.toFloat(), p)
                    c.drawLine(0f, 0f, 0f, tileSide.toFloat(), p)
                    c.drawLine(cellPx.toFloat(), 0f, cellPx.toFloat(), tileSide.toFloat(), p)
                    shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                    cachedShader = shader
                    cachedCellPx = cellPx
                } else {
                    shader = cachedShader
                }
            }
        }
        val activeShader = shader ?: return
        synchronized(fillPaint) {
            localMatrix.setTranslate(-originX, -originY)
            activeShader.setLocalMatrix(localMatrix)
            fillPaint.shader = activeShader
            canvas.drawRect(0f, 0f, width, height, fillPaint)
        }
    }
}

/**
 * Draws a coordinate-aligned debug checkerboard across this canvas matching [windowBounds]
 * in a single GPU-repeated BitmapShader draw call so panning/scrolling stays 60-120fps.
 */
fun DrawScope.drawDebugCheckerboard(
    windowBounds: Rect,
    cellSizePx: Float
) {
    if (cellSizePx <= 1f || size.width <= 0f || size.height <= 0f) return
    val cellPx = cellSizePx.roundToInt().coerceIn(4, 256)
    CheckerboardCache.draw(
        canvas = drawContext.canvas.nativeCanvas,
        width = size.width,
        height = size.height,
        originX = windowBounds.left,
        originY = windowBounds.top,
        cellPx = cellPx
    )
}

/**
 * Draws a screen-aligned crop of [backdrop] into this node's coordinate space so any floating
 * glass surface bends & refracts the exact pixels of the wallpaper directly behind it.
 */
internal fun DrawScope.drawScreenAlignedWallpaper(
    backdrop: ImageBitmap,
    windowBounds: Rect,
    screenWidthPx: Float,
    screenHeightPx: Float,
    parallaxOffsetPx: Float = 0f,
    backdropScaleFactor: Float = 1f
) {
    if (screenWidthPx <= 1f || screenHeightPx <= 1f || backdrop.width <= 0 || backdrop.height <= 0) return
    val scale = max(
        screenWidthPx / backdrop.width.toFloat(),
        screenHeightPx / backdrop.height.toFloat()
    ) * backdropScaleFactor.coerceIn(1f, 1.3f)
    val drawnW = backdrop.width * scale
    val drawnH = backdrop.height * scale
    val originX = (screenWidthPx - drawnW) * 0.5f - parallaxOffsetPx
    val originY = (screenHeightPx - drawnH) * 0.5f
    val dstOffset = IntOffset(
        x = (originX - windowBounds.left).roundToInt(),
        y = (originY - windowBounds.top).roundToInt()
    )
    drawImage(
        image = backdrop,
        dstOffset = dstOffset,
        dstSize = IntSize(drawnW.roundToInt().coerceAtLeast(1), drawnH.roundToInt().coerceAtLeast(1))
    )
}

/**
 * Thick refractive glass surface.
 * Measures exact screen coordinates so it bends underlying pixels (debug checkerboard or real
 * wallpaper) along the 20dp SDF bezel while keeping child icons sharp on top.
 */
@Composable
fun CrystalGlassSurface(
    shape: Shape,
    cornerRadiusDp: Float,
    glass: GlassDockSettings,
    isDark: Boolean,
    backdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap? = null,
    tintColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    elevationDp: Dp = 10.dp,
    parallaxOffsetPx: Float = 0f,
    enableTouchRefraction: Boolean = false,
    forceEnableGlass: Boolean = false,
    debugCheckerboard: Boolean = false,
    opticalPanelMode: Boolean = false,
    backdropScaleFactor: Float = 1f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val hostView = LocalView.current
    val isGlassActive = forceEnableGlass || glass.enabled
    val isLiquid = isGlassActive && glass.style == GlassStyle.LIQUID

    var windowBounds by remember { mutableStateOf(Rect.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    val crystalShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_CRYSTAL_CARD_AGSL) }.getOrNull()
        } else null
    }

    val screenW = hostView.rootView?.width?.takeIf { it > 0 }?.toFloat()
        ?: hostView.resources.displayMetrics.widthPixels.toFloat()
    val screenH = hostView.rootView?.height?.takeIf { it > 0 }?.toFloat()
        ?: hostView.resources.displayMetrics.heightPixels.toFloat()

    val mediumBitmap = if (isLiquid) (backdrop ?: blurredBackdrop) else (blurredBackdrop ?: backdrop)
    val hasVisualBackdrop = debugCheckerboard || mediumBitmap != null

    val cornerPx = with(density) { cornerRadiusDp.dp.toPx() }
    val bezelPx = with(density) { (if (opticalPanelMode) 48.dp else 18.dp).toPx() }
    val maxShiftPx = with(density) { (if (opticalPanelMode) 40.dp else 16.dp).toPx() }
    val blurPx = if (opticalPanelMode) 0f else with(density) { (if (isLiquid) 1.5.dp else 6.dp).toPx() }
    val rimPx = with(density) { 1.3.dp.toPx() }
    val maxChromaPx = with(density) { 1.dp.toPx() } * glass.chromaticDispersion.coerceIn(0f, 1f)
    val clampedTintAlpha = if (opticalPanelMode) {
        if (!isGlassActive) 0.05f else tintColor.alpha.coerceIn(0f, 0.05f).let { if (it <= 0.005f) 0.04f else it }
    } else if (!hasVisualBackdrop) {
        max(tintColor.alpha, glass.opacity).coerceIn(0.20f, 0.44f)
    } else {
        (tintColor.alpha.takeIf { it > 0.02f } ?: glass.opacity).coerceIn(0.10f, 0.30f)
    }
    val cellSizePx = with(density) { 16.dp.toPx() }

    val cachedRenderEffect = remember(
        crystalShader,
        isGlassActive,
        isLiquid,
        boxSize,
        cornerPx,
        bezelPx,
        maxShiftPx,
        blurPx,
        rimPx,
        maxChromaPx,
        tintColor,
        clampedTintAlpha,
        glass.borderGlow
    ) {
        when {
            isGlassActive && isLiquid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                crystalShader != null && boxSize.width > 2 && boxSize.height > 2 -> {
                runCatching {
                    crystalShader.setFloatUniform("size", boxSize.width.toFloat(), boxSize.height.toFloat())
                    crystalShader.setFloatUniform("cornerRadius", cornerPx)
                    crystalShader.setFloatUniform("bezelPx", bezelPx)
                    crystalShader.setFloatUniform("maxShiftPx", maxShiftPx)
                    crystalShader.setFloatUniform("blurPx", blurPx)
                    crystalShader.setFloatUniform("rimPx", rimPx)
                    crystalShader.setFloatUniform("maxChromaPx", maxChromaPx)
                    crystalShader.setFloatUniform(
                        "tintColor",
                        tintColor.red,
                        tintColor.green,
                        tintColor.blue,
                        clampedTintAlpha
                    )
                    crystalShader.setFloatUniform("rimEnabled", if (glass.borderGlow) 1f else 0f)
                    RenderEffect
                        .createRuntimeShaderEffect(crystalShader, "composable")
                        .asComposeRenderEffect()
                }.getOrNull()
            }
            isGlassActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx >= 1f -> {
                runCatching {
                    RenderEffect
                        .createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                        .asComposeRenderEffect()
                }.getOrNull()
            }
            else -> null
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInWindow()
                if (bounds != windowBounds) windowBounds = bounds
            }
            .onSizeChanged { if (it != boxSize) boxSize = it }
            .clip(shape)
    ) {
        val effectModifier = if (cachedRenderEffect != null) {
            Modifier.graphicsLayer { renderEffect = cachedRenderEffect }
        } else Modifier

        Box(
            modifier = Modifier
                .matchParentSize()
                .then(effectModifier)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (debugCheckerboard && windowBounds != Rect.Zero) {
                    drawDebugCheckerboard(windowBounds = windowBounds, cellSizePx = cellSizePx)
                } else if (mediumBitmap != null && windowBounds != Rect.Zero) {
                    drawScreenAlignedWallpaper(
                        backdrop = mediumBitmap,
                        windowBounds = windowBounds,
                        screenWidthPx = screenW,
                        screenHeightPx = screenH,
                        parallaxOffsetPx = parallaxOffsetPx,
                        backdropScaleFactor = backdropScaleFactor
                    )
                } else {
                    drawRect(color = tintColor.copy(alpha = clampedTintAlpha))
                }

                // On Android < 13 (or FROSTED style), overlay simple flat tint
                if (hasVisualBackdrop && (!isLiquid || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)) {
                    drawRect(color = tintColor.copy(alpha = clampedTintAlpha))
                }
            }
        }

        if (!opticalPanelMode && !hasVisualBackdrop && glass.borderGlow) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(
                        width = 0.8.dp,
                        color = (if (isDark) Color.White else Color.White).copy(alpha = if (isDark) 0.22f else 0.45f),
                        shape = shape
                    )
            )
        }

        content()
    }
}

/**
 * Unified metaball glass canvas layer for [pillBounds] + [orbBounds].
 * Physically merges panel & circular search button via one `sminPoly` SDF and applies the
 * exact thick optical refraction + RGB dispersion on Android 13+, or simple blur + tint below.
 */
@Composable
fun LiquidMetaballBridgeBackdrop(
    pillBounds: Rect,
    orbBounds: Rect,
    mergeAmountPx: Float,
    glass: GlassDockSettings,
    isDark: Boolean,
    backdrop: ImageBitmap?,
    containerBounds: Rect,
    parallaxOffsetPx: Float = 0f,
    modifier: Modifier = Modifier,
    cornerRadiusDp: Float = 36f,
    blurredBackdrop: ImageBitmap? = null,
    tintColor: Color = if (isDark) Color(0xFF10131C).copy(alpha = 0.04f) else Color.White.copy(alpha = 0.04f),
    debugCheckerboard: Boolean = false,
    backdropScaleFactor: Float = 1f
) {
    val hostView = LocalView.current
    val density = LocalDensity.current
    val screenW = hostView.rootView?.width?.takeIf { it > 0 }?.toFloat()
        ?: hostView.resources.displayMetrics.widthPixels.toFloat()
    val screenH = hostView.rootView?.height?.takeIf { it > 0 }?.toFloat()
        ?: hostView.resources.displayMetrics.heightPixels.toFloat()

    var localSize by remember { mutableStateOf(IntSize.Zero) }
    val bridgeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_METABALL_BRIDGE_AGSL) }.getOrNull()
        } else null
    }

    if (pillBounds.isEmpty ||
        orbBounds.isEmpty ||
        containerBounds == Rect.Zero
    ) {
        return
    }
    val hasVisualBackdrop = debugCheckerboard || backdrop != null || blurredBackdrop != null

    val pillCornerPx = with(density) { cornerRadiusDp.dp.toPx() }
    val bezelPx = with(density) { 48.dp.toPx() }
    val maxShiftPx = with(density) { 40.dp.toPx() }
    val blurPx = 0f
    val fallbackBlurPx = with(density) { 3.dp.toPx() }
    val rimPx = with(density) { 1.3.dp.toPx() }
    val maxChromaPx = with(density) { 1.dp.toPx() } * glass.chromaticDispersion.coerceIn(0f, 1f)
    val clampedTintAlpha = tintColor.alpha.coerceIn(0f, 0.05f).let {
        if (it <= 0.005f) 0.04f else it
    }
    val cellSizePx = with(density) { 16.dp.toPx() }

    val relPillLeft = pillBounds.left - containerBounds.left
    val relPillTop = pillBounds.top - containerBounds.top
    val relPillRight = pillBounds.right - containerBounds.left
    val relPillBottom = pillBounds.bottom - containerBounds.top
    val orbCx = orbBounds.center.x - containerBounds.left
    val orbCy = orbBounds.center.y - containerBounds.top
    val orbR = minOf(orbBounds.width, orbBounds.height) * 0.5f

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && bridgeShader != null) {
        val safeMerge = mergeAmountPx.coerceAtLeast(0f)
        val cachedBridgeEffect = remember(
            bridgeShader,
            localSize,
            relPillLeft,
            relPillTop,
            relPillRight,
            relPillBottom,
            orbCx,
            orbCy,
            orbR,
            safeMerge,
            pillCornerPx,
            bezelPx,
            maxShiftPx,
            blurPx,
            rimPx,
            maxChromaPx,
            tintColor,
            clampedTintAlpha,
            glass.borderGlow,
            hasVisualBackdrop
        ) {
            if (localSize.width > 2 && localSize.height > 2) {
                runCatching {
                    bridgeShader.setFloatUniform(
                        "size",
                        localSize.width.toFloat(),
                        localSize.height.toFloat()
                    )
                    bridgeShader.setFloatUniform(
                        "pillRect",
                        relPillLeft,
                        relPillTop,
                        relPillRight,
                        relPillBottom
                    )
                    bridgeShader.setFloatUniform(
                        "orbCenterR",
                        orbCx,
                        orbCy,
                        orbR,
                        safeMerge
                    )
                    bridgeShader.setFloatUniform("orbRadii", orbR, orbR)
                    bridgeShader.setFloatUniform("pillCornerRadius", pillCornerPx)
                    bridgeShader.setFloatUniform("bezelPx", bezelPx)
                    bridgeShader.setFloatUniform("maxShiftPx", maxShiftPx)
                    bridgeShader.setFloatUniform("blurPx", blurPx)
                    bridgeShader.setFloatUniform("rimPx", rimPx)
                    bridgeShader.setFloatUniform("maxChromaPx", maxChromaPx)
                    bridgeShader.setFloatUniform(
                        "tintColor",
                        tintColor.red,
                        tintColor.green,
                        tintColor.blue,
                        clampedTintAlpha
                    )
                    bridgeShader.setFloatUniform("rimEnabled", if (glass.borderGlow) 1f else 0f)
                    bridgeShader.setFloatUniform("hasBackdrop", if (hasVisualBackdrop) 1f else 0f)
                    RenderEffect
                        .createRuntimeShaderEffect(bridgeShader, "composable")
                        .asComposeRenderEffect()
                }.getOrNull()
            } else null
        }

        Canvas(
            modifier = modifier
                .onSizeChanged { if (it != localSize) localSize = it }
                .let { baseMod ->
                    if (cachedBridgeEffect != null) {
                        baseMod.graphicsLayer { renderEffect = cachedBridgeEffect }
                    } else baseMod
                }
        ) {
            if (debugCheckerboard) {
                drawDebugCheckerboard(windowBounds = containerBounds, cellSizePx = cellSizePx)
            } else if (backdrop != null) {
                drawScreenAlignedWallpaper(
                    backdrop = backdrop,
                    windowBounds = containerBounds,
                    screenWidthPx = screenW,
                    screenHeightPx = screenH,
                    parallaxOffsetPx = parallaxOffsetPx,
                    backdropScaleFactor = backdropScaleFactor
                )
            }
        }
    } else {
        // Android < 13 fallback: simple blur + <=5% tint clipped to capsule + circle
        val fallbackBmp = blurredBackdrop ?: backdrop
        val cachedBlurFallback = remember(fallbackBlurPx) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    RenderEffect
                        .createBlurEffect(fallbackBlurPx, fallbackBlurPx, Shader.TileMode.CLAMP)
                        .asComposeRenderEffect()
                }.getOrNull()
            } else null
        }
        val fallbackBlurMod = if (cachedBlurFallback != null) {
            Modifier.graphicsLayer { renderEffect = cachedBlurFallback }
        } else Modifier

        Canvas(modifier = modifier.then(fallbackBlurMod)) {
            val clipShapePath = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = relPillLeft,
                        top = relPillTop,
                        right = relPillRight,
                        bottom = relPillBottom,
                        cornerRadius = CornerRadius(pillCornerPx, pillCornerPx)
                    )
                )
                addOval(
                    Rect(
                        left = orbCx - orbR,
                        top = orbCy - orbR,
                        right = orbCx + orbR,
                        bottom = orbCy + orbR
                    )
                )
            }
            clipPath(clipShapePath) {
                if (debugCheckerboard) {
                    drawDebugCheckerboard(windowBounds = containerBounds, cellSizePx = cellSizePx)
                } else if (fallbackBmp != null) {
                    drawScreenAlignedWallpaper(
                        backdrop = fallbackBmp,
                        windowBounds = containerBounds,
                        screenWidthPx = screenW,
                        screenHeightPx = screenH,
                        parallaxOffsetPx = parallaxOffsetPx,
                        backdropScaleFactor = backdropScaleFactor
                    )
                }
                drawRect(color = tintColor.copy(alpha = clampedTintAlpha))
            }
        }
    }
}

/**
 * 120fps zero-recomposition live metaball optical glass dock layer.
 * Uses lambdas read strictly inside graphicsLayer so dragging/bouncing the dock panel and search
 * button stretches, moves, and coalesces smoothly without recomposing the Compose tree.
 */
@Composable
fun LiveLiquidMetaballDockBackdrop(
    pillWindowBounds: () -> Rect,
    orbWindowCenter: () -> Offset,
    orbRadiiPx: () -> Size,
    mergeAmountPx: () -> Float,
    glass: GlassDockSettings,
    isDark: Boolean,
    backdrop: ImageBitmap?,
    blurredBackdrop: ImageBitmap? = null,
    parallaxOffsetPx: Float = 0f,
    cornerRadiusDp: Float = 30f,
    tintColor: Color = if (isDark) Color(0xFF10131C).copy(alpha = 0.04f) else Color.White.copy(alpha = 0.04f),
    debugCheckerboard: Boolean = false,
    backdropScaleFactor: Float = 1f,
    modifier: Modifier = Modifier
) {
    val hostView = LocalView.current
    val density = LocalDensity.current
    val screenW = hostView.rootView?.width?.takeIf { it > 0 }?.toFloat()
        ?: hostView.resources.displayMetrics.widthPixels.toFloat()
    val screenH = hostView.rootView?.height?.takeIf { it > 0 }?.toFloat()
        ?: hostView.resources.displayMetrics.heightPixels.toFloat()

    var canvasWindowBounds by remember { mutableStateOf(Rect.Zero) }
    var localSize by remember { mutableStateOf(IntSize.Zero) }
    val bridgeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_METABALL_BRIDGE_AGSL) }.getOrNull()
        } else null
    }

    val hasVisualBackdrop = debugCheckerboard || backdrop != null || blurredBackdrop != null
    val pillCornerPx = with(density) { cornerRadiusDp.dp.toPx() }
    val bezelPx = with(density) { 48.dp.toPx() }
    val maxShiftPx = with(density) { 40.dp.toPx() }
    val blurPx = 0f
    val fallbackBlurPx = with(density) { 3.dp.toPx() }
    val rimPx = with(density) { 1.3.dp.toPx() }
    val maxChromaPx = with(density) { 1.dp.toPx() } * glass.chromaticDispersion.coerceIn(0f, 1f)
    val clampedTintAlpha = tintColor.alpha.coerceIn(0f, 0.05f).let {
        if (it <= 0.005f) 0.04f else it
    }
    val cellSizePx = with(density) { 16.dp.toPx() }

    val bleedHPx = with(density) { 14.dp.roundToPx() }
    val bleedTopPx = with(density) { 120.dp.roundToPx() }
    val bleedBottomPx = with(density) { 16.dp.roundToPx() }

    val bleedModifier = modifier.layout { measurable, constraints ->
        val expanded = Constraints(
            minWidth = (constraints.minWidth + bleedHPx * 2).coerceAtLeast(0),
            maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + bleedHPx * 2 else Constraints.Infinity,
            minHeight = (constraints.minHeight + bleedTopPx + bleedBottomPx).coerceAtLeast(0),
            maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight + bleedTopPx + bleedBottomPx else Constraints.Infinity
        )
        val placeable = measurable.measure(expanded)
        val layoutW = (placeable.width - bleedHPx * 2).coerceAtLeast(0)
        val layoutH = (placeable.height - bleedTopPx - bleedBottomPx).coerceAtLeast(0)
        layout(layoutW, layoutH) {
            placeable.place(-bleedHPx, -bleedTopPx)
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && bridgeShader != null) {
        Canvas(
            modifier = bleedModifier
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInWindow()
                    val sz = coords.size
                    val b = Rect(pos.x, pos.y, pos.x + sz.width, pos.y + sz.height)
                    if (b != canvasWindowBounds) canvasWindowBounds = b
                }
                .onSizeChanged { if (it != localSize) localSize = it }
                .graphicsLayer {
                    val winB = canvasWindowBounds
                    val pWin = pillWindowBounds()
                    val oCtrWin = orbWindowCenter()
                    val oRad = orbRadiiPx()
                    val kPx = mergeAmountPx().coerceAtLeast(0f)
                    if (localSize.width > 2 &&
                        localSize.height > 2 &&
                        winB != Rect.Zero &&
                        !pWin.isEmpty &&
                        oRad.width > 1f
                    ) {
                        runCatching {
                            bridgeShader.setFloatUniform(
                                "size",
                                localSize.width.toFloat(),
                                localSize.height.toFloat()
                            )
                            bridgeShader.setFloatUniform(
                                "pillRect",
                                pWin.left - winB.left,
                                pWin.top - winB.top,
                                pWin.right - winB.left,
                                pWin.bottom - winB.top
                            )
                            bridgeShader.setFloatUniform(
                                "orbCenterR",
                                oCtrWin.x - winB.left,
                                oCtrWin.y - winB.top,
                                min(oRad.width, oRad.height),
                                kPx
                            )
                            bridgeShader.setFloatUniform("orbRadii", oRad.width, oRad.height)
                            bridgeShader.setFloatUniform("pillCornerRadius", pillCornerPx)
                            bridgeShader.setFloatUniform("bezelPx", bezelPx)
                            bridgeShader.setFloatUniform("maxShiftPx", maxShiftPx)
                            bridgeShader.setFloatUniform("blurPx", blurPx)
                            bridgeShader.setFloatUniform("rimPx", rimPx)
                            bridgeShader.setFloatUniform("maxChromaPx", maxChromaPx)
                            bridgeShader.setFloatUniform(
                                "tintColor",
                                tintColor.red,
                                tintColor.green,
                                tintColor.blue,
                                clampedTintAlpha
                            )
                            bridgeShader.setFloatUniform("rimEnabled", if (glass.borderGlow) 1f else 0f)
                            bridgeShader.setFloatUniform("hasBackdrop", if (hasVisualBackdrop) 1f else 0f)
                            renderEffect = RenderEffect
                                .createRuntimeShaderEffect(bridgeShader, "composable")
                                .asComposeRenderEffect()
                        }
                    }
                }
        ) {
            if (canvasWindowBounds != Rect.Zero) {
                if (debugCheckerboard) {
                    drawDebugCheckerboard(windowBounds = canvasWindowBounds, cellSizePx = cellSizePx)
                } else if (backdrop != null) {
                    drawScreenAlignedWallpaper(
                        backdrop = backdrop,
                        windowBounds = canvasWindowBounds,
                        screenWidthPx = screenW,
                        screenHeightPx = screenH,
                        parallaxOffsetPx = parallaxOffsetPx,
                        backdropScaleFactor = backdropScaleFactor
                    )
                }
            }
        }
    } else {
        val fallbackBmp = blurredBackdrop ?: backdrop
        val cachedBlurFallback = remember(fallbackBlurPx) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    RenderEffect
                        .createBlurEffect(fallbackBlurPx, fallbackBlurPx, Shader.TileMode.CLAMP)
                        .asComposeRenderEffect()
                }.getOrNull()
            } else null
        }
        val fallbackBlurMod = if (cachedBlurFallback != null) {
            Modifier.graphicsLayer { renderEffect = cachedBlurFallback }
        } else Modifier

        Canvas(
            modifier = bleedModifier
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInWindow()
                    val sz = coords.size
                    val b = Rect(pos.x, pos.y, pos.x + sz.width, pos.y + sz.height)
                    if (b != canvasWindowBounds) canvasWindowBounds = b
                }
                .then(fallbackBlurMod)
        ) {
            val winB = canvasWindowBounds
            val pWin = pillWindowBounds()
            val oCtrWin = orbWindowCenter()
            val oRad = orbRadiiPx()
            if (winB == Rect.Zero || pWin.isEmpty || oRad.width <= 1f) return@Canvas
            val clipShapePath = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = pWin.left - winB.left,
                        top = pWin.top - winB.top,
                        right = pWin.right - winB.left,
                        bottom = pWin.bottom - winB.top,
                        cornerRadius = CornerRadius(pillCornerPx, pillCornerPx)
                    )
                )
                val ox = oCtrWin.x - winB.left
                val oy = oCtrWin.y - winB.top
                addOval(
                    Rect(
                        left = ox - oRad.width,
                        top = oy - oRad.height,
                        right = ox + oRad.width,
                        bottom = oy + oRad.height
                    )
                )
            }
            clipPath(clipShapePath) {
                if (debugCheckerboard) {
                    drawDebugCheckerboard(windowBounds = winB, cellSizePx = cellSizePx)
                } else if (fallbackBmp != null) {
                    drawScreenAlignedWallpaper(
                        backdrop = fallbackBmp,
                        windowBounds = winB,
                        screenWidthPx = screenW,
                        screenHeightPx = screenH,
                        parallaxOffsetPx = parallaxOffsetPx,
                        backdropScaleFactor = backdropScaleFactor
                    )
                }
                drawRect(color = tintColor.copy(alpha = clampedTintAlpha))
            }
        }
    }
}

/**
 * Applies AGSL optical Liquid Glass refraction when running on Android 13 (API 33+).
 * Zero-cost no-op on API < 33 or when [activeAmount] == 0f.
 */
@Composable
fun Modifier.liquidGlassRefraction(
    size: IntSize,
    lensCenter: Offset,
    lensHalfSize: Size,
    activeAmount: Float,
    refractionStrength: Float,
    isDark: Boolean,
    chromaticDispersion: Float = 0.85f
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    if (activeAmount <= 0.01f || size.width <= 1 || size.height <= 1) return this

    val shader = remember {
        runCatching { RuntimeShader(LIQUID_LENS_AGSL) }.getOrNull()
    } ?: return this

    return this.graphicsLayer {
        runCatching {
            shader.setFloatUniform("size", size.width.toFloat(), size.height.toFloat())
            shader.setFloatUniform("lensCenter", lensCenter.x, lensCenter.y)
            shader.setFloatUniform(
                "lensHalfSize",
                lensHalfSize.width.coerceAtLeast(4f),
                lensHalfSize.height.coerceAtLeast(4f)
            )
            shader.setFloatUniform("activeAmount", activeAmount.coerceIn(0f, 1f))
            shader.setFloatUniform("refraction", refractionStrength.coerceIn(0.15f, 1.30f))
            shader.setFloatUniform("chromatic", chromaticDispersion.coerceIn(0f, 1.30f))
            shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
            renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "composable")
                .asComposeRenderEffect()
        }
    }
}

/**
 * Draws a sculpted clear glass droplet capsule highlight with crisp top-left & bottom-right
 * specular catchlights (zero fake rainbow/cyan/orange strokes).
 */
@Composable
fun LiquidGlassDropletOverlay(
    lensCenter: Offset,
    lensSize: Size,
    activeAmount: Float,
    refractionStrength: Float,
    isDark: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (lensSize.width <= 2f || lensSize.height <= 2f) return

    Canvas(modifier = modifier) {
        val left = lensCenter.x - lensSize.width / 2f
        val top = lensCenter.y - lensSize.height / 2f
        val corner = minOf(lensSize.width, lensSize.height) / 2f
        val topLeft = Offset(left, top)
        val cr = CornerRadius(corner, corner)
        val strength = activeAmount.coerceIn(0f, 1f)

        // Subtle outer contrast hairline so droplet stays legible over bright backgrounds
        drawRoundRect(
            color = Color.Black.copy(alpha = (if (isDark) 0.16f else 0.08f) * strength),
            topLeft = Offset(left - 0.6f, top + 0.8f),
            size = Size(lensSize.width + 1.2f, lensSize.height + 1.2f),
            cornerRadius = CornerRadius(corner + 0.6f, corner + 0.6f),
            style = Stroke(width = 1.2f)
        )

        // Translucent neutral glass fill with gentle convex vertical sheen
        val bodyFill = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (isDark) 0.28f else 0.48f) * (0.60f + 0.40f * strength)),
                accentColor.copy(alpha = (if (isDark) 0.08f else 0.10f) * strength),
                Color.White.copy(alpha = (if (isDark) 0.14f else 0.24f) * strength)
            ),
            startY = top,
            endY = top + lensSize.height
        )
        drawRoundRect(
            brush = bodyFill,
            topLeft = topLeft,
            size = lensSize,
            cornerRadius = cr
        )

        // Crisp top-left and bottom-right Fresnel specular catchlight
        if (strength > 0.04f) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (if (isDark) 0.72f else 0.92f) * strength),
                        Color.White.copy(alpha = 0.08f * strength),
                        Color.Transparent,
                        Color.White.copy(alpha = (if (isDark) 0.42f else 0.64f) * strength)
                    ),
                    start = Offset(left, top),
                    end = Offset(left + lensSize.width, top + lensSize.height)
                ),
                topLeft = topLeft,
                size = lensSize,
                cornerRadius = cr,
                style = Stroke(width = 1.6f + 0.6f * (refractionStrength.coerceIn(0f, 1.2f) * strength))
            )
        }
    }
}

data class LiquidGlassTab(
    val id: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Interactive Apple-grade Liquid Glass capsule navigation / category bar.
 * Users can tap any tab or slide their finger horizontally across the capsule to smoothly
 * glide and stretch a refractive chromatic droplet between categories with haptic snap feedback.
 */
@Composable
fun LiquidGlassSegmentedBar(
    tabs: List<LiquidGlassTab>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    isDark: Boolean,
    refractionStrength: Float = 0.85f,
    modifier: Modifier = Modifier,
    barHeight: Dp = 62.dp,
    backdrop: ImageBitmap? = null,
    blurredBackdrop: ImageBitmap? = null,
    chromaticDispersion: Float = 0.85f
) {
    if (tabs.isEmpty()) return

    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val hostView = LocalView.current
    val coroutineScope = rememberCoroutineScope()

    val count = tabs.size
    val clampedSelected = selectedIndex.coerceIn(0, count - 1)

    var barSize by remember { mutableStateOf(IntSize.Zero) }
    var barWindowBounds by remember { mutableStateOf(Rect.Zero) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(clampedSelected.toFloat()) }
    var lastHapticIndex by remember { mutableIntStateOf(clampedSelected) }

    val animFrac = remember { Animatable(clampedSelected.toFloat()) }

    LaunchedEffect(clampedSelected) {
        if (!isDragging) {
            lastHapticIndex = clampedSelected
            animFrac.animateTo(
                targetValue = clampedSelected.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.64f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val activeAmount by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0.72f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "glass_active_amount"
    )

    val stretchScale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.16f
            abs(animFrac.value - clampedSelected) > 0.08f -> 1.11f
            else -> 1.0f
        },
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "glass_stretch"
    )

    val hPadPx = with(density) { 5.dp.toPx() }
    val vPadPx = with(density) { 5.dp.toPx() }
    val barW = barSize.width.toFloat().coerceAtLeast(1f)
    val barH = barSize.height.toFloat().coerceAtLeast(1f)
    val innerW = (barW - hPadPx * 2f).coerceAtLeast(count.toFloat())
    val slotW = innerW / count.toFloat()

    val currentFrac = (if (isDragging) dragFrac else animFrac.value).coerceIn(0f, (count - 1).toFloat())
    val lensW = (slotW * stretchScale).coerceAtMost(innerW)
    val lensH = (barH - vPadPx * 2f) * (if (isDragging) 1.06f else 1.0f)
    val lensCenterX = hPadPx + slotW * (currentFrac + 0.5f)
    val lensCenter = Offset(
        x = lensCenterX.coerceIn(hPadPx + lensW * 0.5f, (barW - hPadPx - lensW * 0.5f).coerceAtLeast(hPadPx + lensW * 0.5f)),
        y = barH * 0.5f
    )
    val lensSize = Size(lensW, lensH)

    val trackBase = if (isDark) {
        Color(0xFF141822).copy(alpha = 0.62f)
    } else {
        Color.White.copy(alpha = 0.64f)
    }
    val trackRimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.42f else 0.85f),
            Color.White.copy(alpha = if (isDark) 0.08f else 0.25f),
            Color.White.copy(alpha = if (isDark) 0.24f else 0.55f)
        ),
        start = Offset.Zero,
        end = Offset(barW, barH)
    )

    val screenW = hostView.rootView?.width?.takeIf { it > 0 }?.toFloat()
        ?: hostView.resources.displayMetrics.widthPixels.toFloat()
    val screenH = hostView.rootView?.height?.takeIf { it > 0 }?.toFloat()
        ?: hostView.resources.displayMetrics.heightPixels.toFloat()
    val mediumBitmap = backdrop ?: blurredBackdrop

    Box(
        modifier = modifier
            .height(barHeight)
            .onGloballyPositioned { barWindowBounds = it.boundsInWindow() }
            .onSizeChanged { barSize = it }
            .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.24f),
                spotColor = Color.Black.copy(alpha = 0.20f)
            )
            .clip(CircleShape)
            .drawBehind {
                if (mediumBitmap != null && barWindowBounds != Rect.Zero) {
                    drawScreenAlignedWallpaper(
                        backdrop = mediumBitmap,
                        windowBounds = barWindowBounds,
                        screenWidthPx = screenW,
                        screenHeightPx = screenH
                    )
                }
                drawRect(trackBase)
            }
            .border(width = 1.dp, brush = trackRimBrush, shape = CircleShape)
            .pointerInput(count) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val innerWidth = (size.width - hPadPx * 2f).coerceAtLeast(1f)
                    val sW = innerWidth / count.toFloat()
                    fun xToFrac(x: Float): Float =
                        ((x - hPadPx) / sW - 0.5f).coerceIn(0f, (count - 1).toFloat())

                    isDragging = true
                    dragFrac = xToFrac(down.position.x)
                    val firstIdx = dragFrac.roundToInt().coerceIn(0, count - 1)
                    if (firstIdx != lastHapticIndex) {
                        lastHapticIndex = firstIdx
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectIndex(firstIdx)
                    }

                    var lastPos = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        lastPos = change.position
                        change.consume()
                        dragFrac = xToFrac(lastPos.x)
                        val hoverIdx = dragFrac.roundToInt().coerceIn(0, count - 1)
                        if (hoverIdx != lastHapticIndex) {
                            lastHapticIndex = hoverIdx
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectIndex(hoverIdx)
                        }
                    }

                    val finalIdx = xToFrac(lastPos.x).roundToInt().coerceIn(0, count - 1)
                    val startSnap = dragFrac
                    isDragging = false
                    onSelectIndex(finalIdx)
                    coroutineScope.launch {
                        animFrac.snapTo(startSnap)
                        animFrac.animateTo(
                            targetValue = finalIdx.toFloat(),
                            animationSpec = spring(
                                dampingRatio = 0.62f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                }
            }
    ) {
        // Tab labels + icons distorted authentically underneath the crystal AGSL lens layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassRefraction(
                    size = barSize,
                    lensCenter = lensCenter,
                    lensHalfSize = Size(lensSize.width * 0.5f, lensSize.height * 0.5f),
                    activeAmount = activeAmount,
                    refractionStrength = refractionStrength,
                    isDark = isDark,
                    chromaticDispersion = chromaticDispersion
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val dist = abs(currentFrac - idx.toFloat())
                    val isSelected = dist < 0.45f
                    val itemScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.07f else 0.94f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                        label = "tab_scale_$idx"
                    )
                    val activeTint = if (isSelected) {
                        if (isDark) Color.White else scheme.primary
                    } else {
                        if (isDark) Color.White.copy(alpha = 0.68f) else scheme.onSurface.copy(alpha = 0.72f)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = activeTint,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.sp
                            ),
                            color = activeTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Optical 3D crystal lens rim overlay floating smoothly above the active slot
        LiquidGlassDropletOverlay(
            lensCenter = lensCenter,
            lensSize = lensSize,
            activeAmount = activeAmount,
            refractionStrength = refractionStrength,
            isDark = isDark,
            accentColor = scheme.primary,
            modifier = Modifier.fillMaxSize()
        )
    }
}
