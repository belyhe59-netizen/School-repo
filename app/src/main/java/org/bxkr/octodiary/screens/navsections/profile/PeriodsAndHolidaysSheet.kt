package org.bxkr.octodiary.screens.navsections.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.formatToLongHumanDateNoTime
import org.bxkr.octodiary.models.periods.PeriodScheduleItem
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.parseLongDateOrNull
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.watch.watchRotaryLazyScroll
import java.util.Date

private val NothingRed = Color(0xFFE55353)

fun PeriodScheduleItem.isHolidayEvent(): Boolean {
    val combined = "${type.orEmpty()} ${title.orEmpty()} ${description.orEmpty()}".lowercase()
    return "holiday" in combined || "vacation" in combined || "каникул" in combined || "выходн" in combined
}

fun PeriodScheduleItem.parsedDate(): Date? {
    val raw = date?.takeIf { it.isNotBlank() } ?: return null
    return raw.parseLongDateOrNull() ?: raw.take(10).parseFromDayOrNull()
}

fun findUpcomingHoliday(
    items: List<PeriodScheduleItem>,
    now: Date = Date()
): PeriodScheduleItem? {
    val nowTime = now.time - 24L * 3600L * 1000L
    return items
        .filter { it.isHolidayEvent() }
        .mapNotNull { item -> item.parsedDate()?.let { item to it } }
        .filter { (_, d) -> d.time >= nowTime }
        .minByOrNull { (_, d) -> d.time }
        ?.first
}

@Composable
fun PeriodsAndHolidaysSheet() {
    val metrics = LocalAdaptiveMetrics.current
    val listState = rememberLazyListState()
    val schedules = remember(DataService.periodsSchedules) {
        DataService.periodsSchedules.sortedBy { it.parsedDate()?.time ?: Long.MAX_VALUE }
    }
    val markPeriods = remember(DataService.marksSubject, DataService.hasMarksSubject) {
        if (!DataService.hasMarksSubject) emptyList()
        else DataService.marksSubject
            .flatMap { it.periods.orEmpty() }
            .distinctBy { "${it.title}_${it.startIso}_${it.endIso}" }
            .sortedBy { it.startIso.parseFromDayOrNull()?.time ?: Long.MAX_VALUE }
    }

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
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.periods_and_holidays),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        when {
            schedules.isNotEmpty() -> {
                items(schedules) { item ->
                    val isHoliday = item.isHolidayEvent()
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isHoliday) Icons.Rounded.Weekend else Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = if (isHoliday) NothingRed else Color.White,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(20.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = item.title ?: item.type ?: "—",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isHoliday) NothingRed else Color.White
                                )
                                val dateText = item.parsedDate()?.formatToLongHumanDateNoTime() ?: item.date
                                if (!dateText.isNullOrBlank()) {
                                    Text(
                                        text = dateText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                }
                                if (!item.description.isNullOrBlank()) {
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.62f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            markPeriods.isNotEmpty() -> {
                val now = Date()
                items(markPeriods) { period ->
                    val start = period.startIso.parseFromDayOrNull()
                    val end = period.endIso.parseFromDayOrNull()
                    val isCurrent = start != null && end != null && now.after(start) && now.before(end)
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = period.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                val startStr = start?.formatToLongHumanDateNoTime() ?: period.start
                                val endStr = end?.formatToLongHumanDateNoTime() ?: period.end
                                Text(
                                    text = "$startStr — $endStr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.68f)
                                )
                            }
                            if (isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White)
                                        .border(0.75.dp, Color.White, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.current_period_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black
                                    )
                                }
                            }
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
                            text = stringResource(R.string.periods_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                    }
                }
            }
        }
    }
}
