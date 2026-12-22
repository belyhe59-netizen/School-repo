package org.bxkr.octodiary.screens.navsections.daybook

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.components.tourTarget
import org.bxkr.octodiary.formatToDay
import org.bxkr.octodiary.ui.cosmic.DraggableLiquidGlassBar
import org.bxkr.octodiary.ui.cosmic.LiquidGlassIconButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.ui.cosmic.chaosDetachable
import org.bxkr.octodiary.ui.cosmic.editableElement
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

@Composable
fun CalendarBar(
    selectedDate: Date,
    todayDate: Date,
    weekStartsAlwaysMonday: Boolean,
    onDateSelected: (Date) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
) {
    val buttons = LocalAppCustomization.current.buttons
    val metrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current
    val isWatch = metrics.isWatch
    val config = LocalConfiguration.current
    val locale = config.locales[0]
    val weekDays = remember(selectedDate.formatToDay(), weekStartsAlwaysMonday) {
        computeWeekDays(selectedDate, weekStartsAlwaysMonday)
    }
    val selectedKey = selectedDate.formatToDay()
    val selectedIndex = remember(weekDays, selectedKey) {
        weekDays.indexOfFirst { it.formatToDay() == selectedKey }.coerceIn(0, 6)
    }

    val weekRangeLabel = remember(weekDays, locale) {
        val fmt = SimpleDateFormat("d MMM", locale)
        "${fmt.format(weekDays.first())} – ${fmt.format(weekDays.last())}"
    }
    val isCurrentWeek = remember(weekDays, todayDate) {
        val todayKey = todayDate.formatToDay()
        weekDays.any { it.formatToDay() == todayKey }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tourTarget("calendar_bar")
            .padding(
                horizontal = if (isWatch) 14.dp else 12.dp,
                vertical = if (isWatch) 1.dp else 2.dp
            )
    ) {
        // Week switcher header: < | 7 – 13 дек [Сегодня] | >
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .editableElement("calendar_week_bar", "Полоса недели")
                .padding(horizontal = 2.dp, vertical = if (isWatch) 1.dp else 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (buttons.showWeekArrows) {
                LiquidGlassIconButton(
                    size = if (isWatch) 22.dp else 30.dp,
                    modifier = Modifier.chaosDetachable("week_prev"),
                    onClick = onPrevWeek
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Предыдущая неделя",
                        modifier = Modifier.size(if (isWatch) 14.dp else 18.dp)
                    )
                }
            } else {
                Spacer(Modifier.size(if (isWatch) 22.dp else 30.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = weekRangeLabel,
                    style = (if (isWatch) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge).copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color.White.copy(alpha = 0.86f)
                )
                if (!isCurrentWeek && buttons.showTodayBtn && !isWatch) {
                    LiquidGlassPill(
                        selected = true,
                        modifier = Modifier.chaosDetachable("today_pill"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 3.dp),
                        onClick = { onDateSelected(todayDate) }
                    ) {
                        Text(
                            text = "Сегодня",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }

            if (buttons.showWeekArrows) {
                LiquidGlassIconButton(
                    size = if (isWatch) 22.dp else 30.dp,
                    modifier = Modifier.chaosDetachable("week_next"),
                    onClick = onNextWeek
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Следующая неделя",
                        modifier = Modifier.size(if (isWatch) 14.dp else 18.dp)
                    )
                }
            } else {
                Spacer(Modifier.size(if (isWatch) 22.dp else 30.dp))
            }
        }

        Spacer(Modifier.height(if (isWatch) 2.dp else 4.dp))

        // Draggable Liquid Glass 7-day selector
        DraggableLiquidGlassBar(
            itemCount = 7,
            selectedIndex = selectedIndex,
            onSelect = { idx ->
                weekDays.getOrNull(idx)?.let(onDateSelected)
            },
            modifier = Modifier.editableElement("calendar_days_strip", "Дни недели"),
            barHeight = if (isWatch) 34.dp else 48.dp,
            cornerRadius = if (isWatch) 14.dp else 18.dp
        ) { idx, isSelected, _ ->
            val dayDate = weekDays[idx]
            val cal = remember(dayDate) { Calendar.getInstance().apply { time = dayDate } }
            val number = cal.get(Calendar.DAY_OF_MONTH).toString()
            val shortName = cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, locale) ?: ""
            val isToday = dayDate.formatToDay() == todayDate.formatToDay()
            val dayStatus = remember(dayDate, DataService.periodsSchedules) {
                classifyDay(dayDate, DataService.periodsSchedules)
            }
            val isRedDay = dayStatus.kind != DayKind.SCHOOL_DAY
            val redInk = Color(0xFFE55353)

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = when {
                        isRedDay -> if (isSelected) redInk else redInk.copy(alpha = 0.88f)
                        isSelected -> Color.White
                        else -> Color.White.copy(alpha = 0.72f)
                    }
                )
                Text(
                    text = shortName.lowercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = when {
                        isRedDay -> redInk.copy(alpha = if (isSelected) 0.96f else 0.72f)
                        isSelected -> Color.White.copy(alpha = 0.92f)
                        isToday -> Color.White.copy(alpha = 0.75f)
                        else -> Color.White.copy(alpha = 0.42f)
                    }
                )
                if (isRedDay) {
                    Box(
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(3.5.dp)
                            .clip(CircleShape)
                            .background(redInk)
                    )
                }
            }
        }
    }
}
