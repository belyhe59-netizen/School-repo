package org.bxkr.octodiary.federal

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import java.io.IOException
import java.time.LocalDate
import java.time.temporal.IsoFields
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
    val value2: String = "",
    val weight: Double? = null,
    val raw: String = "",
) {
    /** Ключ для группировки «одна работа»: предмет + дата + тип работы + вторая оценка. */
    val itemKey: String
        get() = listOf(subject, date.take(10), workType, value2).joinToString("|")

    /**
     * Вес оценки для средневзвешенного балла.
     * Официальный вес приходит отдельным полем (если сервер его отдаёт);
     * иначе считаем контрольные/самостоятельные работами повышенного веса,
     * обычные отметки - вес 1.
     */
    val effectiveWeight: Double
        get() = weight ?: run {
            val t = workType.lowercase()
            when {
                t.contains("контрольн") || t.contains("диктант") || t.contains("зачёт") || t.contains("зачет") -> 3.0
                t.contains("самостоятельн") || t.contains("проверочн") || t.contains("тест") -> 2.0
                t.contains("проект") || t.contains("сочинени") || t.contains("изложени") -> 2.0
                t.contains("домашн") -> 1.0
                else -> 1.0
            }
        }
}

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

data class FederalPeriod(
    val start: LocalDate,
    val end: LocalDate,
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
            .mapNotNull { parseMark(it) }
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

    /** Четверти учебного года (period_is_study=true, без дублей), отсортированы по дате начала. */
    suspend fun classPeriods(studentId: String, year: Int): List<FederalPeriod> = withContext(Dispatchers.IO) {
        val queries = JsonArray().apply {
            add(JsonObject().apply {
                addProperty("interval_id", year.toString())
                addProperty("obj_type", "student_classes")
                addProperty("student_id", studentId)
            })
        }
        val body = execute("POST", "/api/myschool/v1/datamart", queries.toString())
        val answers = parseJson(body).asJsonArray
        val periods = mutableListOf<FederalPeriod>()
        answers.forEach { answerEl ->
            val answer = answerEl.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            if (answer.str("obj_type") != "student_classes") return@forEach
            val first = answer.getAsJsonArray("data")?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return@forEach
            val arr = first.getAsJsonArray("periods") ?: return@forEach
            arr.forEach { pEl ->
                val p = pEl.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                val isStudy = runCatching { p.get("period_is_study")?.asBoolean ?: false }.getOrDefault(false)
                if (!isStudy) return@forEach
                runCatching {
                    FederalPeriod(
                        start = LocalDate.parse(p.str("period_start_date").take(10)),
                        end = LocalDate.parse(p.str("period_end_date").take(10)),
                    )
                }.getOrNull()?.let { periods.add(it) }
            }
        }
        periods.sortedBy { it.start }
    }

    /** Все оценки за интервал дат: запрашиваем недели по одной с паузами, дедуп по id. */
    suspend fun marksBetween(studentId: String, start: LocalDate, end: LocalDate): List<FederalMark> =
        withContext(Dispatchers.IO) {
            val out = LinkedHashMap<String, FederalMark>()
            val seenWeeks = HashSet<Pair<Int, Int>>()
            var cursor = start
            while (cursor <= end) {
                val y = cursor.get(IsoFields.WEEK_BASED_YEAR)
                val w = cursor.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
                if (seenWeeks.add(y to w)) {
                    val own = "$w$y"
                    val queries = JsonArray().apply {
                        add(JsonObject().apply {
                            addProperty("interval_id", own)
                            addProperty("obj_type", "student_marks")
                            addProperty("student_id", studentId)
                        })
                    }
                    val body = execute("POST", "/api/myschool/v1/datamart", queries.toString())
                    val answers = parseJson(body).asJsonArray
                    answers.forEach { answerEl ->
                        val answer = answerEl.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                        if (answer.str("obj_type") != "student_marks") return@forEach
                        answer.getAsJsonArray("data")?.forEach { rowEl ->
                            val o = rowEl.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                            val mark = parseMark(o) ?: return@forEach
                            val day = runCatching { LocalDate.parse(mark.date.take(10)) }.getOrNull()
                                ?: return@forEach
                            if (day < start || day > end) return@forEach
                            out[mark.id] = mark
                        }
                    }
                    delay(120)
                }
                cursor = cursor.plusWeeks(1)
            }
            out.values.sortedBy { it.date }
        }

    private fun execute(method: String, path: String, body: String?): String {
        val builder = Request.Builder()
            .url(BASE_URL + path)
            .header("Accept", "application/json")
            .header("Cookie", cookies)
            .header("User-Agent", "MySchoolClean/" + BUILD_TAG + " (Android; federal)")
        when (method) {
            "GET" -> builder.get()
            else -> builder.post(RequestBody.create(JSON_MEDIA, body ?: "[]"))
        }
        http.newCall(builder.build()).execute().use { response ->
            val code = response.code()
            if (code == 401 || code == 403) {
                throw FederalApiException("Сессия не принята (HTTP $code) — нужен повторный вход через Госуслуги")
            }
            if (code in 300..399) {
                throw FederalApiException("Редирект на страницу входа (HTTP $code) — сессия истекла")
            }
            if (!response.isSuccessful) {
                val detail = response.body()?.string()?.take(200).orEmpty()
                throw FederalApiException("HTTP $code: $detail")
            }
            return response.body()?.string().orEmpty()
        }
    }

    companion object {
        const val BASE_URL = "https://www.gosuslugi.ru"
        const val LOGIN_URL = "$BASE_URL/school/feed"
        const val COOKIE_KEY = "federal_cookies_v1"
        private const val BUILD_TAG = "9.1.1"
        private val JSON_MEDIA = MediaType.parse("application/json; charset=utf-8")
    }
}

private fun JsonObject.str(key: String): String =
    runCatching { get(key)?.takeIf { !it.isJsonNull }?.asString ?: "" }.getOrDefault("")

private fun parseMark(o: JsonObject): FederalMark? {
    val id = o.str("marks_id")
    if (id.isBlank()) return null
    val weight = listOf("mark_weight", "weight", "work_weight", "mark_value_weight")
        .firstNotNullOfOrNull { key ->
            runCatching {
                val el = o.get(key)?.takeIf { !it.isJsonNull } ?: return@runCatching null
                el.asString.replace(',', '.').toDoubleOrNull()
            }.getOrNull()
        }
    return FederalMark(
        id = id,
        subject = o.str("subject_name"),
        value = o.str("mark_value1"),
        date = o.str("mark_date").removeSuffix(".0"),
        workType = o.str("work_type_description"),
        comment = o.str("comment"),
        value2 = o.str("mark_value2"),
        weight = weight,
        raw = o.toString(),
    )
}

@Suppress("DEPRECATION")
private fun parseJson(text: String) = JsonParser().parse(text)
