package org.bxkr.octodiary.models.periods

import com.google.gson.annotations.SerializedName

data class PeriodScheduleItem(
    @SerializedName("date")
    val date: String? = null,
    @SerializedName("type")
    val type: String? = null,
    @SerializedName("title")
    val title: String? = null,
    @SerializedName("description")
    val description: String? = null
)
