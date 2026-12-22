package org.bxkr.octodiary.models.marklistsubject


import com.google.gson.annotations.SerializedName
import org.bxkr.octodiary.parseFromDayOrNull
import java.util.Date

data class MarkListSubjectItem(
    @SerializedName("average")
    val average: String,
    @SerializedName("average_by_all")
    val averageByAll: String,
    @SerializedName("dynamic")
    val `dynamic`: String,
    @SerializedName("periods")
    val periods: List<Period>?,
    @SerializedName("subject_id")
    val subjectId: Long,
    @SerializedName("subject_name")
    val subjectName: String,
    @SerializedName("year_mark")
    val yearMark: String?,
) {
    val currentPeriod: Period?
        get() = resolveCurrentPeriod(Date().time)

    fun resolveCurrentPeriod(nowMs: Long = Date().time): Period? {
        val list = periods.orEmpty()
        if (list.isEmpty()) return null
        val active = list.firstOrNull { period ->
            val start = period.startIso.parseFromDayOrNull()?.time ?: return@firstOrNull false
            val endDayStart = period.endIso.parseFromDayOrNull()?.time ?: return@firstOrNull false
            val endInclusive = endDayStart + 86_399_999L
            nowMs in start..endInclusive
        }
        if (active != null) return active
        return list.lastOrNull { period ->
            runCatching { period.marks }.getOrNull().orEmpty().isNotEmpty()
        } ?: list.lastOrNull()
    }
}