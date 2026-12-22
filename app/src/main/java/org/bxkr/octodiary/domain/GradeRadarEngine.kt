package org.bxkr.octodiary.domain

import org.bxkr.octodiary.models.marklistsubject.Mark
import org.bxkr.octodiary.models.marklistsubject.MarkListSubjectItem
import org.bxkr.octodiary.parseFromDayOrNull
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.round

enum class GradeRadarStatus {
    STEP_TO_UPGRADE,
    AT_RISK,
    STABLE,
}

data class GradeRadarItem(
    val subjectId: Long,
    val subjectName: String,
    val average: Double,
    val targetGrade: Int,
    val neededFives: Int,
    val status: GradeRadarStatus,
    val hintRu: String,
)

data class PeriodSummary(
    val title: String,
    val average: Double?,
    val fixedMark: String?,
    val marksCount: Int,
    val dynamic: String,
)

data class SubjectPeriodSummary(
    val subjectId: Long,
    val subjectName: String,
    val periods: List<PeriodSummary>,
    val overallAverage: Double?,
    val yearMark: String?,
    val projectedYearMark: Int?,
    val lastDelta: Double?,
)

/**
 * Computes actionable quarter-grade insights, configurable grade rounding,
 * chronological mark dynamics for sparklines, and multi-period comparison tables.
 */
object GradeRadarEngine {
    const val FIVE_THRESHOLD = 4.65
    const val FOUR_THRESHOLD = 3.65
    const val THREE_THRESHOLD = 2.65

    fun roundGrade(
        average: Double,
        fiveThreshold: Double = FIVE_THRESHOLD,
        fourThreshold: Double = FOUR_THRESHOLD,
    ): Int {
        if (!average.isFinite() || average <= 0.0) return 0
        val safeFive = fiveThreshold.coerceIn(4.50, 4.90)
        val safeFour = fourThreshold.coerceIn(3.50, 3.90)
        val safeThree = (safeFour - 1.0).coerceIn(2.50, 2.90)
        return when {
            average + 1e-9 >= safeFive -> 5
            average + 1e-9 >= safeFour -> 4
            average + 1e-9 >= safeThree -> 3
            else -> 2
        }
    }

    fun computeOverallGpa(subjects: List<MarkListSubjectItem>): Double? {
        val averages = subjects.mapNotNull { subj ->
            val period = subj.currentPeriod
            val marks = period?.let { runCatching { it.marks }.getOrNull().orEmpty() }.orEmpty()
            var weightedSum = 0.0
            var totalWeight = 0.0
            marks.forEach { m ->
                val num = m.value.trim().toDoubleOrNull() ?: return@forEach
                val w = m.weight.coerceAtLeast(1).toDouble()
                weightedSum += num * w
                totalWeight += w
            }
            when {
                totalWeight > 0.0 -> weightedSum / totalWeight
                period != null -> period.value.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                else -> subj.average.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
            }
        }
        if (averages.isEmpty()) return null
        return round(averages.average() * 100.0) / 100.0
    }

    fun compute(
        subjects: List<MarkListSubjectItem>,
        limit: Int = 6,
        fiveThreshold: Double = FIVE_THRESHOLD,
        fourThreshold: Double = FOUR_THRESHOLD,
    ): List<GradeRadarItem> {
        val safeFive = fiveThreshold.coerceIn(4.50, 4.90)
        val safeFour = fourThreshold.coerceIn(3.50, 3.90)
        val lowRiskCutoff = (safeFour - 0.05).coerceAtLeast(3.30)
        val borderUpper = safeFour + 0.07
        val fiveUpgradeLower = safeFive - 0.40

        val items = subjects.mapNotNull { subj ->
            val period = subj.currentPeriod ?: return@mapNotNull null
            val marks = runCatching { period.marks }.getOrNull().orEmpty()
            var weightedSum = 0.0
            var totalWeight = 0.0
            marks.forEach { m ->
                val num = m.value.trim().toDoubleOrNull() ?: return@forEach
                val w = m.weight.coerceAtLeast(1).toDouble()
                weightedSum += num * w
                totalWeight += w
            }
            val avg = if (totalWeight > 0.0) {
                weightedSum / totalWeight
            } else {
                period.value.trim().replace(',', '.').toDoubleOrNull() ?: return@mapNotNull null
            }
            val effectiveWeight = if (totalWeight > 0.0) totalWeight else 1.0
            val effectiveSum = if (totalWeight > 0.0) weightedSum else avg

            val (targetGrade, threshold) = if (avg + 1e-9 < safeFour) {
                4 to safeFour
            } else {
                5 to safeFive
            }

            val neededFives = if (avg + 1e-9 >= threshold) {
                0
            } else {
                val denom = (5.0 - threshold).coerceAtLeast(0.05)
                val raw = ceil(((threshold * effectiveWeight - effectiveSum) / denom) - 1e-9).toInt()
                raw.coerceAtLeast(1)
            }

            val status = when {
                avg < lowRiskCutoff -> GradeRadarStatus.AT_RISK
                avg + 1e-9 < safeFive && neededFives in 1..3 && avg >= fiveUpgradeLower -> GradeRadarStatus.STEP_TO_UPGRADE
                avg + 1e-9 < safeFour && neededFives in 1..2 -> GradeRadarStatus.STEP_TO_UPGRADE
                avg in lowRiskCutoff..borderUpper -> GradeRadarStatus.AT_RISK
                else -> GradeRadarStatus.STABLE
            }

            val hintRu = when (status) {
                GradeRadarStatus.STEP_TO_UPGRADE ->
                    "До $targetGrade: +$neededFives ${pluralFives(neededFives)}"
                GradeRadarStatus.AT_RISK ->
                    if (avg + 1e-9 < safeFour) {
                        "Риск снижения · +$neededFives ${pluralFives(neededFives)} до $targetGrade"
                    } else {
                        "Пограничный балл · +$neededFives ${pluralFives(neededFives)} до 5"
                    }
                GradeRadarStatus.STABLE ->
                    if (avg + 1e-9 >= safeFive) {
                        "Уверенная 5"
                    } else {
                        "Стабильно · +$neededFives ${pluralFives(neededFives)} до $targetGrade"
                    }
            }

            GradeRadarItem(
                subjectId = subj.subjectId,
                subjectName = subj.subjectName.trim().ifBlank { "Предмет" },
                average = avg,
                targetGrade = targetGrade,
                neededFives = neededFives,
                status = status,
                hintRu = hintRu
            )
        }

        return items
            .sortedWith(
                compareBy<GradeRadarItem>(
                    {
                        when (it.status) {
                            GradeRadarStatus.STEP_TO_UPGRADE -> 0
                            GradeRadarStatus.AT_RISK -> 1
                            GradeRadarStatus.STABLE -> 2
                        }
                    },
                    { if (it.status == GradeRadarStatus.AT_RISK) it.average else it.neededFives.toDouble() },
                    { -it.average }
                )
            )
            .take(limit.coerceAtLeast(1))
    }

