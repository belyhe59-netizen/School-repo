package org.bxkr.octodiary.screens.navsections.daybook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Calendar

@Composable
fun CalendarCell(
    date: Calendar,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val configuration = LocalConfiguration.current
    val number = date.get(Calendar.DAY_OF_MONTH).toString()
    val shortName =
        date.getDisplayName(
            Calendar.DAY_OF_WEEK, Calendar.SHORT, configuration.locales[0]
        ) ?: ""
    Column(
        modifier = modifier.padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(24.dp)
                .background(
                    if (selected) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
        Text(
            text = shortName.lowercase(),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color.White.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.45f)
        )
    }
}
