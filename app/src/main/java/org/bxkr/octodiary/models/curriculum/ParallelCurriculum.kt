package org.bxkr.octodiary.models.curriculum

import com.google.gson.annotations.SerializedName

data class ParallelCurriculum(
    @SerializedName("title")
    val title: String? = null,
    @SerializedName("hours")
    val hours: Int? = null,
    @SerializedName("short_name")
    val shortName: String? = null,
    @SerializedName("education_level")
    val educationLevel: String? = null,
    @SerializedName("days_in_week")
    val daysInWeek: Int? = null,
    @SerializedName("education_form")
    val educationForm: String? = null,
    @SerializedName("class_level_id")
    val classLevelId: Int? = null,
    @SerializedName("is_adapted")
    val isAdapted: Boolean? = null,
    @SerializedName("sections")
    val sections: List<CurriculumSection>? = null
)

data class CurriculumSection(
    @SerializedName("knowledge_field_name")
    val knowledgeFieldName: String? = null,
    @SerializedName("subjects")
    val subjects: List<CurriculumSubject>? = null
)

data class CurriculumSubject(
    @SerializedName("subject_name")
    val subjectName: String? = null,
    @SerializedName("subject_id")
    val subjectId: Long? = null,
    @SerializedName("total_hours")
    val totalHours: Int? = null,
    @SerializedName("passed_hours")
    val passedHours: Int? = null,
    @SerializedName("max_hours_per_week")
    val maxHoursPerWeek: Int? = null,
    @SerializedName("min_hours_per_week")
    val minHoursPerWeek: Int? = null,
    @SerializedName("teachers")
    val teachers: List<String>? = null
)
