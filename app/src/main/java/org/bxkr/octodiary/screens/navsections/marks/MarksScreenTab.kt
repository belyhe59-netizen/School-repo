package org.bxkr.octodiary.screens.navsections.marks

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Public
import androidx.compose.ui.graphics.vector.ImageVector
import org.bxkr.octodiary.R

enum class MarksScreenTab(
    @StringRes val title: Int,
    val icon: ImageVector,
) {
    ByDate(
        R.string.solar_system_marks,
        Icons.Rounded.Public
    ),
    BySubject(
        R.string.by_subject,
        Icons.Rounded.Book
    ),
    Finals(
        R.string.finals,
        Icons.Rounded.FactCheck
    )
}
