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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * AGSL Liquid Glass refractive lens shader (Android 13 / API 33+).
 * Renders optical edge refraction, subtle convex magnification, and chromatic RGB dispersion
 * strictly inside the active droplet bounds so 120Hz performance stays locked.
 */
private const val LIQUID_LENS_AGSL = """
uniform shader composable;
uniform float2 size;
uniform float2 lensCenter;
uniform float2 lensHalfSize;
uniform float activeAmount;
uniform float refraction;
uniform float isDark;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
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
    float edgeBand = smoothstep(-radius * 0.42, -1.0, d) * inside;
    float2 n = rel / max(length(rel), 1.0);

    // Subtle convex center magnification + strong edge refraction bend
    float centerPull = -0.055 * activeAmount * refraction * (1.0 - edgeBand);
    float2 edgeOffset = n * pow(edgeBand, 1.65) * (13.0 * refraction * activeAmount);
    float2 baseCoord = clamp(fragCoord + rel * centerPull - edgeOffset, float2(0.0), size - float2(1.0));

    // Chromatic RGB dispersion near curved top/bottom glass rim
    float chromaWeight = edgeBand * (0.35 + 0.65 * abs(n.y)) * activeAmount * refraction;
    float2 chromaShift = n * (4.2 * chromaWeight);

    half4 colR = composable.eval(clamp(baseCoord - chromaShift, float2(0.0), size - float2(1.0)));
    half4 colG = composable.eval(baseCoord);
    half4 colB = composable.eval(clamp(baseCoord + chromaShift, float2(0.0), size - float2(1.0)));

    float3 rgb = float3(colR.r, colG.g, colB.b);

    // Optical prismatic cyan / amber rim shimmer (stronger on curved upper & lower glass walls)
    float rim = smoothstep(-6.5, -0.4, d) * inside;
    float topBottom = pow(abs(n.y), 1.5);
    float3 cyanTint = float3(0.24, 0.74, 1.0);
    float3 amberTint = float3(1.0, 0.62, 0.16);
    float bandPhase = smoothstep(-6.0, -2.5, d);
    float3 prism = mix(cyanTint, amberTint, bandPhase) * rim * topBottom * 0.42 * activeAmount * refraction;

    // Fresnel glass specular catchlight
    float spec = pow(rim, 2.2) * (0.32 + 0.38 * topBottom) * activeAmount;
    float3 glassLift = mix(float3(0.05), float3(0.11), 1.0 - isDark) * inside * activeAmount;

    rgb = clamp(rgb + glassLift + prism + float3(spec * (isDark > 0.5 ? 0.55 : 0.72)), 0.0, 1.0);
    float alpha = max(colG.a, inside * 0.28 * activeAmount);
    return half4(rgb, alpha);
}
"""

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
    isDark: Boolean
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
            shader.setFloatUniform("lensHalfSize", lensHalfSize.width.coerceAtLeast(4f), lensHalfSize.height.coerceAtLeast(4f))
            shader.setFloatUniform("activeAmount", activeAmount.coerceIn(0f, 1f))
            shader.setFloatUniform("refraction", refractionStrength.coerceIn(0.15f, 1.25f))
            shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
            renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "composable")
                .asComposeRenderEffect()
        }
    }
}

