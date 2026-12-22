package org.bxkr.octodiary.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import org.bxkr.octodiary.BellSlot
import org.bxkr.octodiary.LocalNotesStore
import org.bxkr.octodiary.MainActivity
import org.bxkr.octodiary.cachePrefs
import org.bxkr.octodiary.computeBellCountdown
import org.bxkr.octodiary.formatToDay
import org.bxkr.octodiary.formatToTime
import org.bxkr.octodiary.get
import org.bxkr.octodiary.getFromJson
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.parseLongDateOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ScheduleWidgetRow(
    val id: Long,
    val number: Int,
    val timeRange: String,
    val subject: String,
    val room: String,
    val isActive: Boolean,
    val isNext: Boolean,
    val isReplaced: Boolean,
)

data class ScheduleWidgetModel(
    val dateLabel: String,
    val subtitle: String,
    val isNextDay: Boolean,
    val rows: List<ScheduleWidgetRow>,
)

fun buildScheduleWidgetModel(
    events: List<Event>,
    nowMs: Long,
    bells: List<BellSlot>,
): ScheduleWidgetModel {
    val activeEvents = events
        .filter { it.cancelled != true }
        .mapNotNull { ev ->
            val start = ev.startAt.parseLongDateOrNull() ?: return@mapNotNull null
            val finish = ev.finishAt.parseLongDateOrNull()
            val endMs = finish?.time?.takeIf { it > start.time } ?: (start.time + 45 * 60_000L)
            Triple(ev, start, endMs)
        }
        .sortedBy { it.second.time }

    val nowDate = Date(nowMs)
    val todayKey = nowDate.formatToDay()
    val todayLessons = activeEvents.filter { it.second.formatToDay() == todayKey }
    val hasRemainingToday = todayLessons.any { it.third > nowMs }

    val (selectedLessons, isNextDay) = if (todayLessons.isNotEmpty() && hasRemainingToday) {
        todayLessons to false
    } else {
        val nextFutureDayKey = activeEvents
            .firstOrNull { it.second.time > nowMs && it.second.formatToDay() != todayKey }
            ?.second?.formatToDay()
        if (nextFutureDayKey != null) {
            activeEvents.filter { it.second.formatToDay() == nextFutureDayKey } to true
        } else {
            todayLessons to false
        }
    }

    val targetDate = selectedLessons.firstOrNull()?.second ?: nowDate
    val dateLabel = SimpleDateFormat("dd.MM", Locale.ROOT).format(targetDate)

    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val bellStatus = computeBellCountdown(nowMinutes, bells)

    val nextUpcomingId = if (!isNextDay) {
        selectedLessons.firstOrNull { it.second.time > nowMs }?.first?.id
    } else null

    val rows = selectedLessons.mapIndexed { idx, (ev, start, endMs) ->
        val isActive = !isNextDay && nowMs in start.time until endMs
        val isNext = !isNextDay && !isActive && ev.id == nextUpcomingId
        ScheduleWidgetRow(
            id = ev.id,
            number = idx + 1,
            timeRange = "${start.formatToTime()}-${Date(endMs).formatToTime()}",
            subject = (ev.subjectName ?: ev.title).orEmpty().trim().ifBlank { "Урок" },
            room = formatWidgetRoom(ev.roomName, ev.roomNumber, ev.place),
            isActive = isActive,
            isNext = isNext,
            isReplaced = ev.replaced == true,
        )
    }

    val subtitle = when {
        rows.isEmpty() -> "Уроков нет"
        isNextDay -> "Ближайший учебный день · ${rows.size} ур."
        bellStatus.active -> bellStatus.labelRu
        else -> "Сегодня · ${rows.size} ур."
    }

    return ScheduleWidgetModel(
        dateLabel = dateLabel,
        subtitle = subtitle,
        isNextDay = isNextDay,
        rows = rows,
    )
}

class ScheduleWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val cache = context.cachePrefs
        val nowMs = context.mainPrefs.get<Long>("widget_date") ?: System.currentTimeMillis()
        val hasAccount = cache.get<String>("eventCalendar") != null
        val events = cache.getFromJson<List<Event>>("eventCalendar").orEmpty()
        val bells = LocalNotesStore.loadBells(context)
        val model = buildScheduleWidgetModel(events, nowMs, bells)

        provideContent {
            if (!hasAccount) {
                ScheduleWidgetEmpty("Войдите в аккаунт MySchool Clean")
            } else {
                ScheduleWidgetContent(model)
            }
        }
    }
}

class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScheduleWidget()
}

@Composable
private fun ScheduleWidgetContent(model: ScheduleWidgetModel) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WIDGET_BG)
            .cornerRadius(16.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            MonoText(
                text = "РАСПИСАНИЕ · ${model.dateLabel}",
                color = WIDGET_TEXT_PRIMARY,
                fontSizeSp = 12f,
                fontWeight = FontWeight.Bold,
                modifier = GlanceModifier.defaultWeight()
            )
            Box(
                modifier = GlanceModifier
                    .background(WIDGET_SURFACE)
                    .cornerRadius(8.dp)
                    .clickable(actionRunCallback<RefreshWidgetsAction>())
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                MonoText(
                    text = "ОБН",
                    color = WIDGET_TEXT_SECONDARY,
                    fontSizeSp = 9f,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        MonoText(
            text = model.subtitle,
            color = WIDGET_TEXT_MUTED,
            fontSizeSp = 10f,
            modifier = GlanceModifier.padding(top = 2.dp, bottom = 8.dp)
        )

        if (model.rows.isEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                MonoText(
                    text = "Свободный день",
                    color = WIDGET_TEXT_SECONDARY,
                    fontSizeSp = 12f
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(model.rows) { row ->
                    val rowBg = if (row.isActive) WIDGET_SURFACE_ACTIVE else WIDGET_SURFACE
                    val titleColor = if (row.isActive) WIDGET_TEXT_ON_ACTIVE else WIDGET_TEXT_PRIMARY
                    val metaColor = when {
                        row.isActive -> WIDGET_TEXT_ON_ACTIVE
                        row.isReplaced -> WIDGET_ACCENT_RED
                        row.isNext -> WIDGET_TEXT_PRIMARY
                        else -> WIDGET_TEXT_SECONDARY
                    }
                    Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 5.dp)) {
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .cornerRadius(10.dp)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.Vertical.CenterVertically
                        ) {
                            MonoText(
                                text = "${row.number}",
                                color = metaColor,
                                fontSizeSp = 11f,
                                fontWeight = FontWeight.Bold,
                                modifier = GlanceModifier.width(16.dp)
                            )
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                MonoText(
                                    text = row.subject,
                                    color = titleColor,
                                    fontSizeSp = 12f,
                                    fontWeight = if (row.isActive || row.isNext) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                                val metaLine = buildString {
                                    append(row.timeRange)
                                    if (row.room.isNotBlank()) {
                                        append(" · ")
                                        append(row.room)
                                    }
                                    if (row.isReplaced) append(" · замена")
                                }
                                MonoText(
                                    text = metaLine,
                                    color = metaColor,
                                    fontSizeSp = 10f,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleWidgetEmpty(message: String) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WIDGET_BG)
            .cornerRadius(16.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        MonoText(text = message, color = WIDGET_TEXT_SECONDARY, fontSizeSp = 12f, maxLines = 2)
    }
}
