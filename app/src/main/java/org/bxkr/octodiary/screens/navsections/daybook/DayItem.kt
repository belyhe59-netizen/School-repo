package org.bxkr.octodiary.screens.navsections.daybook

import org.bxkr.octodiary.parseLongDateOrNull

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.R
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.parseLongDate

fun LazyListScope.DayItem(
    day: List<Event>,
    showLessonNumbers: Boolean,
    showBreaks: Boolean,
    reversed: Boolean = false,
    addBelow: @Composable () -> Unit = {},
) {
    val displayed = if (reversed) day.asReversed() else day
    val planEvents = day.filter { it.source == "PLAN" }
    itemsIndexed(displayed) { index, it ->
        val cardShape =
            if (displayed.size == 1) MaterialTheme.shapes.large
            else if (index == 0) MaterialTheme.shapes.extraSmall.copy(
                topStart = MaterialTheme.shapes.large.topStart,
                topEnd = MaterialTheme.shapes.large.topEnd
            ) else if (index == displayed.lastIndex) MaterialTheme.shapes.extraSmall.copy(
                bottomStart = MaterialTheme.shapes.large.bottomStart,
                bottomEnd = MaterialTheme.shapes.large.bottomEnd
            ) else MaterialTheme.shapes.extraSmall
        val cardColor = MaterialTheme.colorScheme.run {
            when (it.source) {
                "AE" -> secondaryContainer
                "EC" -> primaryContainer
                "EVENTS" -> tertiaryContainer
                else -> surfaceContainer
            }
        }
        Card(
            Modifier
                .padding(bottom = 2.dp)
                .fillMaxWidth(),
            shape = cardShape,
            colors = CardDefaults.cardColors(containerColor = cardColor)
        ) {
            EventItem(
                event = it,
                index = planEvents.indexOf(it),
                showLessonNumbers = showLessonNumbers
            )
        }
        if ((index != displayed.lastIndex) && showBreaks) {
            val currentEndDate = it.finishAt.parseLongDateOrNull()
            val nextStartDate = displayed[index + 1].startAt.parseLongDateOrNull()
            val breakDuration = if (currentEndDate != null && nextStartDate != null) {
                if (reversed) {
                    (currentEndDate.time - nextStartDate.time).div(60000).toInt()
                } else {
                    (nextStartDate.time - currentEndDate.time).div(60000).toInt()
                }
            } else 0
            if (breakDuration in 1..240) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .border(
                            2.dp,
                            MaterialTheme.colorScheme.surfaceContainer,
                            MaterialTheme.shapes.extraSmall
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        pluralStringResource(R.plurals.minute_break, breakDuration, breakDuration),
                        Modifier
                            .alpha(.6f)
                            .padding(start = 16.dp),
                        MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }
    item {
        addBelow()
    }
}
