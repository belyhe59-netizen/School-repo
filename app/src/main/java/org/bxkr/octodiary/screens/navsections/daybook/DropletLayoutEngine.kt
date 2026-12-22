package org.bxkr.octodiary.screens.navsections.daybook

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

data class DropletNode(
    val index: Int,
    val normalizedX: Float,
    val entryOffsetX: Float,
    val entryOffsetY: Float,
    val wobblePhase: Float,
)

data class BreakInfo(
    val durationMinutes: Int,
    val isActive: Boolean,
    val remainingSeconds: Long,
    val elapsedFraction: Float,
)

fun computeDropletLayout(count: Int, seed: Long): List<DropletNode> {
    if (count <= 0) return emptyList()
    val rng = Random(seed)
    val basePattern = floatArrayOf(0.30f, 0.70f, 0.44f, 0.26f, 0.68f, 0.50f)
    return List(count) { idx ->
        val anchor = basePattern[idx % basePattern.size]
        val jitter = (rng.nextFloat() - 0.5f) * 0.16f
        val normX = (anchor + jitter).coerceIn(0.22f, 0.78f)
        val entryX = (if (rng.nextBoolean()) 1f else -1f) * (0.45f + rng.nextFloat() * 0.75f)
        val entryY = (rng.nextFloat() - 0.4f) * 1.15f
        DropletNode(
            index = idx,
            normalizedX = normX,
            entryOffsetX = entryX,
            entryOffsetY = entryY,
            wobblePhase = rng.nextFloat() * (2f * PI.toFloat()),
        )
    }
}

fun computeLessonProgress(startMillis: Long, finishMillis: Long, nowMillis: Long): Float {
    if (finishMillis <= startMillis) return if (nowMillis >= finishMillis) 1f else 0f
    return when {
        nowMillis <= startMillis -> 0f
        nowMillis >= finishMillis -> 1f
        else -> ((nowMillis - startMillis).toDouble() / (finishMillis - startMillis).toDouble())
            .toFloat()
            .coerceIn(0f, 1f)
    }
}

fun computeBreakInfo(prevFinishMillis: Long, nextStartMillis: Long, nowMillis: Long): BreakInfo? {
    val gapMillis = nextStartMillis - prevFinishMillis
    if (gapMillis <= 0L) return null
    val durationMinutes = (gapMillis / 60_000L).toInt()
    if (durationMinutes !in 1..240) return null
    val isActive = nowMillis in prevFinishMillis until nextStartMillis
    val remainingSec = if (isActive) ((nextStartMillis - nowMillis) / 1000L).coerceAtLeast(0L) else 0L
    val elapsed = when {
        nowMillis <= prevFinishMillis -> 0f
        nowMillis >= nextStartMillis -> 1f
        else -> ((nowMillis - prevFinishMillis).toDouble() / gapMillis.toDouble()).toFloat().coerceIn(0f, 1f)
    }
    return BreakInfo(
        durationMinutes = durationMinutes,
        isActive = isActive,
        remainingSeconds = remainingSec,
        elapsedFraction = elapsed,
    )
}

fun formatRemainingBreakShort(remainingSeconds: Long): String {
    val mins = (remainingSeconds / 60L).toInt()
    val secs = (remainingSeconds % 60L).toInt()
    return if (mins > 0) "${mins}м ${secs}с" else "${secs}с"
}

fun waveHeightOffset(phase: Float, tNorm: Float, amplitude: Float): Float =
    sin(phase + tNorm * 2.0f * PI.toFloat()) * amplitude
