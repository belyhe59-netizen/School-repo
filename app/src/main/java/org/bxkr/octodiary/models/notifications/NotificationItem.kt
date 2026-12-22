package org.bxkr.octodiary.models.notifications

import com.google.gson.annotations.SerializedName

data class NotificationItem(
    @SerializedName("datetime")
    val datetime: String? = null,
    @SerializedName("event_type")
    val eventType: String? = null,
    @SerializedName("created_at")
    val createdAt: String? = null,
    @SerializedName("updated_at")
    val updatedAt: String? = null,
    @SerializedName("subject_name")
    val subjectName: String? = null,
    @SerializedName("new_hw_description")
    val newHwDescription: String? = null,
    @SerializedName("teacher_name")
    val teacherName: String? = null,
    @SerializedName("new_date_assigned_on")
    val newDateAssignedOn: String? = null,
    @SerializedName("new_date_prepared_for")
    val newDatePreparedFor: String? = null,
    @SerializedName("student_profile_id")
    val studentProfileId: Long? = null,
    @SerializedName("author_profile_id")
    val authorProfileId: Long? = null,
    @SerializedName("lesson_date")
    val lessonDate: String? = null,
    @SerializedName("old_mark_value")
    val oldMarkValue: String? = null,
    @SerializedName("new_mark_value")
    val newMarkValue: String? = null,
    @SerializedName("new_is_exam")
    val newIsExam: Boolean? = null,
    @SerializedName("new_mark_weight")
    val newMarkWeight: Int? = null,
    @SerializedName("control_form_name")
    val controlFormName: String? = null
)
