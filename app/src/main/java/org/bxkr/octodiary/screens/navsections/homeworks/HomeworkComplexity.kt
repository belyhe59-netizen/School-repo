package org.bxkr.octodiary.screens.navsections.homeworks

enum class ComplexityTier(
    val labelRu: String,
    val starPoints: Int,
    val sizeFactor: Float,
    val glowHex: Long,
) {
    Easy("Лёгкое", 4, 0.90f, 0xFF69F0AE),
    Medium("Среднее", 5, 1.00f, 0xFF7AD7FF),
    Hard("Сложное", 6, 1.12f, 0xFFFFC86B),
    Cosmic("Космическое", 8, 1.24f, 0xFFE58CFF),
}

data class ComplexityAnalysis(
    val tier: ComplexityTier,
    val score: Int,
    val charCount: Int,
    val numberCount: Int,
    val extractedNumbers: List<String>,
)

private val NUMBER_REGEX = Regex("""\d+""")
private val RANGE_REGEX = Regex("""\d+\s*[-–—]\s*\d+""")
private val HEAVY_KEYWORDS = listOf(
    "сочинени", "проект", "презентац", "контрольн", "наизусть",
    "доклад", "реферат", "выучить", "эссе", "конспект", "таблиц",
    "подготовить", "пересказ"
)

fun analyzeHomeworkComplexity(
    text: String,
    description: String = "",
    materialsCount: Int = 0,
): ComplexityAnalysis {
    val combined = listOf(text, description)
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" ")
        .trim()

    val charCount = combined.length
    val numbers = NUMBER_REGEX.findAll(combined).map { it.value }.toList()
    val numberCount = numbers.size
    val rangeCount = RANGE_REGEX.findAll(combined).count()
    val lower = combined.lowercase()
    val keywordHits = HEAVY_KEYWORDS.count { it in lower }

    var score = 0
    score += when {
        charCount >= 220 -> 4
        charCount >= 120 -> 3
        charCount >= 55 -> 2
        charCount > 0 -> 1
        else -> 0
    }
    score += when {
        numberCount >= 6 -> 5
        numberCount >= 4 -> 3
        numberCount >= 2 -> 2
        numberCount == 1 -> 1
        else -> 0
    }
    score += rangeCount * 2
    score += materialsCount.coerceAtMost(4)
    score += keywordHits * 2

    val tier = when {
        score >= 9 -> ComplexityTier.Cosmic
        score >= 6 -> ComplexityTier.Hard
        score >= 3 -> ComplexityTier.Medium
        else -> ComplexityTier.Easy
    }

    return ComplexityAnalysis(
        tier = tier,
        score = score,
        charCount = charCount,
        numberCount = numberCount,
        extractedNumbers = numbers.take(12),
    )
}
