package com.herlauncher.app.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import kotlin.math.roundToInt

/**
 * Apple-grade AGSL Liquid Crystal optical card/capsule shader (Android 13 / API 33+).
 * Implements:
 * - Exponential meniscus bend along analytical SDF normals (clear center, curved optical edge)
 * - True normal-shifted RGB prismatic dispersion fringes (no flat synthetic neon outlines)
 * - Directional asymmetric top-left Fresnel specular + soft bottom-right bounce
 * - Optional interactive touch ripple & micro-frosted internal sampling
 */
private const val LIQUID_CRYSTAL_CARD_AGSL = """
uniform shader composable;
uniform float2 size;
uniform float cornerRadius;
uniform float refraction;
uniform float chromatic;
uniform float frostMix;
uniform float isDark;
uniform float4 tintColor;
uniform float4 touchData; // x, y, pressAmount, rimGlowEnabled

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 sdfNormal(float2 p, float2 b, float r) {
    float2 eps = float2(1.8, 0.0);
    float dx = sdRoundBox(p + eps.xy, b, r) - sdRoundBox(p - eps.xy, b, r);
    float dy = sdRoundBox(p + eps.yx, b, r) - sdRoundBox(p - eps.yx, b, r);
    return normalize(float2(dx, dy) + float2(1e-5, 0.0));
}

half4 sampleSoft(float2 coord, float blurR) {
    float2 hi = max(size - float2(1.0), float2(1.0));
    float2 c0 = clamp(coord, float2(0.0), hi);
    if (blurR <= 0.25) return composable.eval(c0);
    half4 s = composable.eval(c0) * 0.36;
    s += composable.eval(clamp(coord + float2(blurR, 0.0), float2(0.0), hi)) * 0.16;
    s += composable.eval(clamp(coord - float2(blurR, 0.0), float2(0.0), hi)) * 0.16;
    s += composable.eval(clamp(coord + float2(0.0, blurR), float2(0.0), hi)) * 0.16;
    s += composable.eval(clamp(coord - float2(0.0, blurR), float2(0.0), hi)) * 0.16;
    return s;
}

half4 main(float2 fragCoord) {
    if (size.x <= 2.0 || size.y <= 2.0) {
        return composable.eval(fragCoord);
    }

    float2 hs = size * 0.5;
    float r = clamp(cornerRadius, 4.0, min(hs.x, hs.y));
    float2 p = fragCoord - hs;
    float d = sdRoundBox(p, hs, r);
    if (d > 1.5) {
        return half4(0.0);
    }

    float inside = 1.0 - smoothstep(-1.0, 1.0, d);
    float depth = max(0.0, -d);
    float2 n = sdfNormal(p, hs, r);

    // Exponential meniscus curve: crystal clear core, true optical refraction bend near perimeter
    float meniscusScale = clamp(min(hs.x, hs.y) * 0.38, 10.0, 26.0);
    float meniscus = exp(-depth / meniscusScale);

    float touchRipple = 0.0;
    if (touchData.z > 0.01) {
        float distT = length(fragCoord - touchData.xy);
        touchRipple = exp(-distT / 72.0) * touchData.z;
    }

    float bendPx = (meniscus * 25.0 + touchRipple * 10.0) * refraction;
    float centerCompress = 1.0 - (0.022 * refraction * (1.0 - meniscus));
    float2 baseCoord = (p * centerCompress + hs) - n * bendPx;

    float disp = (meniscus * 10.5 + touchRipple * 4.5) * refraction * chromatic;
    float blurPx = mix(0.0, 4.2, clamp(frostMix, 0.0, 1.0)) * (1.0 - meniscus * 0.55);

    half4 colR = sampleSoft(baseCoord - n * disp, blurPx);
    half4 colG = sampleSoft(baseCoord, blurPx);
    half4 colB = sampleSoft(baseCoord + n * disp, blurPx);
    float3 rgb = float3(colR.r, colG.g, colB.b);

    // Subtle internal tint veil (keeps glass luminous, never dull/muddy)
    rgb = mix(rgb, tintColor.rgb, clamp(tintColor.a, 0.0, 0.72));

    // Delicate top-down surface gloss
    float verticalSheen = smoothstep(size.y * 0.65, 0.0, fragCoord.y) * (isDark > 0.5 ? 0.055 : 0.13);
    rgb += float3(verticalSheen);

    // Prismatic caustic sheen inside the meniscus band (only along curved catchlight)
    float causticBand = smoothstep(12.0, 0.5, depth) * meniscus;
    float keyDir = clamp(-n.x * 0.62 - n.y * 0.78, 0.0, 1.0);
    float bounceDir = clamp(n.x * 0.58 + n.y * 0.81, 0.0, 1.0);
    float3 prismCyan = float3(0.28, 0.78, 1.0);
    float3 prismWarm = float3(1.0, 0.68, 0.28);
    float prismPhase = smoothstep(0.0, 7.0, depth);
    float3 caustic = mix(prismCyan, prismWarm, prismPhase) * causticBand * chromatic * 0.20 * (0.30 + 0.70 * max(keyDir, bounceDir));
    rgb += caustic;

    // Asymmetric Apple Fresnel specular rim (sharp 1.5px top-left catchlight, gentle bottom-right bounce)
    if (touchData.w > 0.5) {
        float rimMask = exp(-depth / 1.9) * inside;
        float catchlight = pow(keyDir, 1.8) * 0.94 + pow(bounceDir, 2.2) * 0.44 + 0.08;
        float rimIntensity = catchlight * rimMask * (isDark > 0.5 ? 0.58 : 0.86);
        rgb += float3(rimIntensity);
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

    float chromaWeight = meniscus * (0.38 + 0.62 * abs(n.y)) * activeAmount * refraction * chromatic;
    float2 chromaShift = n * (7.2 * chromaWeight);

    half4 colR = composable.eval(clamp(baseCoord - chromaShift, float2(0.0), hi));
    half4 colG = composable.eval(baseCoord);
    half4 colB = composable.eval(clamp(baseCoord + chromaShift, float2(0.0), hi));

    float3 rgb = float3(colR.r, colG.g, colB.b);

    // Prismatic caustic sheen & asymmetric Apple Fresnel catchlight
    float rim = exp(-depth / 2.2) * inside;
    float keyDir = clamp(-n.x * 0.58 - n.y * 0.81, 0.0, 1.0);
    float bounceDir = clamp(n.x * 0.55 + n.y * 0.83, 0.0, 1.0);

    float3 cyanTint = float3(0.24, 0.78, 1.0);
    float3 amberTint = float3(1.0, 0.64, 0.18);
    float bandPhase = smoothstep(0.0, 6.0, depth);
    float3 prism = mix(cyanTint, amberTint, bandPhase) * meniscus * (0.35 + 0.65 * max(keyDir, bounceDir)) * 0.36 * activeAmount * refraction * chromatic;

    float spec = rim * (pow(keyDir, 1.8) * 0.88 + pow(bounceDir, 2.2) * 0.42 + 0.08) * activeAmount;
    float3 glassLift = mix(float3(0.045), float3(0.115), 1.0 - isDark) * inside * activeAmount;

    rgb = clamp(rgb + glassLift + prism + float3(spec * (isDark > 0.5 ? 0.58 : 0.78)), 0.0, 1.0);
    float alpha = max(colG.a, inside * 0.28 * activeAmount);
    return half4(rgb, alpha);
}
"""

