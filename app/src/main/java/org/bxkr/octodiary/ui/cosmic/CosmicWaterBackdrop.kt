package org.bxkr.octodiary.ui.cosmic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.PerformanceProfile
import org.bxkr.octodiary.get
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import kotlin.random.Random

const val PREF_COSMIC_INTENSITY = "cosmic_visual_intensity"

private data class StarParticle(
    val xFrac: Float,
    val yFrac: Float,
    val radiusPx: Float,
    val alpha: Float,
    val isAccent: Boolean,
)

/**
 * Restrained True AMOLED #000000 backdrop with subtle silver-graphite star dust and zero
 * neon color washes, pre-cached via [drawWithCache] for zero idle GPU cost.
 */
@Composable
fun CosmicWaterBackdrop(
    modifier: Modifier = Modifier,
    starCount: Int = 48,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val metrics = LocalAdaptiveMetrics.current
    val intensity = remember(context) {
        (context.mainPrefs.get<Float>(PREF_COSMIC_INTENSITY) ?: 0.85f).coerceIn(0.25f, 1.3f)
    }
    val gyroTilt = LocalGyroTilt.current
    val density = LocalDensity.current
    val parallaxPx = with(density) { 9.dp.toPx() }
    val effectiveCount = when (metrics.effectiveTier) {
        PerformanceProfile.ECO -> minOf(starCount, 18)
        PerformanceProfile.BALANCED -> minOf(starCount, 32)
        else -> starCount
    }

    val stars = remember(effectiveCount) {
        val rng = Random(2026042)
        List(effectiveCount) { i ->
            StarParticle(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radiusPx = 0.65f + rng.nextFloat() * 1.35f,
                alpha = 0.10f + rng.nextFloat() * 0.34f,
                isAccent = i % 8 == 0,
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .drawWithCache {
                val w = size.width
                val h = size.height
                if (w <= 1f || h <= 1f) {
                    return@drawWithCache onDrawBehind {}
                }

                // Pure #000000 AMOLED backdrop: neutral star dust, pre-cached once per size.
                onDrawBehind {
                    stars.forEach { star ->
                        val a = (star.alpha * intensity).coerceIn(0.03f, 0.42f)
                        drawCircle(
                            color = Color.White.copy(alpha = a),
                            radius = star.radiusPx,
                            center = Offset(
                                x = star.xFrac * w + gyroTilt.x * parallaxPx * (0.4f + star.radiusPx * 0.45f),
                                y = star.yFrac * h + gyroTilt.y * parallaxPx * (0.4f + star.radiusPx * 0.45f)
                            )
                        )
                    }
                }
            }
    ) {
        content()
    }
}
