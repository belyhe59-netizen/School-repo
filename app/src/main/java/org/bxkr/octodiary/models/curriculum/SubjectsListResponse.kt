package org.bxkr.octodiary.models.curriculum

import com.google.gson.annotations.SerializedName

data class SubjectsListResponse(
    @SerializedName("payload")
    val payload: List<SubjectListItem>? = null
)

data class SubjectListItem(
    @SerializedName("subject_id")
    val subjectId: Long? = null,
    @SerializedName("subject_name")
    val subjectName: String? = null
)
