package org.bxkr.octodiary.ui.cosmic

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Computes radial outward push on an element at (targetX, targetY) as a Liquid Glass wave ring
 * expands from (originX, originY) at radius [waveRadiusPx], smoothly returning to (0, 0) as the
 * wave passes or fades.
 */
fun computeRipplePushVector(
    originX: Float,
    originY: Float,
    targetX: Float,
    targetY: Float,
    waveRadiusPx: Float,
    waveFade: Float,
    bandWidthPx: Float = 62f,
    maxPushPx: Float = 18f,
): Pair<Float, Float> {
    if (waveFade <= 0.01f || bandWidthPx <= 1f || maxPushPx <= 0.01f) return 0f to 0f
    val dx = targetX - originX
    val dy = targetY - originY
    val dist = hypot(dx, dy)
    if (dist < 1f) return 0f to 0f
    val delta = dist - waveRadiusPx
    val norm = delta / bandWidthPx
    val bell = exp(-norm * norm * 1.4f)
    val push = maxPushPx * bell * waveFade
    return (dx / dist) * push to (dy / dist) * push
}

internal data class WaterRipple(
    val origin: Offset,
    val startNanos: Long,
    val durationNanos: Long = 760_000_000L,
)

class WaterRippleController {
    internal val ripples = mutableStateListOf<WaterRipple>()
    var frameNanos by mutableLongStateOf(0L)
        internal set

    fun spawn(origin: Offset) {
        if (ripples.size >= 8) {
            ripples.removeAt(0)
        }
        ripples.add(WaterRipple(origin = origin, startNanos = -1L))
    }

    fun computeDisplacementFor(
        targetCenter: Offset,
        maxRadiusPx: Float,
        maxPushPx: Float = 18f,
    ): Offset {
        if (ripples.isEmpty()) return Offset.Zero
        val now = frameNanos
        var totalX = 0f
        var totalY = 0f
        ripples.forEach { ripple ->
            if (ripple.startNanos < 0L) return@forEach
            val rawT = ((now - ripple.startNanos).toFloat() / ripple.durationNanos.toFloat()).coerceIn(0f, 1f)
            val eased = 1f - (1f - rawT) * (1f - rawT) * (1f - rawT)
            val waveR = maxRadiusPx * eased
            val fade = 1f - rawT
            val (px, py) = computeRipplePushVector(
                originX = ripple.origin.x,
                originY = ripple.origin.y,
                targetX = targetCenter.x,
                targetY = targetCenter.y,
                waveRadiusPx = waveR,
                waveFade = fade,
                maxPushPx = maxPushPx
            )
            totalX += px
            totalY += py
        }
        return Offset(
            x = totalX.coerceIn(-maxPushPx * 1.3f, maxPushPx * 1.3f),
            y = totalY.coerceIn(-maxPushPx * 1.3f, maxPushPx * 1.3f)
        )
    }
}

@Composable
fun rememberWaterRippleController(): WaterRippleController = remember { WaterRippleController() }

/**
 * Renders Liquid Glass shockwave ripples on touch (frosted refraction band + specular glass crest)
 * and drives [WaterRippleController.frameNanos] for physically nudging nearby UI elements.
 */
@Composable
fun WaterRippleOverlay(
    controller: WaterRippleController,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return

    val hasActive = controller.ripples.isNotEmpty()
    LaunchedEffect(hasActive) {
        while (controller.ripples.isNotEmpty()) {
            withFrameNanos { now ->
                controller.frameNanos = now
                for (i in controller.ripples.indices) {
                    val r = controller.ripples[i]
                    if (r.startNanos < 0L) {
                        controller.ripples[i] = r.copy(startNanos = now)
                    }
                }
                controller.ripples.removeAll { it.startNanos >= 0L && now - it.startNanos > it.durationNanos }
            }
        }
    }

    val density = LocalDensity.current
    val maxRadiusPx = with(density) { 175.dp.toPx() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val now = controller.frameNanos
        controller.ripples.forEach { ripple ->
            val rawT = ((now - ripple.startNanos).toFloat() / ripple.durationNanos.toFloat()).coerceIn(0f, 1f)
            val eased = 1f - (1f - rawT) * (1f - rawT) * (1f - rawT)
            val fade = (1f - rawT)
            val r1 = (maxRadiusPx * eased).coerceAtLeast(3f)

            // Broad frosted glass refraction band
            drawCircle(
                color = Color.White.copy(alpha = 0.09f * fade),
                radius = r1,
                center = ripple.origin,
                style = Stroke(width = (18f - 10f * rawT).coerceAtLeast(4f))
            )
            // Crisp specular glass crest
            drawCircle(
                color = Color.White.copy(alpha = 0.56f * fade),
                radius = r1 + 4f,
                center = ripple.origin,
                style = Stroke(width = (2.4f - 1.2f * rawT).coerceAtLeast(0.9f))
            )
            // Secondary trailing inner meniscus
            if (rawT > 0.12f) {
                val innerT = ((rawT - 0.12f) / 0.88f).coerceIn(0f, 1f)
                val innerEased = 1f - (1f - innerT) * (1f - innerT) * (1f - innerT)
                val r2 = (maxRadiusPx * 0.68f * innerEased).coerceAtLeast(2f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.30f * (1f - innerT)),
                    radius = r2,
                    center = ripple.origin,
                    style = Stroke(width = 1.4f)
                )
            }
        }
    }
}

