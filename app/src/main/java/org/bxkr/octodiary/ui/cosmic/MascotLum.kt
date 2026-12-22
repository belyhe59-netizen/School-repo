package org.bxkr.octodiary.ui.cosmic

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.PerformanceProfile
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.audio.rememberSoundPlayer
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class LumMood {
    IDLE,
    PROUD,
    SLEEPING,
    FOCUSED,
    DIZZY,
    LOCKED,
}

private val LUM_STUDENT_QUIPS = listOf(
    "Люм: ещё один конспект, и можно спать",
    "Люм: орбита стабильна, двоек на радаре нет",
    "Люм: нажми 5 раз — проверим гравитацию",
    "Люм: кэш сохранён, интернет необязателен",
    "Люм: до перемены ближе, чем кажется",
    "Люм: сегодня отличный день не забыть сменку",
    "Люм: все планеты на местах",
    "Люм: фокус-таймер ждёт тебя",
)

fun pickLumMoodForContext(
    avgMark: Double?,
    isWeekendOrHoliday: Boolean,
    isChaos: Boolean,
): LumMood = when {
    isChaos -> LumMood.DIZZY
    isWeekendOrHoliday -> LumMood.SLEEPING
    avgMark != null && avgMark >= 4.5 -> LumMood.PROUD
    else -> LumMood.IDLE
}

/**
 * Vector monochrome astronomer-cat mascot **Люм (Lum)**.
 * Crisp geometric line work, animated blink & orbiting satellite dot, zero emojis.
 */
