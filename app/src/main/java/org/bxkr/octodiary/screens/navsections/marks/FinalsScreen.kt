package org.bxkr.octodiary.screens.navsections.marks

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.convertToRoman
import org.bxkr.octodiary.models.marklistsubject.MarkListSubjectItem
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.watch.watchRotaryLazyScroll
import java.util.Locale

private val NothingRed = Color(0xFFE55353)

private enum class FinalsFilter(val labelRu: String) {
    ALL("Все"),
    WITH_FINALS("Итоговые"),
    AT_RISK("Риск"),
}

@Composable
fun FinalsScreen(
    subjects: List<MarkListSubjectItem> = DataService.marksSubject,
    scrollState: ScrollState = rememberScrollState(),
    onOpenSubject: ((Long) -> Unit)? = null,
) {
    val metrics = LocalAdaptiveMetrics.current
    val dataVersion = DataService.dataVersion.intValue
    var filter by remember { mutableStateOf(FinalsFilter.ALL) }

    val periodTitles = remember(subjects, dataVersion) {
        subjects
            .maxByOrNull { it.periods?.size ?: 0 }
            ?.periods
            ?.map { it.title }
            .orEmpty()
    }

    val periodGpas = remember(subjects, periodTitles, dataVersion) {
        periodTitles.map { title ->
            val vals = subjects.mapNotNull { subj ->
                val p = subj.periods?.firstOrNull { it.title == title }
                p?.fixedValue?.toDoubleOrNull() ?: p?.value?.replace(',', '.')?.toDoubleOrNull()
            }
            title to if (vals.isEmpty()) null else vals.average()
        }
    }

    val yearGpa = remember(subjects, dataVersion) {
        val vals = subjects.mapNotNull { it.yearMark?.replace(',', '.')?.toDoubleOrNull() }
        if (vals.isEmpty()) null else vals.average()
    }

    val periodDelta = remember(periodGpas) {
        val nonNull = periodGpas.mapNotNull { it.second }
        if (nonNull.size >= 2) nonNull.last() - nonNull[nonNull.size - 2] else null
    }

    val filteredSubjects = remember(subjects, filter, dataVersion) {
        val base = subjects.sortedBy { it.subjectName }
        when (filter) {
            FinalsFilter.ALL -> base
            FinalsFilter.WITH_FINALS -> base.filter { subj ->
                !subj.yearMark.isNullOrBlank() ||
                    subj.periods.orEmpty().any { !it.fixedValue.isNullOrBlank() }
            }
            FinalsFilter.AT_RISK -> base.filter { subj ->
                val latestVal = subj.yearMark?.toDoubleOrNull()
                    ?: subj.currentPeriod?.fixedValue?.toDoubleOrNull()
                    ?: subj.currentPeriod?.value?.replace(',', '.')?.toDoubleOrNull()
                    ?: subj.average.replace(',', '.').toDoubleOrNull()
                latestVal != null && latestVal < 3.65
            }
        }
    }

    val listState = rememberLazyListState()

    if (subjects.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.no_periods_yet),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.62f)
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .then(if (metrics.isWatch) Modifier.watchRotaryLazyScroll(listState) else Modifier)
            .padding(horizontal = if (metrics.isWatch) 8.dp else 12.dp),
        contentPadding = PaddingValues(
            top = 6.dp,
            bottom = if (metrics.isWatch) metrics.roundBottomPadding + 8.dp else 108.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (metrics.isWatch) 6.dp else 8.dp)
    ) {
        // Period comparison summary card
        item(key = "finals_summary") {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(if (metrics.isWatch) 10.dp else 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (metrics.isWatch) "Итоги" else "Итоговые и сравнение периодов",
                        style = if (metrics.isWatch) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    if (periodDelta != null) {
                        val deltaStr = String.format(Locale.US, "%+.2f", periodDelta)
                        Text(
                            text = deltaStr,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (periodDelta < -0.05) NothingRed else Color.White
                        )
                    }
                }
                if (periodGpas.isNotEmpty() || yearGpa != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        periodGpas.forEachIndexed { idx, (_, avg) ->
                            PeriodMetricChip(
                                label = convertToRoman(idx + 1),
                                value = avg?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                isWarning = avg != null && avg < 3.50,
                                compact = metrics.isWatch
                            )
                        }
                        if (yearGpa != null) {
                            PeriodMetricChip(
                                label = stringResource(R.string.year),
                                value = String.format(Locale.US, "%.2f", yearGpa),
                                isWarning = yearGpa < 3.50,
                                highlighted = true,
                                compact = metrics.isWatch
                            )
                        }
                    }
                }
            }
        }

        // Filter bar
        item(key = "finals_filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FinalsFilter.values().forEach { f ->
                    LiquidGlassPill(
                        selected = filter == f,
                        contentPadding = PaddingValues(
                            horizontal = if (metrics.isWatch) 8.dp else 11.dp,
                            vertical = if (metrics.isWatch) 4.dp else 5.dp
                        ),
                        onClick = { filter = f }
                    ) {
                        Text(f.labelRu, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        if (filteredSubjects.isEmpty()) {
            item(key = "finals_empty") {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Text(
                        text = "По выбранному фильтру записей нет",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            }
        } else {
            items(filteredSubjects, key = { it.subjectId }) { subject ->
                val periodValues = periodTitles.map { pTitle ->
                    val p = subject.periods?.firstOrNull { it.title == pTitle }
                    val fixed = p?.fixedValue?.takeIf { it.isNotBlank() }
                    val avg = p?.value?.replace(',', '.')?.toDoubleOrNull()
                    Triple(pTitle, fixed, avg)
                }
                val numericPeriods = periodValues.mapNotNull { (_, fixed, avg) ->
                    fixed?.toDoubleOrNull() ?: avg
                }
                val subjectDelta = if (numericPeriods.size >= 2) {
                    numericPeriods.last() - numericPeriods[numericPeriods.size - 2]
                } else null

                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(if (metrics.isWatch) 10.dp else 12.dp),
                    onClick = onOpenSubject?.let { cb -> { cb(subject.subjectId) } }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = subject.subjectName,
                            style = if (metrics.isWatch) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (subjectDelta != null && kotlin.math.abs(subjectDelta) >= 0.05) {
                                Text(
                                    text = String.format(Locale.US, "%+.2f", subjectDelta),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (subjectDelta < 0.0) NothingRed else Color.White.copy(alpha = 0.80f)
                                )
                            }
                            if (!subject.yearMark.isNullOrBlank()) {
                                val isLowYear = subject.yearMark.trim() == "2" || subject.yearMark.trim() == "1"
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isLowYear) Color(0xFF2B1010) else Color.White)
                                        .border(
                                            1.dp,
                                            if (isLowYear) NothingRed else Color.White,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${stringResource(R.string.year)}: ${subject.yearMark}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = if (isLowYear) NothingRed else Color.Black
                                    )
                                }
                            }
                        }
                    }

                    if (periodValues.isNotEmpty()) {
                        Spacer(Modifier.height(if (metrics.isWatch) 5.dp else 8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(scrollState),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            periodValues.forEachIndexed { idx, (_, fixed, avg) ->
                                val displayText = fixed ?: avg?.let { String.format(Locale.US, "%.2f", it) } ?: "—"
                                val isFixed = fixed != null
                                val numeric = fixed?.toDoubleOrNull() ?: avg
                                val isRisk = numeric != null && numeric < 3.50
                                Box(
                                    modifier = Modifier
                                        .widthIn(min = if (metrics.isWatch) 38.dp else 54.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            when {
                                                isRisk -> Color(0xFF1F0909)
                                                isFixed -> Color(0xFF171717)
                                                else -> Color(0xFF080808)
                                            }
                                        )
                                        .border(
                                            width = if (isFixed || isRisk) 1.dp else 0.7.dp,
                                            color = when {
                                                isRisk -> NothingRed
                                                isFixed -> Color.White.copy(alpha = 0.65f)
                                                else -> Color.White.copy(alpha = 0.16f)
                                            },
                                            shape = RoundedCornerShape(9.dp)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = convertToRoman(idx + 1),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 9.sp
                                            ),
                                            color = Color.White.copy(alpha = 0.45f)
                                        )
                                        Text(
                                            text = displayText,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = if (isFixed) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = if (metrics.isWatch) 10.sp else 12.sp
                                            ),
                                            color = when {
                                                isRisk -> NothingRed
                                                isFixed -> Color.White
                                                avg != null -> Color.White.copy(alpha = 0.78f)
                                                else -> Color.White.copy(alpha = 0.30f)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodMetricChip(
    label: String,
    value: String,
    isWarning: Boolean,
    highlighted: Boolean = false,
    compact: Boolean = false,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    isWarning -> Color(0xFF1F0909)
                    highlighted -> Color.White
                    else -> Color(0xFF0B0B0B)
                }
            )
            .border(
                width = 0.8.dp,
                color = when {
                    isWarning -> NothingRed
                    highlighted -> Color.White
                    else -> Color.White.copy(alpha = 0.22f)
                },
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 4.dp else 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp
            ),
            color = if (highlighted && !isWarning) Color.Black.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.55f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Bold
            ),
            color = when {
                isWarning -> NothingRed
                highlighted -> Color.Black
                else -> Color.White
            }
        )
    }
}

@Composable
fun Cell(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.padding(8.dp)) {
        content()
    }
}
