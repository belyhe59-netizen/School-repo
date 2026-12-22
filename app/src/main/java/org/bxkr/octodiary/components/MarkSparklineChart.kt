package org.bxkr.octodiary.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val NothingRed = Color(0xFFE55353)

/**
 * Monochrome Nothing AMOLED sparkline showing chronological running GPA / mark dynamics.
 * Pure #000000/#FFFFFF with #E55353 red only for low/at-risk points (< 3.50) or negative drops.
 */
@Composable
fun MarkDynamicsSparkline(
    points: List<Double>,
    modifier: Modifier = Modifier,
    targetThreshold: Double = 4.65,
    chartHeight: Dp = 64.dp,
    compact: Boolean = false,
    title: String? = null,
) {
    val cleanPoints = remember(points) {
        points.filter { it.isFinite() && it in 1.0..5.5 }
    }
    if (cleanPoints.size < 2) return

    val firstVal = cleanPoints.first()
    val lastVal = cleanPoints.last()
    val delta = lastVal - firstVal
    val isNegativeDrop = delta < -0.05
    val isAtRisk = lastVal < 3.50
    val deltaText = String.format(Locale.US, "%+.2f", delta)
    val latestText = String.format(Locale.US, "%.2f", lastVal)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (compact) Modifier
                else Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF060606))
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ),
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp)
    ) {
        if (!compact || title != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title ?: "Динамика балла",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color.White.copy(alpha = 0.68f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = when {
                            isNegativeDrop -> NothingRed
                            delta > 0.05 -> Color.White
                            else -> Color.White.copy(alpha = 0.55f)
                        }
                    )
                    if (!compact) {
                        Text(
                            text = latestText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isAtRisk) NothingRed else Color.White
                        )
                    }
                }
            }
        }

        val path = remember { Path() }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 4f || h <= 4f) return@Canvas

            val padX = if (compact) 4f else 6f
            val padY = if (compact) 4f else 6f
            val innerW = (w - padX * 2f).coerceAtLeast(1f)
            val innerH = (h - padY * 2f).coerceAtLeast(1f)

            val minY = 2.0
            val maxY = 5.0
            val spanY = (maxY - minY).coerceAtLeast(0.5)

            fun yFor(value: Double): Float {
                val norm = ((value.coerceIn(minY, maxY) - minY) / spanY).toFloat()
                return padY + innerH * (1f - norm)
            }

            // Reference horizontal guides at 3.0, 4.0, 5.0
            listOf(3.0, 4.0, 5.0).forEach { ref ->
                val ry = yFor(ref)
                drawLine(
                    color = Color.White.copy(alpha = if (compact) 0.08f else 0.12f),
                    start = Offset(padX, ry),
                    end = Offset(w - padX, ry),
                    strokeWidth = 1f
                )
            }

            // Dashed target threshold line (e.g., 4.65)
            val targetY = yFor(targetThreshold)
            drawLine(
                color = Color.White.copy(alpha = if (compact) 0.24f else 0.34f),
                start = Offset(padX, targetY),
                end = Offset(w - padX, targetY),
                strokeWidth = 1.1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )

            // Polyline through chronological running averages
            path.reset()
            val stepX = innerW / (cleanPoints.size - 1).coerceAtLeast(1)
            val coords = cleanPoints.mapIndexed { idx, v ->
                Offset(padX + idx * stepX, yFor(v))
            }
            coords.forEachIndexed { idx, pt ->
                if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }

            drawPath(
                path = path,
                color = if (isAtRisk) NothingRed else Color.White,
                style = Stroke(
                    width = if (compact) 1.8.dp.toPx() else 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Nodes (limit clutter if many points: always show first, last, and local risk/key points)
            val drawAllNodes = coords.size <= 14
            val nodeRadius = if (compact) 2.1.dp.toPx() else 2.8.dp.toPx()
            coords.forEachIndexed { idx, pt ->
                val v = cleanPoints[idx]
                val isLast = idx == coords.lastIndex
                val isFirst = idx == 0
                val lowPoint = v < 3.50
                if (drawAllNodes || isFirst || isLast || lowPoint) {
                    val dotColor = if (lowPoint) NothingRed else Color.White
                    if (isLast) {
                        drawCircle(
                            color = Color.Black,
                            radius = nodeRadius * 1.55f,
                            center = pt
                        )
                        drawCircle(
                            color = dotColor,
                            radius = nodeRadius * 1.35f,
                            center = pt
                        )
                    } else {
                        drawCircle(
                            color = Color.Black,
                            radius = nodeRadius * 1.15f,
                            center = pt
                        )
                        drawCircle(
                            color = dotColor.copy(alpha = 0.90f),
                            radius = nodeRadius * 0.85f,
                            center = pt
                        )
                    }
                }
            }
        }

        if (!compact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Старт: ${String.format(Locale.US, "%.2f", firstVal)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    ),
                    color = Color.White.copy(alpha = 0.45f)
                )
                Text(
                    text = "Порог ${String.format(Locale.US, "%.2f", targetThreshold)} · ${cleanPoints.size} оц.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    ),
                    color = Color.White.copy(alpha = 0.45f)
                )
            }
        }
    }
}