/**
 * Draws the crystal 3D droplet rim with prismatic chromatic dispersion along top/bottom arcs
 * (matches both API 33+ AGSL refraction and provides a rich optical fallback on Android 8-12).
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

        // Subtle crystal body sheen
        val bodyFill = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (isDark) 0.14f else 0.34f) * (0.45f + 0.55f * activeAmount)),
                accentColor.copy(alpha = (if (isDark) 0.06f else 0.10f) * activeAmount),
                Color.Black.copy(alpha = if (isDark) 0.10f else 0.03f)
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
            val strength = (activeAmount * refractionStrength).coerceIn(0f, 1.1f)
            // Outer cyan chromatic dispersion fringe
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.62f * strength),
                        Color.Transparent,
                        Color.Transparent,
                        Color(0xFF38BDF8).copy(alpha = 0.52f * strength)
                    ),
                    startY = top,
                    endY = top + lensSize.height
                ),
                topLeft = Offset(left - 1.4f, top - 1.4f),
                size = Size(lensSize.width + 2.8f, lensSize.height + 2.8f),
                cornerRadius = CornerRadius(corner + 1.4f, corner + 1.4f),
                style = Stroke(width = 2.6f * strength)
            )

            // Inner warm amber/orange chromatic dispersion fringe
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFF59E0B).copy(alpha = 0.58f * strength),
                        Color.Transparent,
                        Color.Transparent,
                        Color(0xFFF97316).copy(alpha = 0.54f * strength)
                    ),
                    startY = top + 1.5f,
                    endY = top + lensSize.height - 1.5f
                ),
                topLeft = Offset(left + 1.6f, top + 1.6f),
                size = Size((lensSize.width - 3.2f).coerceAtLeast(2f), (lensSize.height - 3.2f).coerceAtLeast(2f)),
                cornerRadius = CornerRadius((corner - 1.6f).coerceAtLeast(1f), (corner - 1.6f).coerceAtLeast(1f)),
                style = Stroke(width = 2.2f * strength)
            )

            // Specular highlight arc across upper/lower glass curvature
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (if (isDark) 0.72f else 0.92f) * activeAmount),
                        Color.White.copy(alpha = 0.08f * activeAmount),
                        Color.Transparent,
                        Color.White.copy(alpha = (if (isDark) 0.42f else 0.68f) * activeAmount)
                    ),
                    startY = top,
                    endY = top + lensSize.height
                ),
                topLeft = topLeft,
                size = lensSize,
                cornerRadius = cr,
                style = Stroke(width = 1.6f),
                blendMode = BlendMode.SrcOver
            )
        } else {
            // Resting hairline glass edge
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.24f else 0.62f),
                        Color.White.copy(alpha = 0.04f)
                    ),
                    startY = top,
                    endY = top + lensSize.height
                ),
                topLeft = topLeft,
                size = lensSize,
                cornerRadius = cr,
                style = Stroke(width = 1.dp.toPx())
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
 * Interactive floating Liquid Glass segmented capsule (1:1 optical lens & jelly drag behavior).
 * Supports both tap and continuous finger glide across items with chromatic lens expansion.
 */
