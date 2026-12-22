package org.bxkr.octodiary.federal

import android.content.Context

/**
 * Снимок оценок между запусками: нужен, чтобы показывать пометку "исправлено"
 * и предыдущее значение при изменении оценки учителем.
 */
class FederalMarksStore(context: Context) {
    private val prefs = context.getSharedPreferences("federal_marks_v1", Context.MODE_PRIVATE)

    fun snapshot(): Map<String, String> =
        prefs.all.entries.mapNotNull { entry -> (entry.value as? String)?.let { entry.key to it } }.toMap()

    fun save(marks: List<FederalMark>) {
        val editor = prefs.edit().clear()
        marks.forEach { editor.putString(it.id, it.value) }
        editor.apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}