    /**
     * Computes chronological cumulative weighted average points suitable for monochrome sparklines.
     */
    fun computeMarkDynamics(marks: List<Mark>): List<Double> {
        val sorted = marks.mapNotNull { m ->
            val value = m.value.trim().toDoubleOrNull()?.takeIf { it in 1.0..5.0 } ?: return@mapNotNull null
            val weight = m.weight.coerceAtLeast(1).toDouble()
            val ts = m.date.parseFromDayOrNull()?.time ?: 0L
            Triple(ts, m.id, value to weight)
        }.sortedWith(compareBy<Triple<Long, Long, Pair<Double, Double>>>({ it.first }, { it.second }))

        if (sorted.isEmpty()) return emptyList()
        var sum = 0.0
        var totalWeight = 0.0
        return sorted.map { (_, _, vw) ->
            sum += vw.first * vw.second
            totalWeight += vw.second
            round((sum / totalWeight) * 100.0) / 100.0
        }
    }

    /**
     * Builds per-subject multi-period summary rows (averages, fixed quarter marks, year mark, last-two-period delta).
     */
    fun computePeriodComparison(
        subjects: List<MarkListSubjectItem>,
        fiveThreshold: Double = FIVE_THRESHOLD,
        fourThreshold: Double = FOUR_THRESHOLD,
    ): List<SubjectPeriodSummary> {
        return subjects.map { subj ->
            val periodSummaries = subj.periods.orEmpty().map { period ->
                val marks = runCatching { period.marks }.getOrNull().orEmpty()
                var sum = 0.0
                var weight = 0.0
                marks.forEach { m ->
                    val v = m.value.trim().toDoubleOrNull() ?: return@forEach
                    val w = m.weight.coerceAtLeast(1).toDouble()
                    sum += v * w
                    weight += w
                }
                val computedAvg = when {
                    weight > 0.0 -> round((sum / weight) * 100.0) / 100.0
                    else -> period.value.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                }
                PeriodSummary(
                    title = period.title.trim().ifBlank { "Период" },
                    average = computedAvg,
                    fixedMark = period.fixedValue?.trim()?.takeIf { it.isNotBlank() },
                    marksCount = marks.size.takeIf { it > 0 } ?: period.count,
                    dynamic = runCatching { period.dynamic }.getOrNull().orEmpty(),
                )
            }

            val numericAvgs = periodSummaries.mapNotNull { it.average }
            val overallAvg = subj.averageByAll.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                ?: subj.average.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                ?: if (numericAvgs.isNotEmpty()) round(numericAvgs.average() * 100.0) / 100.0 else null

            val lastDelta = if (numericAvgs.size >= 2) {
                round((numericAvgs.last() - numericAvgs[numericAvgs.lastIndex - 1]) * 100.0) / 100.0
            } else {
                null
            }

            val cleanYear = subj.yearMark?.trim()?.takeIf { it.isNotBlank() }
            val projected = cleanYear?.toIntOrNull()
                ?: overallAvg?.let { roundGrade(it, fiveThreshold, fourThreshold).takeIf { g -> g > 0 } }

            SubjectPeriodSummary(
                subjectId = subj.subjectId,
                subjectName = subj.subjectName.trim().ifBlank { "Предмет" },
                periods = periodSummaries,
                overallAverage = overallAvg,
                yearMark = cleanYear,
                projectedYearMark = projected,
                lastDelta = lastDelta,
            )
        }.sortedBy { it.subjectName }
    }

    fun formatAverage(value: Double): String = String.format(Locale.US, "%.2f", value)

    private fun pluralFives(count: Int): String {
        val mod100 = count % 100
        val mod10 = count % 10
        return when {
            mod100 in 11..14 -> "пятерок"
            mod10 == 1 -> "пятерка"
            mod10 in 2..4 -> "пятерки"
            else -> "пятерок"
        }
    }
}
