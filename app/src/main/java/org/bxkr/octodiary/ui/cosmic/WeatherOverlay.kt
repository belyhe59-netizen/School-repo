package org.bxkr.octodiary.ui.cosmic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.PerformanceProfile
import org.bxkr.octodiary.WeatherConfig
import org.bxkr.octodiary.WeatherType
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class WeatherParticle(
    var xFrac: Float,
    var yFrac: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    var phase: Float,
    var spin: Float,
    var spinSpeed: Float,
    var alpha: Float,
)

@Composable
fun WeatherOverlay(
    config: WeatherConfig,
    modifier: Modifier = Modifier,
) {
    val custom = LocalAppCustomization.current
    val metrics = LocalAdaptiveMetrics.current
    if (config.type == WeatherType.OFF || config.particleCount <= 0 || !custom.effects.animationsEnabled) return

    val currentGyroTilt by androidx.compose.runtime.rememberUpdatedState(LocalGyroTilt.current)
    val maxCap = when (metrics.effectiveTier) {
        PerformanceProfile.ECO -> 18
        PerformanceProfile.BALANCED -> 48
        else -> 120
    }
    val count = config.particleCount.coerceIn(6, maxCap)
    val particles = remember(count, config.type) {
        val rng = Random(20265500 + config.type.ordinal * 97)
        List(count) {
            WeatherParticle(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                vx = (rng.nextFloat() - 0.5f) * 0.08f,
                vy = when (config.type) {
                    WeatherType.RAIN -> 0.55f + rng.nextFloat() * 0.45f
                    WeatherType.BUTTERFLIES -> 0.03f + rng.nextFloat() * 0.06f
                    else -> 0.06f + rng.nextFloat() * 0.11f
                },
                size = 0.65f + rng.nextFloat() * 0.85f,
                phase = rng.nextFloat() * 6.28f,
                spin = rng.nextFloat() * 360f,
                spinSpeed = (rng.nextFloat() - 0.5f) * 75f,
                alpha = 0.35f + rng.nextFloat() * 0.65f
            )
        }
    }

    var tickNanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(config.type, count, config.speed, config.wind, config.reactToGyro) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = now
                val speedMul = config.speed.coerceIn(0.2f, 3.0f)
                val windX = config.wind.coerceIn(-1.2f, 1.2f) * 0.12f
                val gyroX = if (config.reactToGyro) currentGyroTilt.x * 0.14f else 0f
                val gyroY = if (config.reactToGyro) currentGyroTilt.y * 0.05f else 0f

                particles.forEach { p ->
                    p.phase += dt * 2.4f * speedMul
                    p.spin = (p.spin + p.spinSpeed * dt * speedMul) % 360f
                    val sway = when (config.type) {
                        WeatherType.RAIN -> 0f
                        WeatherType.BUTTERFLIES -> cos(p.phase) * 0.11f
                        else -> sin(p.phase) * 0.05f
                    }
                    p.xFrac += (p.vx + windX + gyroX + sway) * dt * speedMul
                    val verticalDrift = if (config.type == WeatherType.BUTTERFLIES) {
                        p.vy + sin(p.phase * 1.3f) * 0.06f
                    } else {
                        p.vy + gyroY
                    }
                    p.yFrac += verticalDrift * dt * speedMul

                    if (p.yFrac > 1.06f) {
                        p.yFrac = -0.05f
                    } else if (p.yFrac < -0.08f) {
                        p.yFrac = 1.03f
                    }
                    if (p.xFrac > 1.06f) {
                        p.xFrac -= 1.12f
                    } else if (p.xFrac < -0.06f) {
                        p.xFrac += 1.12f
                    }
                }
                tickNanos = now
            }
        }
    }

    val brightness = config.brightness.coerceIn(0.1f, 1.0f)
    val sizeMul = config.sizeScale.coerceIn(0.4f, 2.4f)
    val scratchPath1 = remember { Path() }
    val scratchPath2 = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read tickNanos so Canvas invalidates each frame
        if (tickNanos < 0L) return@Canvas
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        particles.forEach { p ->
            val cx = p.xFrac * w
            val cy = p.yFrac * h
            val a = (p.alpha * brightness).coerceIn(0.04f, 0.95f)
            val s = p.size * sizeMul
            when (config.type) {
                WeatherType.OFF -> Unit
                WeatherType.SNOW -> drawSnowflake(cx, cy, s * 4.5f, p.spin, a)
                WeatherType.RAIN -> drawRaindrop(cx, cy, s * 16f, config.wind, a)
                WeatherType.LEAVES -> drawLeaf(scratchPath1, cx, cy, s * 7.5f, p.spin, p.phase, a)
                WeatherType.BUTTERFLIES -> drawButterfly(scratchPath1, scratchPath2, cx, cy, s * 8.5f, p.spin, p.phase, a)
                WeatherType.SAKURA -> drawSakuraPetal(scratchPath1, cx, cy, s * 6.8f, p.spin, p.phase, a)
            }
        }
    }
}

