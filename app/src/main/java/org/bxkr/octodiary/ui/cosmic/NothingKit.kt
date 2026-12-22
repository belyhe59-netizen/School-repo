package org.bxkr.octodiary.ui.cosmic

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.bxkr.octodiary.LoadingStyle
import org.bxkr.octodiary.LocalAppCustomization
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DOT_FONT_5X7: Map<Char, List<String>> = mapOf(
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to listOf("01110", "10000", "10000", "11110", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
    ':' to listOf("00000", "00100", "00100", "00000", "00100", "00100", "00000"),
    '.' to listOf("00000", "00000", "00000", "00000", "00000", "00100", "00100"),
    ' ' to listOf("000", "000", "000", "000", "000", "000", "000"),
    'A' to listOf("01110", "10001", "10001", "11111", "10001", "10001", "10001"),
    'B' to listOf("11110", "10001", "10001", "11110", "10001", "10001", "11110"),
    'C' to listOf("01110", "10001", "10000", "10000", "10000", "10001", "01110"),
    'D' to listOf("11110", "10001", "10001", "10001", "10001", "10001", "11110"),
    'E' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "11111"),
    'F' to listOf("11111", "10000", "10000", "11110", "10000", "10000", "10000"),
    'G' to listOf("01110", "10001", "10000", "10111", "10001", "10001", "01110"),
    'H' to listOf("10001", "10001", "10001", "11111", "10001", "10001", "10001"),
    'I' to listOf("01110", "00100", "00100", "00100", "00100", "00100", "01110"),
    'J' to listOf("00111", "00010", "00010", "00010", "10010", "10010", "01100"),
    'K' to listOf("10001", "10010", "10100", "11000", "10100", "10010", "10001"),
    'L' to listOf("10000", "10000", "10000", "10000", "10000", "10000", "11111"),
    'M' to listOf("10001", "11011", "10101", "10101", "10001", "10001", "10001"),
    'N' to listOf("10001", "11001", "10101", "10011", "10001", "10001", "10001"),
    'O' to listOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
    'P' to listOf("11110", "10001", "10001", "11110", "10000", "10000", "10000"),
    'Q' to listOf("01110", "10001", "10001", "10001", "10101", "10010", "01101"),
    'R' to listOf("11110", "10001", "10001", "11110", "10100", "10010", "10001"),
    'S' to listOf("01111", "10000", "10000", "01110", "00001", "00001", "11110"),
    'T' to listOf("11111", "00100", "00100", "00100", "00100", "00100", "00100"),
    'U' to listOf("10001", "10001", "10001", "10001", "10001", "10001", "01110"),
    'V' to listOf("10001", "10001", "10001", "10001", "10001", "01010", "00100"),
    'W' to listOf("10001", "10001", "10001", "10101", "10101", "11011", "10001"),
    'X' to listOf("10001", "10001", "01010", "00100", "01010", "10001", "10001"),
    'Y' to listOf("10001", "10001", "01010", "00100", "00100", "00100", "00100"),
    'Z' to listOf("11111", "00001", "00010", "00100", "01000", "10000", "11111"),
    '-' to listOf("00000", "00000", "00000", "11111", "00000", "00000", "00000"),
)

private val DEFAULT_LOADING_FACTS = listOf(
    "Первая версия MySchool Clean собрана на чистом AMOLED-чёрном",
    "Орбиты планет в оценках считаются по астрономической эпохе J2000",
    "Это вообще кто-то читает?",
    "Если трясти телефон 5 секунд, кнопки отцепятся и полетят по гироскопу",
    "Ноль трекеров, ноль рекламы, ноль лишних разрешений",
    "Удерживай пустой фон в оценках — звёзды затянет в чёрную дыру",
    "Форму любого урока можно нарисовать пальцем прямо в Настройках",
    "Нажми на фон в уроках — волна Liquid Glass оттолкнёт соседние узлы",
    "В оценках камеру можно приблизить до 10x и рассмотреть планеты со всех сторон",
)

