package org.bxkr.octodiary

import android.content.Context
import androidx.annotation.Keep
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import java.util.Date

@Keep
enum class BellPreset(
    val labelRu: String,
    val shortLabelRu: String,
) {
    STANDARD_830("Обычный (08:30 · 45 мин)", "08:30"),
    EARLY_800("Ранний (08:00 · 45 мин)", "08:00"),
    SHORTENED_35("Сокращенный (35 мин)", "35м"),
    SECOND_SHIFT_1330("Вторая смена (13:30)", "2 смена"),
    CUSTOM("Свой график", "Свой");

    companion object {
        fun fromId(id: String?): BellPreset =
            values().firstOrNull { it.name.equals(id?.trim(), ignoreCase = true) } ?: STANDARD_830
    }
}

@Keep
data class BellSlot(
    val number: Int,
    val start: String,
    val end: String,
)

data class BellCountdownStatus(
    val active: Boolean,
    val isBreak: Boolean,
    val slotNumber: Int,
    val minutesLeft: Int,
    val labelRu: String,
)

fun parseTimeToMinutes(hhmm: String): Int? {
    val parts = hhmm.trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

fun computeBellCountdown(
    nowMinutes: Int,
    bells: List<BellSlot>,
): BellCountdownStatus {
    val sorted = bells.mapNotNull { slot ->
        val s = parseTimeToMinutes(slot.start) ?: return@mapNotNull null
        val e = parseTimeToMinutes(slot.end) ?: return@mapNotNull null
        if (e <= s) return@mapNotNull null
        Triple(slot, s, e)
    }.sortedBy { it.second }

    for (i in sorted.indices) {
        val (slot, start, end) = sorted[i]
        if (nowMinutes in start until end) {
            val left = (end - nowMinutes).coerceAtLeast(1)
            return BellCountdownStatus(
                active = true,
                isBreak = false,
                slotNumber = slot.number,
                minutesLeft = left,
                labelRu = "Урок ${slot.number} · до звонка $left мин"
            )
        }
        val next = sorted.getOrNull(i + 1)
        if (next != null && nowMinutes in end until next.second) {
            val left = (next.second - nowMinutes).coerceAtLeast(1)
            return BellCountdownStatus(
                active = true,
                isBreak = true,
                slotNumber = next.first.number,
                minutesLeft = left,
                labelRu = "Перемена · до урока ${next.first.number} — $left мин"
            )
        }
    }
    val first = sorted.firstOrNull()
    if (first != null && nowMinutes < first.second) {
        val left = first.second - nowMinutes
        return if (left <= 90) {
            BellCountdownStatus(
                active = true,
                isBreak = true,
                slotNumber = first.first.number,
                minutesLeft = left,
                labelRu = "До 1 урока $left мин"
            )
        } else {
            BellCountdownStatus(
                active = false,
                isBreak = true,
                slotNumber = first.first.number,
                minutesLeft = left,
                labelRu = "Первый урок в ${first.first.start}"
            )
        }
    }
    return BellCountdownStatus(
        active = false,
        isBreak = false,
        slotNumber = 0,
        minutesLeft = 0,
        labelRu = "Звонки на сегодня завершены"
    )
}

@Keep
data class FocusStats(
    val dateKey: String = "",
    val sessionsToday: Int = 0,
    val minutesToday: Int = 0,
    val streakDays: Int = 0,
)

internal fun computePreviousDayKey(dayKey: String): String? {
    val parsed = dayKey.parseFromDayOrNull() ?: return null
    return Calendar.getInstance().apply {
        time = parsed
        add(Calendar.DAY_OF_YEAR, -1)
    }.time.formatToDay()
}

object LocalNotesStore {
    private const val PREF_NAME = "local_notes_and_bells"
    private const val KEY_NOTES_MAP = "notes_map_v1"
    private const val KEY_BELLS = "bell_schedule_v1"
    private const val KEY_BELL_PRESET = "bell_preset_v1"
    private const val KEY_FOCUS_STATS = "focus_stats_v1"
    private const val KEY_GDZ_AUTHORS = "gdz_authors_v1"
    private const val KEY_GDZ_BOOK_PATHS = "gdz_book_paths_v2"
    private const val KEY_GDZ_BOOK_TITLES = "gdz_book_titles_v2"
    private val gson = Gson()

    private val _bellsVersion = MutableStateFlow(0)
    val bellsVersion: StateFlow<Int> = _bellsVersion.asStateFlow()

    private val _gdzVersion = MutableStateFlow(0)
    val gdzVersion: StateFlow<Int> = _gdzVersion.asStateFlow()

    fun defaultBells(): List<BellSlot> = presetBells(BellPreset.STANDARD_830)

    fun presetBells(preset: BellPreset): List<BellSlot> = when (preset) {
        BellPreset.STANDARD_830, BellPreset.CUSTOM -> listOf(
            BellSlot(1, "08:30", "09:15"),
            BellSlot(2, "09:25", "10:10"),
            BellSlot(3, "10:30", "11:15"),
            BellSlot(4, "11:35", "12:20"),
            BellSlot(5, "12:30", "13:15"),
            BellSlot(6, "13:25", "14:10"),
            BellSlot(7, "14:20", "15:05"),
        )
        BellPreset.EARLY_800 -> listOf(
            BellSlot(1, "08:00", "08:45"),
            BellSlot(2, "08:55", "09:40"),
            BellSlot(3, "10:00", "10:45"),
            BellSlot(4, "11:05", "11:50"),
            BellSlot(5, "12:00", "12:45"),
            BellSlot(6, "12:55", "13:40"),
            BellSlot(7, "13:50", "14:35"),
        )
        BellPreset.SHORTENED_35 -> listOf(
            BellSlot(1, "08:30", "09:05"),
            BellSlot(2, "09:15", "09:50"),
            BellSlot(3, "10:05", "10:40"),
            BellSlot(4, "10:55", "11:30"),
            BellSlot(5, "11:40", "12:15"),
            BellSlot(6, "12:25", "13:00"),
            BellSlot(7, "13:10", "13:45"),
        )
        BellPreset.SECOND_SHIFT_1330 -> listOf(
            BellSlot(1, "13:30", "14:15"),
            BellSlot(2, "14:25", "15:10"),
            BellSlot(3, "15:25", "16:10"),
            BellSlot(4, "16:25", "17:10"),
            BellSlot(5, "17:20", "18:05"),
            BellSlot(6, "18:15", "19:00"),
        )
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun loadAllNotes(context: Context): Map<String, String> {
        val raw = prefs(context).getString(KEY_NOTES_MAP, null) ?: return emptyMap()
        return runCatching {
            val type = object : TypeToken<Map<String, String>>() {}.type
            gson.fromJson<Map<String, String>>(raw, type).orEmpty()
        }.getOrDefault(emptyMap())
    }

    fun getNote(context: Context, key: String): String =
        loadAllNotes(context)[key].orEmpty()

    fun setNote(context: Context, key: String, text: String) {
        val updated = loadAllNotes(context).toMutableMap()
        val trimmed = text.trim()
        if (trimmed.isEmpty()) updated.remove(key) else updated[key] = trimmed
        prefs(context).edit().putString(KEY_NOTES_MAP, gson.toJson(updated)).apply()
    }

    fun loadBellPresetId(context: Context): String {
        val stored = prefs(context).getString(KEY_BELL_PRESET, null)
        if (!stored.isNullOrBlank()) return BellPreset.fromId(stored).name
        return BellPreset.fromId(CustomizationPrefs.state(context).value.bellPresetId).name
    }

    fun loadBellPreset(context: Context): BellPreset =
        BellPreset.fromId(loadBellPresetId(context))

    fun applyBellPreset(context: Context, preset: BellPreset): List<BellSlot> {
        val appCtx = context.applicationContext
        val targetBells = if (preset == BellPreset.CUSTOM) {
            loadBells(appCtx)
        } else {
            presetBells(preset)
        }
        prefs(appCtx).edit()
            .putString(KEY_BELL_PRESET, preset.name)
            .putString(KEY_BELLS, gson.toJson(targetBells))
            .apply()
        runCatching {
            CustomizationPrefs.update(appCtx) { it.copy(bellPresetId = preset.name) }
        }
        _bellsVersion.value += 1
        return targetBells
    }

    fun loadBells(context: Context): List<BellSlot> {
        val raw = prefs(context).getString(KEY_BELLS, null)
        if (raw.isNullOrBlank()) {
            return presetBells(loadBellPreset(context))
        }
        return runCatching {
            val type = object : TypeToken<List<BellSlot>>() {}.type
            gson.fromJson<List<BellSlot>>(raw, type)?.takeIf { it.isNotEmpty() }
                ?: presetBells(loadBellPreset(context))
        }.getOrDefault(presetBells(loadBellPreset(context)))
    }

    fun saveBells(context: Context, bells: List<BellSlot>, markCustom: Boolean = true) {
        val appCtx = context.applicationContext
        val clean = bells.filter { slot ->
            val s = parseTimeToMinutes(slot.start)
            val e = parseTimeToMinutes(slot.end)
            s != null && e != null && e > s
        }.ifEmpty { defaultBells() }
        val editor = prefs(appCtx).edit().putString(KEY_BELLS, gson.toJson(clean))
        if (markCustom) {
            editor.putString(KEY_BELL_PRESET, BellPreset.CUSTOM.name)
        }
        editor.apply()
        if (markCustom) {
            runCatching {
                CustomizationPrefs.update(appCtx) { it.copy(bellPresetId = BellPreset.CUSTOM.name) }
            }
        }
        _bellsVersion.value += 1
    }

    fun clearNotes(context: Context) {
        prefs(context).edit().remove(KEY_NOTES_MAP).apply()
    }

    fun loadFocusStats(context: Context, todayKey: String = Date().formatToDay()): FocusStats {
        val raw = prefs(context).getString(KEY_FOCUS_STATS, null) ?: return FocusStats(dateKey = todayKey)
        val parsed = runCatching { gson.fromJson(raw, FocusStats::class.java) }.getOrNull()
            ?: return FocusStats(dateKey = todayKey)
        return if (parsed.dateKey == todayKey) {
            parsed
        } else {
            val yesterdayKey = computePreviousDayKey(todayKey)
            FocusStats(
                dateKey = todayKey,
                sessionsToday = 0,
                minutesToday = 0,
                streakDays = if (yesterdayKey != null && parsed.dateKey == yesterdayKey) parsed.streakDays else 0
            )
        }
    }

    fun recordFocusSession(
        context: Context,
        minutes: Int,
        todayKey: String = Date().formatToDay(),
    ): FocusStats {
        val current = loadFocusStats(context, todayKey)
        val nextStreak = if (current.sessionsToday == 0) current.streakDays + 1 else current.streakDays.coerceAtLeast(1)
        val updated = FocusStats(
            dateKey = todayKey,
            sessionsToday = current.sessionsToday + 1,
            minutesToday = current.minutesToday + minutes.coerceAtLeast(1),
            streakDays = nextStreak
        )
        prefs(context).edit().putString(KEY_FOCUS_STATS, gson.toJson(updated)).apply()
        return updated
    }

    fun clearFocusStats(context: Context) {
        prefs(context).edit().remove(KEY_FOCUS_STATS).apply()
    }

    private fun loadStringMap(context: Context, key: String): Map<String, String> {
        val raw = prefs(context).getString(key, null) ?: return emptyMap()
        return runCatching {
            val type = object : TypeToken<Map<String, String>>() {}.type
            gson.fromJson<Map<String, String>>(raw, type).orEmpty()
        }.getOrDefault(emptyMap())
    }

    private fun gdzTemplateKey(canonicalSubject: String, grade: Int?): String =
        "${canonicalSubject.trim().lowercase()}::${grade ?: 0}"

    fun getGdzAuthor(context: Context, canonicalSubject: String): String? =
        loadStringMap(context, KEY_GDZ_AUTHORS)[canonicalSubject.trim().lowercase()]?.takeIf { it.isNotBlank() }

    fun setGdzAuthor(context: Context, canonicalSubject: String, author: String?) {
        val key = canonicalSubject.trim().lowercase()
        val updated = loadStringMap(context, KEY_GDZ_AUTHORS).toMutableMap()
        val clean = author?.trim().orEmpty()
        if (clean.isEmpty()) updated.remove(key) else updated[key] = clean
        prefs(context).edit().putString(KEY_GDZ_AUTHORS, gson.toJson(updated)).apply()
        _gdzVersion.value += 1
    }

    fun getGdzBookPath(context: Context, canonicalSubject: String, grade: Int?): String? =
        loadStringMap(context, KEY_GDZ_BOOK_PATHS)[gdzTemplateKey(canonicalSubject, grade)]?.takeIf { it.isNotBlank() }

    fun getGdzBookTitle(context: Context, canonicalSubject: String, grade: Int?): String? =
        loadStringMap(context, KEY_GDZ_BOOK_TITLES)[gdzTemplateKey(canonicalSubject, grade)]?.takeIf { it.isNotBlank() }

    fun setGdzBook(context: Context, canonicalSubject: String, grade: Int?, bookPath: String?, bookTitle: String?) {
        val key = gdzTemplateKey(canonicalSubject, grade)
        val paths = loadStringMap(context, KEY_GDZ_BOOK_PATHS).toMutableMap()
        val titles = loadStringMap(context, KEY_GDZ_BOOK_TITLES).toMutableMap()
        val cleanPath = bookPath?.trim().orEmpty()
        if (cleanPath.isEmpty()) {
            paths.remove(key)
            titles.remove(key)
        } else {
            paths[key] = cleanPath
            val cleanTitle = bookTitle?.trim().orEmpty()
            if (cleanTitle.isNotEmpty()) titles[key] = cleanTitle else titles.remove(key)
        }
        prefs(context).edit()
            .putString(KEY_GDZ_BOOK_PATHS, gson.toJson(paths))
            .putString(KEY_GDZ_BOOK_TITLES, gson.toJson(titles))
            .apply()
        _gdzVersion.value += 1
    }

    fun clearAllGdzPrefs(context: Context) {
        prefs(context).edit()
            .remove(KEY_GDZ_AUTHORS)
            .remove(KEY_GDZ_BOOK_PATHS)
            .remove(KEY_GDZ_BOOK_TITLES)
            .apply()
        _gdzVersion.value += 1
    }
}
