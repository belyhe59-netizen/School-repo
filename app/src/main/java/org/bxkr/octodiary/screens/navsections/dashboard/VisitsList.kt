package org.bxkr.octodiary.screens.navsections.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.demoScheduleDate
import org.bxkr.octodiary.domain.AcademicInsightsEngine
import org.bxkr.octodiary.formatToDay
import org.bxkr.octodiary.formatToHumanDay
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.models.visits.VisitsResponse
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.OrganicAppear
import org.bxkr.octodiary.watch.watchRotaryLazyScroll
import java.util.Date

private val NothingRed = Color(0xFFE55353)

@Composable
fun VisitsList() {
    val context = LocalContext.current
    val metrics = LocalAdaptiveMetrics.current
    val dataVersion = DataService.dataVersion.intValue
    val todayIso = remember(context.isDemo) {
        (if (context.isDemo) demoScheduleDate else Date()).formatToDay()
    }
    val summary = remember(DataService.visits, DataService.eventCalendar, todayIso, dataVersion) {
        AcademicInsightsEngine.buildAttendanceSummary(
            visits = if (DataService.hasVisits) DataService.visits else VisitsResponse(emptyList()),
            events = if (DataService.hasEventCalendar) DataService.eventCalendar else emptyList(),
            todayIso = todayIso
        )
    }

    val listState = rememberLazyListState()
    val pad = if (metrics.isWatch) 6.dp else 16.dp

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (metrics.isWatch) Modifier.watchRotaryLazyScroll(listState) else Modifier)
            .padding(horizontal = pad),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "visits_header") {
            KineticLetterText(
                text = stringResource(R.string.visits_history_title),
                style = if (metrics.isWatch) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        // Attendance summary metrics card
        if (summary.recordedDays > 0 || summary.missedLessons.isNotEmpty()) {
            item(key = "visits_summary") {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(if (metrics.isWatch) 10.dp else 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AttendanceKpi(
                            value = if (summary.recordedDays > 0) "${summary.attendancePercent}%" else "—",
                            label = "Явка",
                            warning = summary.recordedDays > 0 && summary.attendancePercent < 80
                        )
                        AttendanceKpi(
                            value = "${summary.presentDays}",
                            label = "Дней"
                        )
                        AttendanceKpi(
                            value = "${summary.missedLessons.size}",
                            label = "Пропусков",
                            warning = summary.missedLessons.isNotEmpty()
                        )
                    }
                    if (!summary.avgEntryTime.isNullOrBlank() || !summary.avgExitTime.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Средний вход ${summary.avgEntryTime ?: "—"} · выход ${summary.avgExitTime ?: "—"}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }

        // Turnstile visit days
        if (summary.days.isNotEmpty()) {
            item(key = "visits_turnstile_title") {
                Text(
                    text = "Проходы через турникет",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            itemsIndexed(summary.days, key = { idx, d -> "day_${d.dateIso}_$idx" }) { idx, day ->
                OrganicAppear(visible = true, index = idx.coerceAtMost(8)) {
                    val isWarning = day.isWarning || (!day.present && day.missedLessonsCount > 0)
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isWarning) Modifier.border(
                                    1.dp,
                                    NothingRed.copy(alpha = 0.75f),
                                    RoundedCornerShape(16.dp)
                                ) else Modifier
                            ),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = day.dateIso.parseFromDayOrNull()?.formatToHumanDay() ?: day.dateIso,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isWarning) NothingRed else Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (day.present) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = day.entryTime ?: "—",
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowForward,
                                        stringResource(id = R.string.to),
                                        tint = Color.White.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .padding(horizontal = 6.dp)
                                            .size(14.dp)
                                    )
                                    Text(
                                        text = day.exitTime ?: "—",
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            } else {
                                Text(
                                    text = "Нет входа",
                                    color = NothingRed,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        val meta = listOfNotNull(
                            day.duration?.takeIf { it.isNotBlank() && it != "-" },
                            day.schoolName?.takeIf { it.isNotBlank() },
                            day.address?.takeIf { it.isNotBlank() },
                            if (day.missedLessonsCount > 0) "пропущено уроков: ${day.missedLessonsCount}" else null
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (day.isWarning) NothingRed else Color.White.copy(alpha = 0.58f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Missed lessons list (works on BOTH MySchool MO & MES!)
        if (summary.missedLessons.isNotEmpty()) {
            item(key = "missed_lessons_title") {
                Text(
                    text = "Пропущенные уроки (${summary.missedLessons.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = NothingRed,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            itemsIndexed(summary.missedLessons, key = { idx, m -> "miss_${m.dateIso}_${m.subjectName}_$idx" }) { _, miss ->
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = miss.subjectName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOfNotNull(
                                    miss.dateIso.parseFromDayOrNull()?.formatToHumanDay() ?: miss.dateIso,
                                    miss.timeLabel?.takeIf { it.isNotBlank() }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = Color.White.copy(alpha = 0.58f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF2B1010))
                                .border(0.8.dp, NothingRed, RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Н",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                fontWeight = FontWeight.Bold,
                                color = NothingRed
                            )
                        }
                    }
                }
            }
        }

        if (summary.days.isEmpty() && summary.missedLessons.isEmpty()) {
            item(key = "visits_empty") {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "Данных о проходах и пропусках за выбранный период пока нет.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AttendanceKpi(
    value: String,
    label: String,
    warning: Boolean = false,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Bold
            ),
            color = if (warning) NothingRed else Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.60f)
        )
    }
}
