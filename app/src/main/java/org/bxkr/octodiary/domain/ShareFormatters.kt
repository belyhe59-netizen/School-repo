package org.bxkr.octodiary.domain

import org.bxkr.octodiary.formatToTime
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.models.homeworks2.Homework
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.parseLongDateOrNull
import java.util.Calendar
import java.util.Date

enum class HomeworkUrgency(val labelRu: String) {
    OVERDUE("Просрочено"),
    TODAY("Сегодня"),
    TOMORROW("Завтра"),
    UPCOMING(""),
}

fun classifyHomeworkUrgency(dueDateStr: String?, today: Date = Date()): HomeworkUrgency {
    val due = dueDateStr.parseFromDayOrNull() ?: return HomeworkUrgency.UPCOMING
    val dueStart = startOfDayMillis(due)
    val todayStart = startOfDayMillis(today)
    val diffDays = ((dueStart - todayStart) / 86_400_000L).toInt()
    return when {
        diffDays < 0 -> HomeworkUrgency.OVERDUE
        diffDays == 0 -> HomeworkUrgency.TODAY
        diffDays == 1 -> HomeworkUrgency.TOMORROW
        else -> HomeworkUrgency.UPCOMING
    }
}

private fun startOfDayMillis(date: Date): Long = Calendar.getInstance().apply {
    time = date
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

/**
 * Formats a single day's schedule as clean plain text with zero emojis for clipboard sharing.
 */
fun formatDaySchedulePlainText(dateLabel: String, events: List<Event>): String {
    val header = "Расписание · ${dateLabel.trim()}"
    if (events.isEmpty()) return "$header\nУроков нет"
    val lines = events.mapIndexed { idx, ev ->
        val start = ev.startAt.parseLongDateOrNull()?.formatToTime() ?: "--:--"
        val end = ev.finishAt.parseLongDateOrNull()?.formatToTime() ?: "--:--"
        val subject = (ev.subjectName ?: ev.title).orEmpty().trim().ifBlank { "Урок" }
        val room = (ev.roomNumber ?: ev.roomName ?: "").trim()
        val roomPart = if (room.isNotBlank()) " · каб. $room" else ""
        "${idx + 1}. $start-$end · $subject$roomPart"
    }
    return buildString {
        append(header)
        lines.forEach {
            append('\n')
            append(it)
        }
    }
}

/**
 * Formats active homeworks as clean plain text with zero emojis for clipboard sharing.
 */
fun formatActiveHomeworksPlainText(homeworks: List<Homework>): String {
    val active = homeworks.filter { !it.isDone }
    if (active.isEmpty()) return "Домашние задания: все выполнено"
    val lines = active.mapIndexed { idx, hw ->
        val date = hw.date.orEmpty().take(10).ifBlank { "-" }
        val subject = hw.subjectName.orEmpty().trim().ifBlank { "Предмет" }
        val task = hw.homework.orEmpty().trim().replace('\n', ' ')
        "${idx + 1}. [$date] $subject: $task"
    }
    return buildString {
        append("Активные домашние задания (${active.size})")
        lines.forEach {
            append('\n')
            append(it)
        }
    }
}
