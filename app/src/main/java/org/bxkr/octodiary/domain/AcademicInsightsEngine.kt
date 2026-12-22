package org.bxkr.octodiary.domain

import org.bxkr.octodiary.formatToDay
import org.bxkr.octodiary.formatToTime
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.models.homeworks2.Homework
import org.bxkr.octodiary.models.visits.VisitsResponse
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.parseLongDateOrNull
import org.bxkr.octodiary.parseTimeToMinutes
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ControlWorkKind(
    val labelRu: String,
    val weightHint: Int,
) {
    DIAGNOSTIC("Диагностика / Экзамен", 3),
    CONTROL_WORK("Контрольная", 2),
    TEST("Тест / СР", 2),
    DICTATION("Диктант / Сочинение", 2),
    LAB("Лаб. / Практическая", 2),
}

data class UpcomingTestItem(
    val id: String,
    val subjectId: Long?,
    val subjectName: String,
    val title: String,
    val dateIso: String,
    val timeLabel: String?,
    val kind: ControlWorkKind,
    val daysUntil: Int,
    val source: String,
    val weightHint: Int,
)

data class MissedLessonRecord(
    val dateIso: String,
    val timeLabel: String?,
    val subjectName: String,
    val reasonId: Long?,
)

data class DailyAttendanceEntry(
    val dateIso: String,
    val entryTime: String?,
    val exitTime: String?,
    val duration: String?,
    val schoolName: String?,
    val address: String?,
    val isWarning: Boolean,
    val present: Boolean,
    val missedLessonsCount: Int,
)

data class AttendanceSummary(
    val recordedDays: Int,
    val presentDays: Int,
    val absentDays: Int,
    val warningDays: Int,
    val attendancePercent: Int,
    val avgEntryTime: String?,
    val avgExitTime: String?,
    val missedLessons: List<MissedLessonRecord>,
    val todayEntry: DailyAttendanceEntry?,
    val days: List<DailyAttendanceEntry>,
)

/**
 * Extracts upcoming control works/tests and builds combined attendance summaries
 * from turnstile visits (MES) and lesson absence markers (MES & MySchool).
 */
object AcademicInsightsEngine {
    private val postReviewExclusions = listOf(
        "анализ контрольной",
        "разбор контрольной",
        "работа над ошибками",
    )

    private val diagnosticKeywords = listOf(
        "мцко", "впр", "огэ", "егэ", "гиа",
        "диагностик", "экзамен", "пробник", "итоговая работа", "семестровая работа",
    )

    private val controlKeywords = listOf(
        "контрольн", "к/р", "к.р.", "зачет", "зачёт", "коллоквиум", "рубежн",
    )

    private val dictationKeywords = listOf(
        "диктант", "сочинен", "изложен", "эссе",
    )

    private val labKeywords = listOf(
        "лабораторн", "практическая работа", "п/р",
    )

    private val testKeywords = listOf(
        "самостоятельн", "проверочн", "с/р", "с.р.", "тестирован", "testspecbinding",
    )

    private val testWordRegex = Regex("""(^|[^а-яa-z0-9])тест([а-я]*)($|[^а-яa-z0-9])""")

    fun classifyControlWorkText(rawText: String?): ControlWorkKind? {
        val text = rawText?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (text.isBlank()) return null
        if (postReviewExclusions.any { it in text }) return null
        return when {
            diagnosticKeywords.any { it in text } -> ControlWorkKind.DIAGNOSTIC
            controlKeywords.any { it in text } -> ControlWorkKind.CONTROL_WORK
            dictationKeywords.any { it in text } -> ControlWorkKind.DICTATION
            labKeywords.any { it in text } -> ControlWorkKind.LAB
            testKeywords.any { it in text } || testWordRegex.containsMatchIn(text) -> ControlWorkKind.TEST
            else -> null
        }
    }

    private fun hasActiveControlFlag(control: Any?): Boolean {
        if (control == null) return false
        return when (control) {
            is Boolean -> control
            is Number -> control.toDouble() != 0.0
            is String -> control.isNotBlank() &&
                !control.equals("false", ignoreCase = true) &&
                !control.equals("null", ignoreCase = true) &&
                control.trim() != "0"
            is Collection<*> -> control.isNotEmpty()
            is Map<*, *> -> control.isNotEmpty()
            else -> control.toString().isNotBlank()
        }
    }

