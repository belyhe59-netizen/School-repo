package org.bxkr.octodiary.screens.navsections.marks

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.contentDependentActionLive
import org.bxkr.octodiary.formatToDay
import org.bxkr.octodiary.models.marklistdate.Mark
import org.bxkr.octodiary.parseFromDay
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.parseSimpleLongDateOrNull
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.watch.watchRotaryLazyScroll
import androidx.compose.foundation.lazy.rememberLazyListState

@Composable
fun MarksByDate() {
    val filterState = remember { mutableStateOf(DateMarkFilterType.ByUpdated) }
    LaunchedEffect(Unit) {
        contentDependentActionLive.postValue { DateMarkFilter(state = filterState) }
    }
    val payload = if (DataService.hasMarksDate) DataService.marksDate.payload else emptyList()
    val daySplitMarks = remember(payload, filterState.value) {
        payload.sortedByDescending {
            when (filterState.value) {
                DateMarkFilterType.ByUpdated -> it.updatedAt.parseSimpleLongDateOrNull()?.time ?: 0L
                DateMarkFilterType.ByLessonDate -> it.lessonDate.parseFromDayOrNull()?.time ?: 0L
            }
        }.fold(mutableListOf<MutableList<Mark>>()) { sum, it ->
            val shouldSplit = if (sum.isEmpty()) true else when (filterState.value) {
                DateMarkFilterType.ByUpdated -> {
                    (sum.last().first().updatedAt.parseSimpleLongDateOrNull()?.formatToDay() ?: "") !=
                        (it.updatedAt.parseSimpleLongDateOrNull()?.formatToDay() ?: "")
                }
                DateMarkFilterType.ByLessonDate -> {
                    sum.last().first().lessonDate != it.lessonDate
                }
            }
            if (shouldSplit) {
                sum.add(mutableListOf(it))
            } else {
                sum.last().add(it)
            }
            sum
        }
    }
    val metrics = LocalAdaptiveMetrics.current
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier
            .then(if (metrics.isWatch) Modifier.watchRotaryLazyScroll(listState) else Modifier)
            .padding(
                top = if (metrics.isWatch) 4.dp else 8.dp,
                start = if (metrics.isWatch) 10.dp else 16.dp,
                end = if (metrics.isWatch) 10.dp else 16.dp
            ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            bottom = if (metrics.isWatch) metrics.roundBottomPadding + 8.dp else 100.dp
        )
    ) {
        items(daySplitMarks) {
            MarkDay(marks = it, filterState)
        }
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(R.string.last_week_marks_are_shown),
                    Modifier.alpha(.8f),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}