@Composable
fun NothingDotMatrixClock(
    timeText: String,
    modifier: Modifier = Modifier,
    dotSize: Dp = 4.2.dp,
    gap: Dp = 2.4.dp,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.13f),
) {
    val glyphs = remember(timeText) {
        timeText.map { ch -> DOT_FONT_5X7[ch] ?: DOT_FONT_5X7[' ']!! }
    }
    val cols = glyphs.sumOf { it.first().length } + (glyphs.size - 1).coerceAtLeast(0)
    val density = LocalDensity.current
    val stepPx = with(density) { (dotSize + gap).toPx() }
    val activeR = with(density) { (dotSize * 0.50f).toPx() }
    val inactiveR = with(density) { (dotSize * 0.24f).toPx() }

    val widthDp = (dotSize + gap) * cols.coerceAtLeast(1)
    val heightDp = (dotSize + gap) * 7

    Canvas(modifier = modifier.size(width = widthDp, height = heightDp)) {
        var colOffset = 0
        glyphs.forEach { glyph ->
            val gw = glyph.first().length
            for (r in 0 until 7) {
                val rowStr = glyph[r]
                for (c in 0 until gw) {
                    val cx = (colOffset + c + 0.5f) * stepPx
                    val cy = (r + 0.5f) * stepPx
                    val on = rowStr[c] == '1'
                    drawCircle(
                        color = if (on) activeColor else inactiveColor,
                        radius = if (on) activeR else inactiveR,
                        center = Offset(cx, cy)
                    )
                }
            }
            colOffset += gw + 1
        }
    }
}

@Composable
fun NothingDotMatrixWord(
    text: String,
    revealFraction: Float,
    modifier: Modifier = Modifier,
    dotSize: Dp = 3.2.dp,
    gap: Dp = 1.6.dp,
) {
    val normalized = remember(text) {
        text.trim().ifBlank { "LOADING" }.uppercase(Locale.getDefault()).take(16)
    }
    val hasUnmapped = remember(normalized) {
        normalized.any { ch -> ch !in DOT_FONT_5X7 }
    }
    if (hasUnmapped) {
        val visibleChars = (normalized.length * revealFraction.coerceIn(0f, 1f)).toInt().coerceAtLeast(1)
        androidx.compose.material3.Text(
            text = normalized.take(visibleChars),
            style = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                letterSpacing = 4.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
            ),
            color = Color.White,
            modifier = modifier
        )
        return
    }
    val glyphs = remember(normalized) {
        normalized.map { ch -> DOT_FONT_5X7[ch] ?: DOT_FONT_5X7[' ']!! }
    }
    val totalCols = glyphs.sumOf { it.first().length } + (glyphs.size - 1).coerceAtLeast(0)
    val density = LocalDensity.current
    val stepPx = with(density) { (dotSize + gap).toPx() }
    val activeR = with(density) { (dotSize * 0.48f).toPx() }
    val inactiveR = with(density) { (dotSize * 0.20f).toPx() }

    Canvas(
        modifier = modifier.size(
            width = (dotSize + gap) * totalCols.coerceAtLeast(1),
            height = (dotSize + gap) * 7
        )
    ) {
        val visibleCols = totalCols * revealFraction.coerceIn(0f, 1.05f)
        var colOffset = 0
        glyphs.forEach { glyph ->
            val gw = glyph.first().length
            for (r in 0 until 7) {
                val rowStr = glyph[r]
                for (c in 0 until gw) {
                    val globalCol = colOffset + c
                    val colAlpha = ((visibleCols - globalCol) * 1.4f).coerceIn(0f, 1f)
                    val cx = (globalCol + 0.5f) * stepPx
                    val cy = (r + 0.5f) * stepPx
                    val on = rowStr[c] == '1'
                    if (on && colAlpha > 0.05f) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.94f * colAlpha),
                            radius = activeR * (0.55f + 0.45f * colAlpha),
                            center = Offset(cx, cy)
                        )
                    } else {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.11f),
                            radius = inactiveR,
                            center = Offset(cx, cy)
                        )
                    }
                }
            }
            colOffset += gw + 1
        }
    }
}