    private fun startOfDayMillis(ms: Long): Long = Calendar.getInstance().apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun extractUpcomingTests(
        events: List<Event>,
        homeworks: List<Homework>,
        nowMs: Long = System.currentTimeMillis(),
        horizonDays: Int = 14,
    ): List<UpcomingTestItem> {
        val safeHorizon = horizonDays.coerceIn(0, 60)
        val todayStart = startOfDayMillis(nowMs)
        val dedup = LinkedHashMap<String, UpcomingTestItem>()

        events.forEach { ev ->
            if (ev.cancelled == true) return@forEach
            val startDate = ev.startAt.parseLongDateOrNull() ?: return@forEach
            val dayStart = startOfDayMillis(startDate.time)
            val daysUntil = ((dayStart - todayStart) / 86_400_000L).toInt()
            if (daysUntil !in 0..safeHorizon) return@forEach

            val dateIso = startDate.formatToDay()
            val subjectName = (ev.subjectName ?: ev.title).orEmpty().trim().ifBlank { "Предмет" }
            val hwTexts = ev.homework?.descriptions.orEmpty() +
                ev.homework?.entries.orEmpty().flatMap { entry ->
                    listOfNotNull(entry.description, entry.materials)
                }
            val combinedText = listOfNotNull(
                ev.lessonName,
                ev.lessonTheme,
                ev.lessonType,
                ev.title,
                ev.description,
                ev.control?.toString(),
            ).plus(hwTexts).joinToString(" · ")

            val textKind = classifyControlWorkText(combinedText)
            val markExam = ev.marks.orEmpty().any { it.isExam || it.weight >= 2 }
            val controlFlag = hasActiveControlFlag(ev.control)

            val kind = textKind
                ?: if (controlFlag || markExam) ControlWorkKind.CONTROL_WORK else null
                ?: return@forEach

            val title = listOfNotNull(
                ev.lessonName?.takeIf { it.isNotBlank() },
                ev.homework?.descriptions?.firstOrNull { it.isNotBlank() },
                ev.lessonTheme?.takeIf { it.isNotBlank() },
            ).firstOrNull() ?: kind.labelRu

            val item = UpcomingTestItem(
                id = "lesson-${ev.id}-$dateIso",
                subjectId = ev.subjectId,
                subjectName = subjectName,
                title = title.trim().take(120),
                dateIso = dateIso,
                timeLabel = startDate.formatToTime(),
                kind = kind,
                daysUntil = daysUntil,
                source = "LESSON",
                weightHint = kind.weightHint,
            )
            val key = "$dateIso|${subjectName.lowercase(Locale.ROOT)}|${kind.name}"
            val existing = dedup[key]
            if (existing == null || item.weightHint > existing.weightHint) {
                dedup[key] = item
            }
        }

        homeworks.forEach { hw ->
            if (hw.isDone) return@forEach
            val dateRaw = hw.date.takeIf { it.isNotBlank() } ?: hw.datePreparedFor
            val dueDate = dateRaw.parseFromDayOrNull() ?: return@forEach
            val dayStart = startOfDayMillis(dueDate.time)
            val daysUntil = ((dayStart - todayStart) / 86_400_000L).toInt()
            if (daysUntil !in 0..safeHorizon) return@forEach

            val dateIso = dueDate.formatToDay()
            val subjectName = hw.subjectName.trim().ifBlank { "Предмет" }
            val materialsText = runCatching { hw.materials }.getOrNull().orEmpty()
                .flatMap { listOfNotNull(it.title, it.typeName, it.type) }
                .joinToString(" ")
            val combinedText = listOf(hw.homework, hw.description, hw.type, materialsText)
                .filter { it.isNotBlank() }
                .joinToString(" · ")

            val kind = classifyControlWorkText(combinedText) ?: return@forEach
            val title = hw.homework.trim().ifBlank { hw.description.trim().ifBlank { kind.labelRu } }

            val item = UpcomingTestItem(
                id = "hw-${hw.homeworkEntryStudentId}-$dateIso",
                subjectId = hw.subjectId,
                subjectName = subjectName,
                title = title.take(120),
                dateIso = dateIso,
                timeLabel = null,
                kind = kind,
                daysUntil = daysUntil,
                source = "HOMEWORK",
                weightHint = kind.weightHint,
            )
            val key = "$dateIso|${subjectName.lowercase(Locale.ROOT)}|${kind.name}"
            if (!dedup.containsKey(key)) {
                dedup[key] = item
            }
        }

        return dedup.values.sortedWith(
            compareBy<UpcomingTestItem>(
                { it.daysUntil },
                { it.timeLabel ?: "99:99" },
                { -it.weightHint },
                { it.subjectName }
            )
        )
    }