@Composable
fun LiquidGlassSegmentedBar(
    tabs: List<LiquidGlassTab>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    isDark: Boolean,
    refractionStrength: Float = 0.75f,
    modifier: Modifier = Modifier,
    barHeight: Dp = 62.dp
) {
    if (tabs.isEmpty()) return

    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var isTouching by remember { mutableStateOf(false) }
    var dragVelocityStretch by remember { mutableFloatStateOf(0f) }
    var lastHapticIndex by remember { mutableIntStateOf(selectedIndex) }

    val lensPositionAnim = remember { Animatable(selectedIndex.toFloat()) }

    LaunchedEffect(selectedIndex, isTouching) {
        if (!isTouching) {
            lensPositionAnim.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.64f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val isGliding = abs(lensPositionAnim.value - selectedIndex.toFloat()) > 0.04f
    val lensInflate by animateFloatAsState(
        targetValue = if (isTouching || isGliding) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "liquid_lens_inflate"
    )
    val stretchAnim by animateFloatAsState(
        targetValue = if (isTouching) dragVelocityStretch else 0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "liquid_lens_stretch"
    )

    val padPx = with(density) { 5.dp.toPx() }
    val innerWidth = (containerSize.width - padPx * 2f).coerceAtLeast(1f)
    val tabWidthPx = innerWidth / tabs.size
    val barHeightPx = with(density) { barHeight.toPx() }

    val currentPos = lensPositionAnim.value.coerceIn(0f, (tabs.size - 1).coerceAtLeast(0).toFloat())
    val lensCenterX = padPx + (currentPos + 0.5f) * tabWidthPx
    val lensCenterY = containerSize.height / 2f

    // Inflates beyond the capsule vertical edges while sliding, settles cleanly inside when idle
    val restingW = (tabWidthPx - with(density) { 4.dp.toPx() }).coerceAtLeast(32f)
    val restingH = (barHeightPx - with(density) { 10.dp.toPx() }).coerceAtLeast(28f)
    val lensWidth = restingW * (1f + 0.14f * lensInflate + abs(stretchAnim) * 0.16f)
    val lensHeight = restingH * (1f + 0.30f * lensInflate - abs(stretchAnim) * 0.06f)

    val capsuleBg = if (isDark) {
        Color(0xFF17181C).copy(alpha = 0.84f)
    } else {
        scheme.surfaceContainerHigh.copy(alpha = 0.88f)
    }
    val capsuleRim = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.28f else 0.82f),
            scheme.primary.copy(alpha = 0.16f),
            Color.White.copy(alpha = if (isDark) 0.10f else 0.35f)
        )
    )

    Box(
        modifier = modifier
            .height(barHeight + 18.dp)
            .onSizeChanged { containerSize = it }
            .pointerInput(tabs.size, containerSize.width) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = (size.width - padPx * 2f).coerceAtLeast(1f)
                    val slotW = w / tabs.size
                    fun posForX(x: Float): Float = ((x - padPx) / slotW - 0.5f)
                        .coerceIn(0f, (tabs.size - 1).coerceAtLeast(0).toFloat())

                    isTouching = true
                    dragVelocityStretch = 0f
                    val downPos = posForX(down.position.x)
                    val downIdx = downPos.roundToInt().coerceIn(0, tabs.lastIndex)
                    lastHapticIndex = downIdx
                    scope.launch {
                        lensPositionAnim.animateTo(
                            downPos,
                            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                        )
                    }

                    var lastX = down.position.x
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            val finalIdx = posForX(change.position.x).roundToInt().coerceIn(0, tabs.lastIndex)
                            isTouching = false
                            dragVelocityStretch = 0f
                            onSelectIndex(finalIdx)
                            scope.launch {
                                lensPositionAnim.animateTo(
                                    finalIdx.toFloat(),
                                    spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                            break
                        }
                        val dx = change.position.x - lastX
                        lastX = change.position.x
                        dragVelocityStretch = (dx / 24f).coerceIn(-1f, 1f)
                        val livePos = posForX(change.position.x)
                        val hoverIdx = livePos.roundToInt().coerceIn(0, tabs.lastIndex)
                        if (hoverIdx != lastHapticIndex) {
                            lastHapticIndex = hoverIdx
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectIndex(hoverIdx)
                        }
                        scope.launch { lensPositionAnim.snapTo(livePos) }
                        change.consume()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Underlying frosted capsule + content (refracted by AGSL shader inside the active lens!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassRefraction(
                    size = containerSize,
                    lensCenter = Offset(lensCenterX, lensCenterY),
                    lensHalfSize = Size(lensWidth / 2f, lensHeight / 2f),
                    activeAmount = lensInflate,
                    refractionStrength = refractionStrength,
                    isDark = isDark
                ),
            contentAlignment = Alignment.Center
        ) {
            // Outer floating capsule shell
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        ambientColor = scheme.primary.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = 0.32f)
                    )
                    .clip(CircleShape)
                    .background(capsuleBg)
                    .border(1.dp, capsuleRim, CircleShape)
            )

            // Resting inner pill highlight (fades smoothly into the inflated liquid lens while touching)
            if (containerSize.width > 0) {
                val pillW = with(density) { restingW.toDp() }
                val pillH = with(density) { restingH.toDp() }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset {
                            IntOffset(
                                x = (lensCenterX - restingW / 2f).roundToInt(),
                                y = 0
                            )
                        }
                        .width(pillW)
                        .height(pillH)
                        .graphicsLayer { alpha = (1f - lensInflate * 0.65f).coerceIn(0.2f, 1f) }
                        .clip(CircleShape)
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.11f)
                            else scheme.primaryContainer.copy(alpha = 0.72f)
                        )
                )
            }

            // Tab icons + labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val dist = abs(currentPos - idx).coerceIn(0f, 1f)
                    val activeFraction = 1f - dist
                    val itemScale = 1f + activeFraction * (0.04f + 0.08f * lensInflate)
                    val activeTint = scheme.primary
                    val inactiveTint = if (isDark) Color.White.copy(alpha = 0.62f) else scheme.onSurfaceVariant
                    val tint = androidx.compose.ui.graphics.lerp(inactiveTint, activeTint, activeFraction)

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
                            tint = tint,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = if (activeFraction > 0.5f) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Crisp 3D crystal lens rim + prismatic chromatic dispersion on top of the active droplet
        if (containerSize.width > 0) {
            LiquidGlassDropletOverlay(
                lensCenter = Offset(lensCenterX, lensCenterY),
                lensSize = Size(lensWidth, lensHeight),
                activeAmount = lensInflate,
                refractionStrength = refractionStrength,
                isDark = isDark,
                accentColor = scheme.primary,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