/**
 * AGSL Metaball dual-pill liquid bridge shader (API 33+): smoothly melts Search Pill + Котик HerMax
 * or neighbouring droplets via polynomial smooth-min (smin) with prismatic chromatic dispersion!
 */
private const val LIQUID_METABALL_BRIDGE_AGSL = """
uniform shader composable;
uniform float2 size;
uniform float4 pillRect;   // left, top, right, bottom
uniform float4 orbCenterR; // cx, cy, radius, mergeAmount
uniform float refraction;
uniform float chromatic;
uniform float isDark;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float sminPoly(float a, float b, float k) {
    if (k <= 0.05) return min(a, b);
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float sdDual(float2 frag) {
    float2 pCenter = (pillRect.xy + pillRect.zw) * 0.5;
    float2 pHalf = max((pillRect.zw - pillRect.xy) * 0.5, float2(4.0));
    float dPill = sdRoundBox(frag - pCenter, pHalf, min(pHalf.x, pHalf.y));
    float dOrb = length(frag - orbCenterR.xy) - max(orbCenterR.z, 4.0);
    return sminPoly(dPill, dOrb, orbCenterR.w);
}

half4 main(float2 fragCoord) {
    if (size.x <= 2.0 || size.y <= 2.0) return half4(0.0);
    float d = sdDual(fragCoord);
    if (d > 2.0) return half4(0.0);

    float inside = 1.0 - smoothstep(-1.0, 1.0, d);
    float depth = max(0.0, -d);
    float2 eps = float2(1.8, 0.0);
    float2 n = normalize(float2(
        sdDual(fragCoord + eps.xy) - sdDual(fragCoord - eps.xy),
        sdDual(fragCoord + eps.yx) - sdDual(fragCoord - eps.yx)
    ) + float2(1e-5, 0.0));

    float meniscus = exp(-depth / 15.0);
    float2 bend = n * (meniscus * 22.0 * refraction);
    float disp = meniscus * 9.5 * refraction * chromatic;
    float2 hi = max(size - float2(1.0), float2(1.0));

    half4 colR = composable.eval(clamp(fragCoord - bend - n * disp, float2(0.0), hi));
    half4 colG = composable.eval(clamp(fragCoord - bend, float2(0.0), hi));
    half4 colB = composable.eval(clamp(fragCoord - bend + n * disp, float2(0.0), hi));

    float3 rgb = float3(colR.r, colG.g, colB.b);
    float3 veil = isDark > 0.5 ? float3(0.08, 0.09, 0.14) : float3(0.95, 0.97, 1.0);
    rgb = mix(rgb, veil, isDark > 0.5 ? 0.24 : 0.28);

    float keyDir = clamp(-n.x * 0.62 - n.y * 0.78, 0.0, 1.0);
    float bounceDir = clamp(n.x * 0.58 + n.y * 0.81, 0.0, 1.0);
    float rimMask = exp(-depth / 1.9) * inside;
    float catchlight = pow(keyDir, 1.8) * 0.92 + pow(bounceDir, 2.2) * 0.42 + 0.08;
    rgb += float3(catchlight * rimMask * (isDark > 0.5 ? 0.55 : 0.82));

    float3 prism = mix(float3(0.28, 0.78, 1.0), float3(1.0, 0.65, 0.24), smoothstep(0.0, 6.0, depth));
    rgb += prism * meniscus * chromatic * 0.18 * (0.3 + 0.7 * max(keyDir, bounceDir));

    return half4(clamp(rgb, 0.0, 1.0), inside);
}
"""