@Composable
fun NothingLoadingScreen(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val cfg = LocalAppCustomization.current.loadingScreen
    var timeStr by remember { mutableStateOf(formatCurrentTime()) }
    LaunchedEffect(cfg.showClock) {
        while (cfg.showClock) {
            timeStr = formatCurrentTime()
            delay(1000L)
        }
    }

    val factsPool = remember(cfg.customFactsRaw) {
        val custom = cfg.customFactsRaw
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (custom.isNotEmpty()) custom else DEFAULT_LOADING_FACTS
    }
    var factIndex by remember(factsPool) { mutableIntStateOf(0) }
    LaunchedEffect(cfg.showFacts, factsPool) {
        while (cfg.showFacts && factsPool.size > 1) {
            delay(4200L)
            factIndex = (factIndex + 1) % factsPool.size
        }
    }

    val infinite = rememberInfiniteTransition(label = "nothing_loading_anim")
    // Smooth cycle: 0..0.38 draws word in dots, 0.38..0.88 animates dots . .. ... and back, 0.88..1.0 breathes
    val cycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "loading_cycle"
    )
    val wordReveal = (cycle / 0.26f).coerceIn(0.28f, 1f)
    val dotsPhase = ((cycle - 0.24f) / 0.76f).coerceIn(0f, 1f)

    val isWatch = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current.isWatch
    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(
                horizontal = if (isWatch) 24.dp else 24.dp,
                vertical = if (isWatch) 18.dp else 22.dp
            )
    ) {
        if (cfg.showClock) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isWatch) 6.dp else 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isWatch) 4.dp else 8.dp)
            ) {
                NothingDotMatrixClock(
                    timeText = timeStr,
                    dotSize = when {
                        isWatch -> 2.0.dp
                        cfg.style == LoadingStyle.COMPACT -> 3.2.dp
                        else -> 4.2.dp
                    },
                    gap = when {
                        isWatch -> 1.0.dp
                        cfg.style == LoadingStyle.COMPACT -> 1.8.dp
                        else -> 2.2.dp
                    }
                )
            }
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isWatch) 10.dp else 18.dp)
        ) {
            when (cfg.style) {
                LoadingStyle.NOTHING_DOTS -> {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(if (isWatch) 4.dp else 6.dp)
                    ) {
                        NothingDotMatrixWord(
                            text = cfg.customTitle.ifBlank { "Loading" },
                            revealFraction = wordReveal,
                            dotSize = if (isWatch) 2.1.dp else 3.4.dp,
                            gap = if (isWatch) 1.0.dp else 1.6.dp
                        )
                        ThreeDotsPulse(phase = dotsPhase)
                    }
                }
                LoadingStyle.MINIMAL -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = cfg.customTitle.ifBlank { "Loading" },
                            style = (if (isWatch) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge).copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 2.sp
                            ),
                            color = Color.White
                        )
                        ThreeDotsPulse(phase = dotsPhase)
                    }
                }
                LoadingStyle.COMPACT -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black)
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .padding(horizontal = if (isWatch) 12.dp else 18.dp, vertical = if (isWatch) 6.dp else 10.dp)
                    ) {
                        Text(
                            text = cfg.customTitle.ifBlank { "Loading" },
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                            color = Color.White
                        )
                        ThreeDotsPulse(phase = dotsPhase)
                    }
                }
            }

            // Hairline monochrome progress indicator
            val clampedProgress = progress.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .width(if (isWatch) 112.dp else 176.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (clampedProgress > 0.02f) clampedProgress else 0.12f)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }

        if (cfg.showFacts && factsPool.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isWatch) 18.dp else 36.dp)
            ) {
                AnimatedContent(
                    targetState = factsPool[factIndex % factsPool.size],
                    transitionSpec = {
                        fadeIn(tween(360)) togetherWith fadeOut(tween(260))
                    },
                    label = "loading_fact_anim"
                ) { fact ->
                    Text(
                        text = fact,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 18.sp
                        ),
                        color = Color.White.copy(alpha = 0.46f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThreeDotsPulse(phase: Float) {
    // 0..0.5: dots appear 1 -> 2 -> 3; 0.5..1.0: dots disappear 3 -> 2 -> 1 -> 0
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(bottom = 2.dp)
    ) {
        for (i in 0 until 3) {
            val enterStart = i * 0.14f
            val exitStart = 0.52f + (2 - i) * 0.14f
            val alpha = when {
                phase < enterStart -> 0.10f
                phase < enterStart + 0.14f -> 0.10f + 0.90f * ((phase - enterStart) / 0.14f)
                phase < exitStart -> 1f
                phase < exitStart + 0.14f -> 1f - 0.90f * ((phase - exitStart) / 0.14f)
                else -> 0.10f
            }.coerceIn(0.10f, 1f)
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = alpha))
            )
        }
    }
}

private fun formatCurrentTime(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

@Composable
fun InlineLoadingIndicator(
    label: String = "Loading",
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "inline_loading_dots")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inline_loading_phase"
    )
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp
                ),
                color = Color.White.copy(alpha = 0.88f)
            )
            ThreeDotsPulse(phase = phase)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until 6) {
                val active = ((phase * 6f).toInt() % 6) == i
                Box(
                    modifier = Modifier
                        .size(if (active) 5.dp else 3.5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (active) 0.92f else 0.22f))
                )
            }
        }
    }
}
