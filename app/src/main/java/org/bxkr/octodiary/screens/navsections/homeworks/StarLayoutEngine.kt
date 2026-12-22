package org.bxkr.octodiary.screens.navsections.homeworks

import kotlin.math.PI
import kotlin.random.Random

data class StarNode(
    val index: Int,
    val normalizedX: Float,
    val verticalJitterDp: Float,
    val entryOffsetX: Float,
    val entryOffsetY: Float,
    val twinklePhase: Float,
    val tiltDeg: Float,
)

fun computeStarConstellation(count: Int, seed: Long): List<StarNode> {
    if (count <= 0) return emptyList()
    val rng = Random(seed)
    val anchors = floatArrayOf(0.28f, 0.72f, 0.46f, 0.25f, 0.75f, 0.54f)
    return List(count) { idx ->
        val base = anchors[idx % anchors.size]
        val jitter = (rng.nextFloat() - 0.5f) * 0.16f
        val normX = (base + jitter).coerceIn(0.22f, 0.78f)
        val entryX = (if (rng.nextBoolean()) 1f else -1f) * (0.4f + rng.nextFloat() * 0.7f)
        val entryY = (rng.nextFloat() - 0.5f) * 0.9f
        StarNode(
            index = idx,
            normalizedX = normX,
            verticalJitterDp = (rng.nextFloat() - 0.5f) * 14f,
            entryOffsetX = entryX,
            entryOffsetY = entryY,
            twinklePhase = rng.nextFloat() * (2f * PI.toFloat()),
            tiltDeg = (rng.nextFloat() - 0.5f) * 14f,
        )
    }
}
