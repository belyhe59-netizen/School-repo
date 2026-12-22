package org.bxkr.octodiary.models.lesson2


import com.google.gson.annotations.SerializedName

data class Details(
    @SerializedName("additional_materials")
    val additionalMaterials: List<AdditionalMaterial>? = emptyList(),
    @SerializedName("content")
    val content: List<Any?>? = emptyList(),
    @SerializedName("lessonId")
    val lessonId: Int = 0,
    @SerializedName("lesson_topic")
    val lessonTopic: String? = null,
    @SerializedName("theme")
    val theme: Theme? = null
)