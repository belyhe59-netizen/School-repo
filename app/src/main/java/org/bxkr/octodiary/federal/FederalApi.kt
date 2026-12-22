package org.bxkr.octodiary.federal

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Клиент федеральной ФГИС "Моя школа" (Госуслуги).
 *
 * Протокол подтверждён живой сессией 22.12.2026:
 *  - GET  /api/myschool/v2/auth/student?role=student
 *  - POST /api/myschool/v1/datamart  (interval_id недели = "{iso_week}{year}")
 * Аутентификация - cookies сессии ЕСИА (строка Cookie), без Bearer.
 */
class FederalApiException(message: String) : IOException(message)

data class FederalStudent(
    val id: String,
    val firstName: String,
    val lastName: String,
    val middleName: String,
) {
    val shortName: String
        get() = listOf(
            lastName,
            if (firstName.isNotBlank()) firstName.take(1) + "." else "",
            if (middleName.isNotBlank()) middleName.take(1) + "." else "",
        ).filter { it.isNotBlank() }.joinToString(" ")
}

data class FederalLesson(
    val id: String,
    val subject: String,
    val teacher: String,
    val start: String,
    val end: String,
    val room: String,
    val theme: String,
    val absence: String,
) {
    val timeLabel: String
        get() = if (start.length >= 16) start.substring(11, 16) else start

    val dateLabel: String
        get() = if (start.length >= 10) start.substring(0, 10) else start
}

data class FederalMark(
    val id: String,
    val subject: String,
    val value: String,
    val date: String,
    val workType: String,
    val comment: String,
)

data class FederalHomework(
    val id: String,
    val subject: String,
    val description: String,
    val dueDate: String,
    val issueDate: String,
)

data class FederalWeek(
    val year: Int,
    val week: Int,
    val lessons: List<FederalLesson>,
    val marks: List<FederalMark>,
    val homeworks: List<FederalHomework>,
)

class FederalApi(private val cookies: String) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun students(): List<FederalStudent> = withContext(Dispatchers.IO) {
        val body = execute("GET", "/api/myschool/v2/auth/student?role=student", null)
        val array = parseJson(body).asJsonArray
        array.mapNotNull { el ->
            val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val id = o.str("student_id")
            if (id.isBlank()) return@mapNotNull null
            FederalStudent(
                id = id,
                firstName = o.str("student_first_name"),
                lastName = o.str("student_last_name"),
                middleName = o.str("student_middle_name"),
            )
        }
    }

    suspend fun week(studentId: String, year: Int, week: Int): FederalWeek = withContext(Dispatchers.IO) {
        val own = "$week$year"
        val queries = JsonArray().apply {
            listOf("student_lessons", "student_homeworks_materials", "student_marks").forEach { type ->
                add(JsonObject().apply {
                    addProperty("interval_id", own)
                    addProperty("obj_type", type)
                    addProperty("student_id", studentId)
                })
            }
        }
        val body = execute("POST", "/api/myschool/v1/datamart", queries.toString())
        val answers = parseJson(body).asJsonArray

        val rows = mutableListOf<JsonObject>()
        answers.forEach { answerEl ->
            val answer = answerEl.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            if (answer.str("interval_id") != own) return@forEach
            answer.getAsJsonArray("data")?.forEach { rowEl ->
                rowEl.takeIf { it.isJsonObject }?.asJsonObject?.let { rows.add(it) }
            }
        }

        fun rowsOf(type: String): List<JsonObject> {
            val out = mutableListOf<JsonObject>()
            answers.forEach { answerEl ->
                val answer = answerEl.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                if (answer.str("obj_type") != type) return@forEach
                answer.getAsJsonArray("data")?.forEach { rowEl ->
                    rowEl.takeIf { it.isJsonObject }?.asJsonObject?.let { out.add(it) }
                }
            }
            return if (out.isNotEmpty()) out else rows
        }

        val lessons = rowsOf("student_lessons")
            .map { o ->
                val teacher = listOf(o.str("lastname"), o.str("firstname"), o.str("patronymic"))
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                val room = o.str("room").let { if (it == "-") "" else it }
                val absence = if (o.str("skipping_id").isNotBlank()) o.str("type_description") else ""
                FederalLesson(
                    id = o.str("lesson_id"),
                    subject = o.str("subject_name"),
                    teacher = teacher,
                    start = o.str("start_datetime").removeSuffix(".0"),
                    end = o.str("end_datetime").removeSuffix(".0"),
                    room = room,
                    theme = o.str("theme"),
                    absence = absence,
                )
            }
            .distinctBy { it.id }
            .sortedBy { it.start }

        val marks = rowsOf("student_marks")
            .map { o ->
                FederalMark(
                    id = o.str("marks_id"),
                    subject = o.str("subject_name"),
                    value = o.str("mark_value1"),
                    date = o.str("mark_date").removeSuffix(".0"),
                    workType = o.str("work_type_description"),
                    comment = o.str("comment"),
                )
            }
            .distinctBy { it.id }
            .sortedBy { it.date }

        val homeworks = rowsOf("student_homeworks_materials")
            .map { o ->
                FederalHomework(
                    id = o.str("homeworks_id"),
                    subject = o.str("subject_name"),
                    description = o.str("description"),
                    dueDate = o.str("plan_ready_date").removeSuffix(".0"),
                    issueDate = o.str("issue_date").removeSuffix(".0"),
                )
            }
            .distinctBy { it.id }
            .sortedBy { it.dueDate }

        FederalWeek(year = year, week = week, lessons = lessons, marks = marks, homeworks = homeworks)
    }

    private fun execute(method: String, path: String, body: String?): String {
        val builder = Request.Builder()
            .url(BASE_URL + path)
            .header("Accept", "application/json")
            .header("Cookie", cookies)
            .header("User-Agent", "MySchoolClean/" + BUILD_TAG + " (Android; federal)")
        when (method) {
            "GET" -> builder.get()
            else -> builder.post((body ?: "[]").toRequestBody(JSON_MEDIA))
        }
        http.newCall(builder.build()).execute().use { response ->
            val code = response.code
            if (code == 401 || code == 403) {
                throw FederalApiException("Сессия не принята (HTTP $code) — нужен повторный вход через Госуслуги")
            }
            if (code in 300..399) {
                throw FederalApiException("Редирект на страницу входа (HTTP $code) — сессия истекла")
            }
            if (!response.isSuccessful) {
                val detail = response.body?.string()?.take(200).orEmpty()
                throw FederalApiException("HTTP $code: $detail")
            }
            return response.body?.string().orEmpty()
        }
    }

    companion object {
        const val BASE_URL = "https://www.gosuslugi.ru"
        const val LOGIN_URL = "$BASE_URL/school/feed"
        const val COOKIE_KEY = "federal_cookies_v1"
        private const val BUILD_TAG = "9.1.1"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}

private fun JsonObject.str(key: String): String =
    runCatching { get(key)?.takeIf { !it.isJsonNull }?.asString ?: "" }.getOrDefault("")

@Suppress("DEPRECATION")
private fun parseJson(text: String) = JsonParser().parse(text)