private fun DrawScope.drawSnowflake(cx: Float, cy: Float, r: Float, spin: Float, alpha: Float) {
    val color = Color.White.copy(alpha = alpha)
    if (r < 4.5f) {
        drawCircle(color = color, radius = r * 0.65f, center = Offset(cx, cy))
        return
    }
    rotate(degrees = spin, pivot = Offset(cx, cy)) {
        for (i in 0 until 3) {
            val ang = (PI / 3.0) * i
            val dx = (cos(ang) * r).toFloat()
            val dy = (sin(ang) * r).toFloat()
            drawLine(
                color = color,
                start = Offset(cx - dx, cy - dy),
                end = Offset(cx + dx, cy + dy),
                strokeWidth = 1.1f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawRaindrop(cx: Float, cy: Float, len: Float, wind: Float, alpha: Float) {
    val slant = wind * 10f
    drawLine(
        color = Color.White.copy(alpha = alpha * 0.72f),
        start = Offset(cx, cy),
        end = Offset(cx + slant, cy + len),
        strokeWidth = 1.1f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawLeaf(path: Path, cx: Float, cy: Float, r: Float, spin: Float, phase: Float, alpha: Float) {
    val tiltScale = (0.45f + 0.55f * abs(cos(phase))).coerceIn(0.35f, 1f)
    rotate(degrees = spin, pivot = Offset(cx, cy)) {
        path.reset()
        path.moveTo(cx, cy - r)
        path.quadraticBezierTo(cx + r * 0.9f * tiltScale, cy - r * 0.15f, cx, cy + r)
        path.quadraticBezierTo(cx - r * 0.9f * tiltScale, cy - r * 0.15f, cx, cy - r)
        path.close()
        drawPath(path, color = Color(0xFFE5DFD2).copy(alpha = alpha * 0.72f))
        drawLine(
            color = Color.White.copy(alpha = alpha * 0.45f),
            start = Offset(cx, cy - r * 0.7f),
            end = Offset(cx, cy + r * 0.85f),
            strokeWidth = 0.85f
        )
    }
}

private fun DrawScope.drawButterfly(leftWing: Path, rightWing: Path, cx: Float, cy: Float, r: Float, spin: Float, phase: Float, alpha: Float) {
    val flap = (0.28f + 0.72f * abs(sin(phase * 3.1f))).coerceIn(0.25f, 1f)
    rotate(degrees = spin * 0.25f, pivot = Offset(cx, cy)) {
        val wingW = r * flap
        leftWing.reset()
        leftWing.moveTo(cx, cy)
        leftWing.cubicTo(cx - wingW * 1.1f, cy - r * 0.95f, cx - wingW * 1.25f, cy + r * 0.2f, cx, cy + r * 0.3f)
        leftWing.close()
        rightWing.reset()
        rightWing.moveTo(cx, cy)
        rightWing.cubicTo(cx + wingW * 1.1f, cy - r * 0.95f, cx + wingW * 1.25f, cy + r * 0.2f, cx, cy + r * 0.3f)
        rightWing.close()
        val wingColor = Color.White.copy(alpha = alpha * 0.82f)
        drawPath(leftWing, color = wingColor)
        drawPath(rightWing, color = wingColor)
        drawPath(leftWing, color = Color.White.copy(alpha = alpha), style = Stroke(0.8f))
        drawPath(rightWing, color = Color.White.copy(alpha = alpha), style = Stroke(0.8f))
    }
}

private fun DrawScope.drawSakuraPetal(petal: Path, cx: Float, cy: Float, r: Float, spin: Float, phase: Float, alpha: Float) {
    val flutter = (0.5f + 0.5f * abs(sin(phase * 1.4f))).coerceIn(0.4f, 1f)
    rotate(degrees = spin, pivot = Offset(cx, cy)) {
        petal.reset()
        petal.moveTo(cx, cy + r * 0.85f)
        petal.cubicTo(cx - r * 0.85f * flutter, cy + r * 0.2f, cx - r * 0.65f * flutter, cy - r * 0.85f, cx - r * 0.14f, cy - r * 0.6f)
        petal.lineTo(cx, cy - r * 0.35f)
        petal.lineTo(cx + r * 0.14f, cy - r * 0.6f)
        petal.cubicTo(cx + r * 0.65f * flutter, cy - r * 0.85f, cx + r * 0.85f * flutter, cy + r * 0.2f, cx, cy + r * 0.85f)
        petal.close()
        drawPath(petal, color = Color(0xFFFFE6EE).copy(alpha = alpha * 0.80f))
        drawPath(petal, color = Color.White.copy(alpha = alpha * 0.45f), style = Stroke(0.75f))
    }
}
