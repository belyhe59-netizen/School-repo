package org.bxkr.octodiary.screens.navsections.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.R
import org.bxkr.octodiary.components.MarkDynamicsSparkline
import org.bxkr.octodiary.domain.GradeRadarEngine
import org.bxkr.octodiary.models.marklistsubject.Mark
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.watch.watchRotaryScroll
import java.util.Locale

private val NothingRed = Color(0xFFE55353)

private data class PortfolioSummary(
    val overallGpa: Double,
    val totalMarks: Int,
    val gradeCounts: Map<Int, Int>,
    val bestSubjects: List<Pair<String, Double>>,
    val focusSubjects: List<Pair<String, Double>>,
    val rankPlace: Int?,
    val visitDays: Int,
    val examCount: Int,
    val overallDynamics: List<Double>,
)

@Composable
fun PortfolioAnalyticsSheet() {
    val custom = LocalAppCustomization.current
    val metrics = LocalAdaptiveMetrics.current
    val dataVersion = DataService.dataVersion.intValue

    val summary = remember(
        DataService.marksSubject,
        DataService.marksDate,
        DataService.ranking,
        DataService.visits,
        DataService.govExams,
        custom.gpaFiveThreshold,
        custom.gpaFourThreshold,
        dataVersion
    ) {
        val markSubjects = if (DataService.hasMarksSubject) DataService.marksSubject else emptyList()
        val seenMarkIds = mutableSetOf<Long>()
        val counts = mutableMapOf(5 to 0, 4 to 0, 3 to 0, 2 to 0)
        val allPeriodMarks = mutableListOf<Mark>()

        markSubjects.forEach { subject ->
            val marks = subject.currentPeriod?.marks ?: subject.periods?.lastOrNull()?.marks.orEmpty()
            marks.forEach { mark ->
                if (seenMarkIds.add(mark.id)) {
                    allPeriodMarks.add(mark)
                    val value = mark.value.trim().toIntOrNull()
                    if (value != null && value in 2..5) {
                        counts[value] = (counts[value] ?: 0) + 1
                    }
                }
            }
        }

        if (seenMarkIds.isEmpty() && DataService.hasMarksDate) {
            DataService.marksDate.payload.forEach { mark ->
                if (seenMarkIds.add(mark.id)) {
                    val value = mark.value.trim().toIntOrNull()
                    if (value != null && value in 2..5) {
                        counts[value] = (counts[value] ?: 0) + 1
                    }
                }
            }
        }

        val total = counts.values.sum()
        val subjectAverages = markSubjects.mapNotNull { item ->
            val periodMarks = item.currentPeriod?.marks.orEmpty()
            var wSum = 0.0
            var wTotal = 0.0
            periodMarks.forEach { m ->
                val v = m.value.trim().toDoubleOrNull() ?: return@forEach
                val w = m.weight.coerceAtLeast(1).toDouble()
                wSum += v * w
                wTotal += w
            }
            val avg = when {
                wTotal > 0.0 -> wSum / wTotal
                else -> (item.currentPeriod?.value ?: item.average).replace(',', '.').toDoubleOrNull()
            }
            if (avg != null && avg > 0.0) item.subjectName to avg else null
        }

        val gpa = GradeRadarEngine.computeOverallGpa(markSubjects)
            ?: if (subjectAverages.isNotEmpty()) subjectAverages.map { it.second }.average() else 0.0

        val childGuid = DataService.currentChildOrNull()?.contingentGuid
        val rank = if (DataService.hasRanking && childGuid != null) {
            DataService.ranking.firstOrNull { it.personId == childGuid }?.rank?.rankPlace
        } else null

        val visits = if (DataService.hasVisits) {
            DataService.visits.payload.count { day -> day.visits.any { it.inX != "-" } }
        } else 0

        val exams = if (DataService.hasGovExams) DataService.govExams.data.size else 0
        val dynamics = GradeRadarEngine.computeMarkDynamics(allPeriodMarks)

        PortfolioSummary(
            overallGpa = gpa,
            totalMarks = total,
            gradeCounts = counts,
            bestSubjects = subjectAverages.sortedByDescending { it.second }.take(3),
            focusSubjects = subjectAverages
                .filter { it.second < custom.gpaFiveThreshold }
                .sortedBy { it.second }
                .take(3),
            rankPlace = rank,
            visitDays = visits,
            examCount = exams,
            overallDynamics = dynamics
        )
    }

    val scrollState = rememberScrollState()
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (metrics.isWatch) Modifier.watchRotaryScroll(scrollState) else Modifier)
            .verticalScroll(scrollState)
            .padding(if (metrics.isWatch) 6.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            stringResource(R.string.portfolio_and_analytics),
            style = if (metrics.isWatch) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(if (metrics.isWatch) 10.dp else 14.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AnalyticsKpi(
                    value = if (summary.overallGpa > 0.0) String.format(Locale.US, "%.2f", summary.overallGpa) else "—",
                    label = stringResource(R.string.overall_gpa),
                    warning = summary.overallGpa > 0.0 && summary.overallGpa < custom.gpaFourThreshold
                )
                AnalyticsKpi(
                    value = summary.totalMarks.toString(),
                    label = stringResource(R.string.total_marks_label)
                )
                AnalyticsKpi(
                    value = summary.rankPlace?.let { "#$it" } ?: "—",
                    label = stringResource(R.string.rating)
                )
                AnalyticsKpi(
                    value = summary.visitDays.toString(),
                    label = stringResource(R.string.visits_count_label)
                )
            }
        }

        if (summary.overallDynamics.size >= 2) {
            MarkDynamicsSparkline(
                points = summary.overallDynamics,
                targetThreshold = custom.gpaFiveThreshold,
                chartHeight = if (metrics.isWatch) 44.dp else 72.dp,
                compact = metrics.isWatch,
                title = "Динамика среднего балла"
            )
        }

        if (summary.totalMarks > 0) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    stringResource(R.string.grade_distribution),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 4, 3, 2).forEach { grade ->
                        val count = summary.gradeCounts[grade] ?: 0
                        val fraction = (count.toFloat() / summary.totalMarks.toFloat()).coerceIn(0f, 1f)
                        val percent = (fraction * 100f).toInt()
                        val isLow = grade == 2 && count > 0
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                grade.toString(),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                                fontWeight = FontWeight.Bold,
                                color = if (isLow) NothingRed else Color.White
                            )
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(CircleShape),
                                color = if (isLow) NothingRed else Color.White,
                                trackColor = Color.White.copy(alpha = 0.12f)
                            )
                            Text(
                                "$count ($percent%)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (isLow) NothingRed else Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }
        }

        if (summary.bestSubjects.isNotEmpty()) {
            SubjectHighlightsCard(
                title = stringResource(R.string.strongest_subjects),
                items = summary.bestSubjects,
                fourThreshold = custom.gpaFourThreshold
            )
        }

        if (summary.focusSubjects.isNotEmpty()) {
            SubjectHighlightsCard(
                title = stringResource(R.string.focus_subjects),
                items = summary.focusSubjects,
                fourThreshold = custom.gpaFourThreshold
            )
        }

        if (summary.examCount > 0) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.exam_results), style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Text(
                        summary.examCount.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AnalyticsKpi(
    value: String,
    label: String,
    warning: Boolean = false,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Bold
            ),
            color = if (warning) NothingRed else Color.White
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.62f)
        )
    }
}

@Composable
private fun SubjectHighlightsCard(
    title: String,
    items: List<Pair<String, Double>>,
    fourThreshold: Double,
) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            items.forEach { (name, avg) ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        name,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        String.format(Locale.US, "%.2f", avg),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (avg < fourThreshold) NothingRed else Color.White
                    )
                }
            }
        }
    }
}
