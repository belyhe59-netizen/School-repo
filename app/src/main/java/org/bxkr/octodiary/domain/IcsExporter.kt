package org.bxkr.octodiary.domain

import android.content.Context
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.parseLongDateOrNull
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * RFC 5545 (.ics / iCalendar) schedule exporter for sharing or importing into external calendars.
 */
object IcsExporter {
    private const val CRLF = "\r\n"

    private fun formatUtcStamp(ms: Long): String {
        val sdf = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(ms))
    }

    internal fun escapeIcsText(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("\r\n", "\n")
        .replace("\r", "\n")
        .replace("\n", "\\n")
        .replace(";", "\\;")
        .replace(",", "\\,")

    internal fun foldIcsLine(line: String): String {
        if (line.toByteArray(Charsets.UTF_8).size <= 75) return line
        val out = StringBuilder()
        var currentBytes = 0
        var firstLine = true
        for (ch in line) {
            val chStr = ch.toString()
            val chBytes = chStr.toByteArray(Charsets.UTF_8).size
            val limit = if (firstLine) 75 else 74
            if (currentBytes + chBytes > limit && currentBytes > 0) {
                out.append(CRLF).append(' ')
                currentBytes = 0
                firstLine = false
            }
            out.append(ch)
            currentBytes += chBytes
        }
        return out.toString()
    }

    private fun buildLocation(ev: Event): String {
        val parts = mutableListOf<String>()
        val roomNum = ev.roomNumber?.trim().orEmpty()
        val roomName = ev.roomName?.trim().orEmpty()
        val place = ev.place?.trim().orEmpty()
        val building = ev.buildingName?.trim().orEmpty()

        when {
            roomNum.isNotBlank() && roomName.isNotBlank() &&
                !roomName.equals(roomNum, ignoreCase = true) &&
                !roomName.equals("Кабинет", ignoreCase = true) -> {
                parts.add("$roomName $roomNum")
            }
            roomNum.isNotBlank() -> parts.add("Каб. $roomNum")
            roomName.isNotBlank() -> parts.add(roomName)
            place.isNotBlank() -> parts.add(place)
        }
        if (building.isNotBlank() && parts.none { it.equals(building, ignoreCase = true) }) {
            parts.add(building)
        }
        return parts.joinToString(", ")
    }

    private fun buildDescription(ev: Event): String {
        val lines = mutableListOf<String>()
        ev.lessonTheme?.trim()?.takeIf { it.isNotBlank() }?.let { lines.add("Тема: $it") }
        ev.lessonName?.trim()?.takeIf { it.isNotBlank() && it != ev.lessonTheme?.trim() }?.let {
            lines.add("Урок: $it")
        }
        val hw = ev.homework?.descriptions.orEmpty()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        if (hw.isNotEmpty()) {
            lines.add("ДЗ: ${hw.joinToString("; ")}")
        }
        ev.description?.trim()?.takeIf { it.isNotBlank() }?.let { lines.add(it) }
        return lines.joinToString("\n")
    }

    fun exportScheduleToIcs(
        events: List<Event>,
        calendarName: String = "MySchool Clean",
        includeCancelled: Boolean = false,
        generatedAtMs: Long = System.currentTimeMillis(),
    ): String {
        val dtStamp = formatUtcStamp(generatedAtMs)
        val sortedEvents = events
            .filter { includeCancelled || it.cancelled != true }
            .mapNotNull { ev ->
                val start = ev.startAt.parseLongDateOrNull() ?: return@mapNotNull null
                val finish = ev.finishAt.parseLongDateOrNull()
                val endMs = finish?.time?.takeIf { it > start.time } ?: (start.time + 45 * 60_000L)
                Triple(ev, start.time, endMs)
            }
            .sortedBy { it.second }

        val lines = mutableListOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//MySchool Clean//OctoDiary//RU",
            "CALSCALE:GREGORIAN",
            "METHOD:PUBLISH",
            "X-WR-CALNAME:${escapeIcsText(calendarName.trim().ifBlank { "MySchool Clean" })}",
        )

        sortedEvents.forEachIndexed { idx, (ev, startMs, endMs) ->
            val summary = (ev.subjectName ?: ev.title).orEmpty().trim().ifBlank { "Урок" }
            val location = buildLocation(ev)
            val description = buildDescription(ev)
            val startUtc = formatUtcStamp(startMs)
            val endUtc = formatUtcStamp(endMs)
            val uid = "myschool-${ev.id}-$startUtc-$idx@myschool.clean"

            lines.add("BEGIN:VEVENT")
            lines.add("UID:$uid")
            lines.add("DTSTAMP:$dtStamp")
            lines.add("DTSTART:$startUtc")
            lines.add("DTEND:$endUtc")
            lines.add("SUMMARY:${escapeIcsText(summary)}")
            if (location.isNotBlank()) {
                lines.add("LOCATION:${escapeIcsText(location)}")
            }
            if (description.isNotBlank()) {
                lines.add("DESCRIPTION:${escapeIcsText(description)}")
            }
            lines.add(if (ev.cancelled == true) "STATUS:CANCELLED" else "STATUS:CONFIRMED")
            lines.add("END:VEVENT")
        }

        lines.add("END:VCALENDAR")
        return lines.joinToString(CRLF, postfix = CRLF) { foldIcsLine(it) }
    }

    fun writeScheduleIcsFile(
        context: Context,
        events: List<Event>,
        fileName: String = "myschool-schedule.ics",
        calendarName: String = "MySchool Clean",
    ): File? = runCatching {
        val cleanName = fileName.trim()
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifBlank { "myschool-schedule.ics" }
            .let { if (it.endsWith(".ics", ignoreCase = true)) it else "$it.ics" }
        val exportsDir = File(context.applicationContext.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportsDir, cleanName)
        outFile.writeText(exportScheduleToIcs(events, calendarName), Charsets.UTF_8)
        outFile
    }.getOrNull()
}