/**
 * Draws a screen-aligned crop of [backdrop] into this node's coordinate space so any floating
 * glass surface bends & refracts the exact pixels of the wallpaper directly behind it.
 */
internal fun DrawScope.drawScreenAlignedWallpaper(
    backdrop: ImageBitmap,
    windowBounds: Rect,
    screenWidthPx: Float,
    screenHeightPx: Float,
    parallaxOffsetPx: Float = 0f
) {
    if (screenWidthPx <= 1f || screenHeightPx <= 1f || backdrop.width <= 0 || backdrop.height <= 0) return
    val scale = max(
        screenWidthPx / backdrop.width.toFloat(),
        screenHeightPx / backdrop.height.toFloat()
    )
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
 * Reusable Apple-grade Crystal Liquid Glass surface.
 * Measures its exact screen coordinates so it bends the underlying wallpaper pixels in real time
 * (via AGSL on Android 13+) while keeping child text & icons 100% crisp and legible on top.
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
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val hostView = LocalView.current
    val isGlassActive = forceEnableGlass || glass.enabled
    val isLiquid = isGlassActive && glass.style == GlassStyle.LIQUID

    var windowBounds by remember { mutableStateOf(Rect.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var touchOffset by remember { mutableStateOf(Offset.Zero) }
    var isTouching by remember { mutableStateOf(false) }

    val pressAmount by animateFloatAsState(
        targetValue = if (enableTouchRefraction && isTouching) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "crystal_touch_press"
    )

    val crystalShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_CRYSTAL_CARD_AGSL) }.getOrNull()
        } else null
    }

    val screenW = hostView.rootView?.width?.takeIf { it > 0 }?.toFloat()
        ?: hostView.resources.displayMetrics.widthPixels.toFloat()
    val screenH = hostView.rootView?.height?.takeIf { it > 0 }?.toFloat()
        ?: hostView.resources.displayMetrics.heightPixels.toFloat()

    val baseTintAlpha = if (!isGlassActive) {
        0.92f
    } else if (isLiquid) {
        (glass.opacity * 0.55f + glass.tintStrength * 0.45f).coerceIn(0.08f, 0.62f)
    } else {
        (glass.opacity * 0.72f + glass.tintStrength * 0.35f).coerceIn(0.18f, 0.78f)
    }

    val cornerPx = with(density) { cornerRadiusDp.dp.toPx() }
    val frostMix = if (isLiquid) (glass.blurRadiusDp / 40f).coerceIn(0f, 0.55f) else 0.75f

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                windowBounds = coords.boundsInWindow()
            }
            .onSizeChanged { boxSize = it }
            .then(
                if (elevationDp > 0.dp) {
                    Modifier.shadow(
                        elevation = elevationDp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.24f),
                        spotColor = Color.Black.copy(alpha = 0.22f)
                    )
                } else Modifier
            )
            .clip(shape)
            .then(
                if (enableTouchRefraction) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            touchOffset = down.position
                            isTouching = true
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val ch = event.changes.firstOrNull()
                                if (ch != null) {
                                    touchOffset = ch.position
                                }
                            } while (event.changes.any { it.pressed })
                            isTouching = false
                        }
                    }
                } else Modifier
            )
    ) {
        // Optical Refraction Medium Layer (runs AGSL shader strictly on the backdrop slice)
        val mediumBitmap = if (isLiquid) (backdrop ?: blurredBackdrop) else (blurredBackdrop ?: backdrop)

        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (isGlassActive && isLiquid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        crystalShader != null && boxSize.width > 2 && boxSize.height > 2
                    ) {
                        Modifier.graphicsLayer {
                            runCatching {
                                crystalShader.setFloatUniform("size", boxSize.width.toFloat(), boxSize.height.toFloat())
                                crystalShader.setFloatUniform("cornerRadius", cornerPx)
                                crystalShader.setFloatUniform(
                                    "refraction",
                                    glass.refractionStrength.coerceIn(0.15f, 1.35f)
                                )
                                crystalShader.setFloatUniform(
                                    "chromatic",
                                    glass.chromaticDispersion.coerceIn(0f, 1.35f)
                                )
                                crystalShader.setFloatUniform("frostMix", frostMix)
                                crystalShader.setFloatUniform("isDark", if (isDark) 1f else 0f)
                                crystalShader.setFloatUniform(
                                    "tintColor",
                                    tintColor.red,
                                    tintColor.green,
                                    tintColor.blue,
                                    baseTintAlpha
                                )
                                crystalShader.setFloatUniform(
                                    "touchData",
                                    touchOffset.x,
                                    touchOffset.y,
                                    pressAmount,
                                    if (glass.borderGlow) 1f else 0f
                                )
                                renderEffect = RenderEffect
                                    .createRuntimeShaderEffect(crystalShader, "composable")
                                    .asComposeRenderEffect()
                            }
                        }
                    } else Modifier
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (isGlassActive && mediumBitmap != null && windowBounds != Rect.Zero) {
                    drawScreenAlignedWallpaper(
                        backdrop = mediumBitmap,
                        windowBounds = windowBounds,
                        screenWidthPx = screenW,
                        screenHeightPx = screenH,
                        parallaxOffsetPx = parallaxOffsetPx
                    )
                    if (!isLiquid || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        // Clean fallback wash when AGSL is absent or FROSTED style active
                        drawRect(color = tintColor.copy(alpha = baseTintAlpha))
                    }
                } else {
                    drawRect(
                        color = tintColor.copy(alpha = if (isGlassActive) baseTintAlpha else 0.92f)
                    )
                }

                // Fallback directional Apple Fresnel rim light on API < 33 or FROSTED style
                if (isGlassActive && glass.borderGlow &&
                    (!isLiquid || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || crystalShader == null)
                ) {
                    val cr = CornerRadius(
                        cornerPx.coerceAtMost(minOf(size.width, size.height) * 0.5f),
                        cornerPx.coerceAtMost(minOf(size.width, size.height) * 0.5f)
                    )
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDark) 0.52f else 0.84f),
                                Color.White.copy(alpha = 0.08f),
                                Color.White.copy(alpha = if (isDark) 0.24f else 0.48f)
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        ),
                        cornerRadius = cr,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
            }
        }

        // Foreground UI stays razor-sharp above optical lens
        content()
    }
}