    private fun cleanTime(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank() || trimmed == "-" || trimmed == "--:--") return null
        return if (parseTimeToMinutes(trimmed) != null) trimmed else null
    }

    private fun formatMinutesAsTime(avgMinutes: Double): String {
        val rounded = avgMinutes.toInt().coerceIn(0, 23 * 60 + 59)
        val h = rounded / 60
        val m = rounded % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun buildAttendanceSummary(
        visits: VisitsResponse,
        events: List<Event>,
        todayIso: String = Date().formatToDay(),
    ): AttendanceSummary {
        val missedLessons = events.mapNotNull { ev ->
            if (ev.cancelled == true) return@mapNotNull null
            val missed = ev.isMissedLesson == true ||
                ev.nonattendanceReasonId != null ||
                ev.absenceReasonId != null
            if (!missed) return@mapNotNull null
            val parsed = ev.startAt.parseLongDateOrNull()
            val dateIso = parsed?.formatToDay() ?: ev.startAt.take(10).takeIf { it.length == 10 } ?: return@mapNotNull null
            MissedLessonRecord(
                dateIso = dateIso,
                timeLabel = parsed?.formatToTime(),
                subjectName = (ev.subjectName ?: ev.title).orEmpty().trim().ifBlank { "Урок" },
                reasonId = ev.nonattendanceReasonId ?: ev.absenceReasonId,
            )
        }.sortedWith(compareByDescending<MissedLessonRecord> { it.dateIso }.thenBy { it.timeLabel ?: "" })

        val missedByDay = missedLessons.groupBy { it.dateIso }
        val dayMap = LinkedHashMap<String, DailyAttendanceEntry>()

        val payloadList = runCatching { visits.payload }.getOrNull().orEmpty()
        payloadList.forEach { payload ->
            val dateIso = payload.date.trim().take(10)
            if (dateIso.isBlank()) return@forEach
            val visitsList = runCatching { payload.visits }.getOrNull().orEmpty()
            val firstValidIn = visitsList.mapNotNull { cleanTime(it.inX) }.minByOrNull { parseTimeToMinutes(it) ?: Int.MAX_VALUE }
            val lastValidOut = visitsList.mapNotNull { cleanTime(it.out) }.maxByOrNull { parseTimeToMinutes(it) ?: -1 }
            val duration = visitsList.firstNotNullOfOrNull { v ->
                v.duration.trim().takeIf { it.isNotBlank() && it != "-" }
            }
            val schoolName = visitsList.firstNotNullOfOrNull { it.shortName?.trim()?.takeIf { s -> s.isNotBlank() } }
            val address = visitsList.firstNotNullOfOrNull { it.address?.trim()?.takeIf { s -> s.isNotBlank() } }
            val warning = visitsList.any { it.isWarning }
            val present = firstValidIn != null || lastValidOut != null
            dayMap[dateIso] = DailyAttendanceEntry(
                dateIso = dateIso,
                entryTime = firstValidIn,
                exitTime = lastValidOut,
                duration = duration,
                schoolName = schoolName,
                address = address,
                isWarning = warning,
                present = present,
                missedLessonsCount = missedByDay[dateIso]?.size ?: 0,
            )
        }

        // Also surface days where missed lessons exist even without turnstile logs (e.g. MySchool MO)
        missedByDay.forEach { (dateIso, missedForDay) ->
            if (!dayMap.containsKey(dateIso)) {
                val totalDayLessons = events.count { ev ->
                    ev.cancelled != true && (ev.startAt.parseLongDateOrNull()?.formatToDay() == dateIso)
                }
                val present = totalDayLessons > missedForDay.size
                dayMap[dateIso] = DailyAttendanceEntry(
                    dateIso = dateIso,
                    entryTime = null,
                    exitTime = null,
                    duration = null,
                    schoolName = null,
                    address = null,
                    isWarning = false,
                    present = present,
                    missedLessonsCount = missedForDay.size,
                )
            }
        }

        val sortedDays = dayMap.values.sortedByDescending { it.dateIso }
        val recordedDays = sortedDays.size
        val presentDays = sortedDays.count { it.present }
        val absentDays = (recordedDays - presentDays).coerceAtLeast(0)
        val warningDays = sortedDays.count { it.isWarning }
        val attendancePercent = if (recordedDays > 0) {
            ((presentDays * 100.0) / recordedDays).toInt().coerceIn(0, 100)
        } else {
            100
        }

        val entryMinutes = sortedDays.mapNotNull { it.entryTime?.let(::parseTimeToMinutes) }
        val exitMinutes = sortedDays.mapNotNull { it.exitTime?.let(::parseTimeToMinutes) }

        return AttendanceSummary(
            recordedDays = recordedDays,
            presentDays = presentDays,
            absentDays = absentDays,
            warningDays = warningDays,
            attendancePercent = attendancePercent,
            avgEntryTime = if (entryMinutes.isNotEmpty()) formatMinutesAsTime(entryMinutes.average()) else null,
            avgExitTime = if (exitMinutes.isNotEmpty()) formatMinutesAsTime(exitMinutes.average()) else null,
            missedLessons = missedLessons,
            todayEntry = sortedDays.firstOrNull { it.dateIso == todayIso },
            days = sortedDays,
        )
    }
}