@Composable
fun MascotLum(
    mood: LumMood,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    lookTarget: Offset = Offset.Zero,
    onEasterEgg: ((String) -> Unit)? = null,
) {
    val custom = LocalAppCustomization.current
    val metrics = LocalAdaptiveMetrics.current
    val animActive = custom.effects.animationsEnabled && metrics.effectiveTier != PerformanceProfile.ECO
    val soundPlayer = rememberSoundPlayer()
    var tapCount by remember { mutableIntStateOf(0) }

    val orbitPhase = if (animActive) {
        val inf = rememberInfiniteTransition(label = "lum_orbit")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(6400, easing = LinearEasing), RepeatMode.Restart),
            label = "lum_orbit_phase"
        )
        p
    } else {
        0.6f
    }

    val isBlinking = animActive && mood != LumMood.SLEEPING && mood != LumMood.LOCKED &&
        ((orbitPhase % (2f * PI.toFloat())) > 5.95f)

    val clickMod = if (onEasterEgg != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) {
            tapCount++
            soundPlayer.play(CosmicSound.StarChime)
            if (tapCount >= 5) {
                val msg = LUM_STUDENT_QUIPS[(tapCount - 5) % LUM_STUDENT_QUIPS.size]
                onEasterEgg(msg)
            } else {
                onEasterEgg(LUM_STUDENT_QUIPS[tapCount % LUM_STUDENT_QUIPS.size])
            }
        }
    } else Modifier

    val earPath = remember { Path() }

    Canvas(modifier = modifier.size(size).then(clickMod)) {
        val w = this.size.width
        val h = this.size.height
        if (w <= 1f || h <= 1f) return@Canvas
        val cx = w * 0.5f
        val cy = h * 0.58f
        val r = minOf(w, h) * 0.30f
        val strokeW = (r * 0.095f).coerceIn(1.2f, 2.4f)

        // Orbital halo ring above ears
        val haloRx = r * 1.25f
        val haloRy = r * 0.34f
        val haloCy = cy - r * 1.26f
        drawOval(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = Offset(cx - haloRx, haloCy - haloRy),
            size = Size(haloRx * 2f, haloRy * 2f),
            style = Stroke(width = strokeW * 0.72f)
        )

        // Orbiting satellite dot
        val satAngle = orbitPhase + (tapCount * 0.9f)
        val satX = cx + cos(satAngle) * haloRx
        val satY = haloCy + sin(satAngle) * haloRy
        drawCircle(
            color = Color.White,
            radius = (r * 0.12f).coerceIn(1.8f, 3.6f),
            center = Offset(satX, satY)
        )

        // Left & right geometric ears
        earPath.reset()
        earPath.moveTo(cx - r * 0.78f, cy - r * 0.42f)
        earPath.lineTo(cx - r * 0.62f, cy - r * 1.12f)
        earPath.lineTo(cx - r * 0.16f, cy - r * 0.76f)
        earPath.close()
        drawPath(earPath, color = Color(0xFF101010))
        drawPath(earPath, color = Color.White, style = Stroke(width = strokeW, cap = StrokeCap.Round))

        earPath.reset()
        earPath.moveTo(cx + r * 0.78f, cy - r * 0.42f)
        earPath.lineTo(cx + r * 0.62f, cy - r * 1.12f)
        earPath.lineTo(cx + r * 0.16f, cy - r * 0.76f)
        earPath.close()
        drawPath(earPath, color = Color(0xFF101010))
        drawPath(earPath, color = Color.White, style = Stroke(width = strokeW, cap = StrokeCap.Round))

        // Head circle
        drawCircle(color = Color(0xFF0A0A0A), radius = r, center = Offset(cx, cy))
        drawCircle(color = Color.White, radius = r, center = Offset(cx, cy), style = Stroke(width = strokeW))

        // Eyes / Paws based on mood
        val eyeY = cy - r * 0.05f + (lookTarget.y.coerceIn(-1f, 1f) * r * 0.08f)
        val eyeOffX = r * 0.36f
        val lookShiftX = lookTarget.x.coerceIn(-1f, 1f) * r * 0.10f

        when {
            mood == LumMood.LOCKED -> {
                // Paws covering eyes
                val pawW = r * 0.46f
                val pawH = r * 0.30f
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.92f),
                    topLeft = Offset(cx - eyeOffX - pawW * 0.5f, eyeY - pawH * 0.45f),
                    size = Size(pawW, pawH),
                    cornerRadius = CornerRadius(pawH * 0.5f, pawH * 0.5f)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.92f),
                    topLeft = Offset(cx + eyeOffX - pawW * 0.5f, eyeY - pawH * 0.45f),
                    size = Size(pawW, pawH),
                    cornerRadius = CornerRadius(pawH * 0.5f, pawH * 0.5f)
                )
            }
            mood == LumMood.SLEEPING || isBlinking -> {
                drawLine(
                    color = Color.White.copy(alpha = 0.85f),
                    start = Offset(cx - eyeOffX - r * 0.14f, eyeY),
                    end = Offset(cx - eyeOffX + r * 0.14f, eyeY),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.85f),
                    start = Offset(cx + eyeOffX - r * 0.14f, eyeY),
                    end = Offset(cx + eyeOffX + r * 0.14f, eyeY),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
            mood == LumMood.FOCUSED -> {
                val fw = r * 0.28f
                val fh = r * 0.14f
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(cx - eyeOffX - fw * 0.5f + lookShiftX, eyeY - fh * 0.5f),
                    size = Size(fw, fh),
                    cornerRadius = CornerRadius(fh, fh)
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(cx + eyeOffX - fw * 0.5f + lookShiftX, eyeY - fh * 0.5f),
                    size = Size(fw, fh),
                    cornerRadius = CornerRadius(fh, fh)
                )
            }
            mood == LumMood.DIZZY -> {
                val er = r * 0.13f
                drawCircle(Color.White, radius = er * 1.2f, center = Offset(cx - eyeOffX, eyeY), style = Stroke(strokeW * 0.8f))
                drawCircle(Color.White, radius = er * 0.8f, center = Offset(cx + eyeOffX, eyeY), style = Stroke(strokeW * 0.8f))
            }
            else -> {
                val er = r * 0.14f
                drawCircle(Color.White, radius = er, center = Offset(cx - eyeOffX + lookShiftX, eyeY))
                drawCircle(Color.White, radius = er, center = Offset(cx + eyeOffX + lookShiftX, eyeY))
                if (mood == LumMood.PROUD) {
                    // Subtle proud smile arc
                    drawArc(
                        color = Color.White.copy(alpha = 0.85f),
                        startAngle = 20f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(cx - r * 0.22f, cy + r * 0.16f),
                        size = Size(r * 0.44f, r * 0.24f),
                        style = Stroke(width = strokeW * 0.78f, cap = StrokeCap.Round)
                    )
                }
            }
        }

        // Tiny nose dot (except when paws cover face)
        if (mood != LumMood.LOCKED) {
            drawCircle(
                color = Color.White.copy(alpha = 0.65f),
                radius = (r * 0.06f).coerceIn(0.9f, 2.0f),
                center = Offset(cx, cy + r * 0.14f)
            )
        }
    }
}