private data class StarFieldPoint(
    val xFrac: Float,
    val yFrac: Float,
    val radiusPx: Float,
    val baseAlpha: Float,
    val depthLayer: Float,
)

/**
 * Interactive deep-space starfield for the Solar System:
 * - Subtle 3D parallax driven by [gyroTilt]
 * - Touch-and-hold gravitational Black Hole well at [wellPosition] pulling stars smoothly toward the finger
 *   and releasing them cleanly back to home positions on lift.
 */
@Composable
fun BlackHoleStarfieldCanvas(
    wellPosition: Offset?,
    wellActive: Boolean,
    gyroTilt: GyroTilt,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val stars = remember {
        val rng = Random(20264001)
        List(110) {
            StarFieldPoint(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radiusPx = 0.8f + rng.nextFloat() * 1.4f,
                baseAlpha = 0.16f + rng.nextFloat() * 0.44f,
                depthLayer = 0.45f + rng.nextFloat() * 0.85f,
            )
        }
    }

    val wellStrength by animateFloatAsState(
        targetValue = if (enabled && wellActive && wellPosition != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "black_hole_well_strength"
    )
    val density = LocalDensity.current
    val parallaxMaxPx = with(density) { 10.dp.toPx() }
    val wellRadiusPx = with(density) { 210.dp.toPx() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        stars.forEach { star ->
            val homeX = star.xFrac * w + gyroTilt.x * parallaxMaxPx * star.depthLayer
            val homeY = star.yFrac * h + gyroTilt.y * parallaxMaxPx * star.depthLayer
            val (px, py) = if (wellPosition != null && wellStrength > 0.005f) {
                computeBlackHoleDisplacedPoint(
                    homeX = homeX,
                    homeY = homeY,
                    wellX = wellPosition.x,
                    wellY = wellPosition.y,
                    radiusPx = wellRadiusPx,
                    strength = wellStrength
                )
            } else {
                homeX to homeY
            }
            drawCircle(
                color = Color.White.copy(alpha = star.baseAlpha),
                radius = star.radiusPx,
                center = Offset(px, py)
            )
        }

        if (wellPosition != null && wellStrength > 0.04f) {
            val horizonR = with(density) { 22.dp.toPx() } * (0.75f + 0.35f * wellStrength)
            drawCircle(
                color = Color.Black.copy(alpha = 0.72f * wellStrength),
                radius = horizonR * 0.75f,
                center = wellPosition
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.34f * wellStrength),
                radius = horizonR,
                center = wellPosition,
                style = Stroke(width = 1.0f)
            )
        }
    }
}

/**
 * Interactive constellation backdrop for Homeworks:
 * Background star specks shift with [gyroTilt] and weave razor-thin white constellation threads
 * toward the user's touch point.
 */
@Composable
fun ConstellationTouchCanvas(
    touchPos: Offset?,
    gyroTilt: GyroTilt,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val stars = remember {
        val rng = Random(20264002)
        List(78) {
            StarFieldPoint(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radiusPx = 0.8f + rng.nextFloat() * 1.2f,
                baseAlpha = 0.14f + rng.nextFloat() * 0.38f,
                depthLayer = 0.4f + rng.nextFloat() * 0.8f,
            )
        }
    }

    val strength by animateFloatAsState(
        targetValue = if (enabled && touchPos != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
        label = "constellation_strength"
    )
    val density = LocalDensity.current
    val parallaxMaxPx = with(density) { 9.dp.toPx() }
    val threadRadiusPx = with(density) { 170.dp.toPx() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val positions = stars.map { star ->
            val hx = star.xFrac * w + gyroTilt.x * parallaxMaxPx * star.depthLayer
            val hy = star.yFrac * h + gyroTilt.y * parallaxMaxPx * star.depthLayer
            Triple(hx, hy, star)
        }

        if (touchPos != null && strength > 0.02f) {
            positions
                .map { (hx, hy, star) ->
                    val d = hypot(touchPos.x - hx, touchPos.y - hy)
                    Triple(Offset(hx, hy), d, star)
                }
                .filter { it.second <= threadRadiusPx }
                .sortedBy { it.second }
                .take(5)
                .forEach { (pt, dist, _) ->
                    val prox = (1f - dist / threadRadiusPx).coerceIn(0f, 1f)
                    val pulled = Offset(
                        x = pt.x + (touchPos.x - pt.x) * prox * 0.24f * strength,
                        y = pt.y + (touchPos.y - pt.y) * prox * 0.24f * strength
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.36f * prox * strength),
                        start = touchPos,
                        end = pulled,
                        strokeWidth = 0.85f
                    )
                }
        }

        positions.forEach { (hx, hy, star) ->
            drawCircle(
                color = Color.White.copy(alpha = star.baseAlpha),
                radius = star.radiusPx,
                center = Offset(hx, hy)
            )
        }
    }
}
