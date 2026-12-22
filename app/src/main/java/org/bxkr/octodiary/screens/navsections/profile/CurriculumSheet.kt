package org.bxkr.octodiary.screens.navsections.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.models.curriculum.CurriculumSubject
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.watch.watchRotaryLazyScroll

@Composable
fun CurriculumSheet() {
    val metrics = LocalAdaptiveMetrics.current
    val listState = rememberLazyListState()
    val curriculum = DataService.parallelCurriculum
    val subjectsFallback = DataService.subjectsList
    val markSubjectsFallback = if (DataService.hasMarksSubject) DataService.marksSubject else emptyList()

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (metrics.isWatch) Modifier.watchRotaryLazyScroll(listState) else Modifier),
        contentPadding = PaddingValues(
            start = if (metrics.isWatch) 10.dp else 16.dp,
            end = if (metrics.isWatch) 10.dp else 16.dp,
            top = if (metrics.isWatch) metrics.roundTopPadding + 4.dp else 16.dp,
            bottom = if (metrics.isWatch) metrics.roundBottomPadding + 8.dp else 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.curriculum_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        when {
            curriculum != null && !curriculum.sections.isNullOrEmpty() -> {
                val programTitle = curriculum.title ?: curriculum.shortName
                if (!programTitle.isNullOrBlank()) {
                    item {
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = programTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                val metaParts = buildList<String> {
                                    curriculum.educationLevel?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    curriculum.hours?.takeIf { it > 0 }?.let {
                                        add(stringResource(R.string.curriculum_total_hours_t, it))
                                    }
                                    curriculum.daysInWeek?.takeIf { it > 0 }?.let {
                                        add(stringResource(R.string.curriculum_days_per_week_t, it))
                                    }
                                }
                                if (metaParts.isNotEmpty()) {
                                    Text(
                                        text = metaParts.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.68f)
                                    )
                                }
                            }
                        }
                    }
                }

                curriculum.sections.forEach { section ->
                    if (!section.knowledgeFieldName.isNullOrBlank()) {
                        item {
                            Text(
                                text = section.knowledgeFieldName,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                    val subjects = section.subjects.orEmpty()
                    items(subjects) { subject ->
                        CurriculumSubjectCard(subject)
                    }
                }
            }

            subjectsFallback.isNotEmpty() -> {
                items(subjectsFallback) { item ->
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Text(
                            text = item.subjectName ?: "—",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                    }
                }
            }

            markSubjectsFallback.isNotEmpty() -> {
                items(markSubjectsFallback) { item ->
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.subjectName,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = item.average,
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            else -> {
                item {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.curriculum_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CurriculumSubjectCard(subject: CurriculumSubject) {
    val total = subject.totalHours ?: 0
    val passed = (subject.passedHours ?: 0).coerceIn(0, total.coerceAtLeast(1))
    val progress = if (total > 0) (passed.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = subject.subjectName ?: "—",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                if (total > 0) {
                    Text(
                        text = stringResource(R.string.curriculum_hours_progress_t, passed, total),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
            if (total > 0) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.14f)
                )
            }
            val teachers = subject.teachers?.filter { it.isNotBlank() }.orEmpty()
            if (teachers.isNotEmpty()) {
                Text(
                    text = teachers.joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.68f)
                )
            }
            val weekly = subject.maxHoursPerWeek ?: subject.minHoursPerWeek
            if (weekly != null && weekly > 0) {
                Text(
                    text = stringResource(R.string.curriculum_hours_week_t, weekly),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.56f)
                )
            }
        }
    }
}