/**
 * Dual-pill metaball glass canvas layer for [pillBounds] + [orbBounds] over [backdrop].
 * Physically melts the Search capsule and Котик HerMax orb with `smin` on touch/merge.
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
    modifier: Modifier = Modifier
) {
    val hostView = LocalView.current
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

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        bridgeShader == null ||
        pillBounds.isEmpty ||
        orbBounds.isEmpty ||
        backdrop == null ||
        containerBounds == Rect.Zero
    ) {
        return
    }

    Canvas(
        modifier = modifier
            .onSizeChanged { localSize = it }
            .graphicsLayer {
                if (localSize.width > 2 && localSize.height > 2) {
                    runCatching {
                        val relPillLeft = pillBounds.left - containerBounds.left
                        val relPillTop = pillBounds.top - containerBounds.top
                        val relPillRight = pillBounds.right - containerBounds.left
                        val relPillBottom = pillBounds.bottom - containerBounds.top
                        val orbCx = orbBounds.center.x - containerBounds.left
                        val orbCy = orbBounds.center.y - containerBounds.top
                        val orbR = minOf(orbBounds.width, orbBounds.height) * 0.5f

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
                            mergeAmountPx.coerceIn(0f, 36f)
                        )
                        bridgeShader.setFloatUniform(
                            "refraction",
                            glass.refractionStrength.coerceIn(0.2f, 1.35f)
                        )
                        bridgeShader.setFloatUniform(
                            "chromatic",
                            glass.chromaticDispersion.coerceIn(0f, 1.35f)
                        )
                        bridgeShader.setFloatUniform("isDark", if (isDark) 1f else 0f)
                        renderEffect = RenderEffect
                            .createRuntimeShaderEffect(bridgeShader, "composable")
                            .asComposeRenderEffect()
                    }
                }
            }
    ) {
        drawScreenAlignedWallpaper(
            backdrop = backdrop,
            windowBounds = containerBounds,
            screenWidthPx = screenW,
            screenHeightPx = screenH,
            parallaxOffsetPx = parallaxOffsetPx
        )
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
 * Draws the crystal 3D droplet rim with directional specular sheen & chromatic fringes.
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

        val bodyFill = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (isDark) 0.16f else 0.38f) * (0.45f + 0.55f * activeAmount)),
                accentColor.copy(alpha = (if (isDark) 0.05f else 0.08f) * activeAmount),
                Color.Black.copy(alpha = if (isDark) 0.12f else 0.04f)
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

        if (activeAmount > 0.04f) {
            val strength = (activeAmount * refractionStrength).coerceIn(0f, 1.2f)
            // Subtle cyan & warm prism along upper/lower meniscus walls
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.50f * strength),
                        Color.Transparent,
                        Color.Transparent,
                        Color(0xFF38BDF8).copy(alpha = 0.42f * strength)
                    ),
                    startY = top,
                    endY = top + lensSize.height
                ),
                topLeft = Offset(left - 1.2f, top - 1.2f),
                size = Size(lensSize.width + 2.4f, lensSize.height + 2.4f),
                cornerRadius = CornerRadius(corner + 1.2f, corner + 1.2f),
                style = Stroke(width = 2.0f * strength)
            )

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFF59E0B).copy(alpha = 0.44f * strength),
                        Color.Transparent,
                        Color.Transparent,
                        Color(0xFFF97316).copy(alpha = 0.40f * strength)
                    ),
                    startY = top + 1.4f,
                    endY = top + lensSize.height - 1.4f
                ),
                topLeft = Offset(left + 1.4f, top + 1.4f),
                size = Size((lensSize.width - 2.8f).coerceAtLeast(2f), (lensSize.height - 2.8f).coerceAtLeast(2f)),
                cornerRadius = CornerRadius((corner - 1.4f).coerceAtLeast(1f), (corner - 1.4f).coerceAtLeast(1f)),
                style = Stroke(width = 1.8f * strength)
            )

            // Asymmetric Apple top-left Fresnel specular catchlight
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (if (isDark) 0.78f else 0.94f) * activeAmount),
                        Color.White.copy(alpha = 0.06f * activeAmount),
                        Color.Transparent,
                        Color.White.copy(alpha = (if (isDark) 0.36f else 0.62f) * activeAmount)
                    ),
                    start = Offset(left, top),
                    end = Offset(left + lensSize.width, top + lensSize.height)
                ),
                topLeft = topLeft,
                size = lensSize,
                cornerRadius = cr,
                style = Stroke(width = (1.5f + 1.4f * activeAmount))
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
                                fontSize = 10.5.sp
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
