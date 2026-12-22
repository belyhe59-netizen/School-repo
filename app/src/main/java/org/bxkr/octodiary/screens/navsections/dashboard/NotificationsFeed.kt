package org.bxkr.octodiary.screens.navsections.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.formatToHumanDate
import org.bxkr.octodiary.formatToLongHumanDateNoTime
import org.bxkr.octodiary.models.notifications.NotificationItem
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.parseLongDateOrNull
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.watch.watchRotaryLazyScroll

private val NothingRed = Color(0xFFE55353)

private enum class NotificationFilter {
    ALL, MARKS, HOMEWORKS, OTHER
}

private fun NotificationItem.classify(): NotificationFilter = when {
    !newMarkValue.isNullOrBlank() || !oldMarkValue.isNullOrBlank() ||
        eventType?.contains("mark", ignoreCase = true) == true -> NotificationFilter.MARKS

    !newHwDescription.isNullOrBlank() ||
        eventType?.contains("homework", ignoreCase = true) == true -> NotificationFilter.HOMEWORKS

    else -> NotificationFilter.OTHER
}

@Composable
fun NotificationsFeed() {
    val metrics = LocalAdaptiveMetrics.current
    var selectedFilter by remember { mutableStateOf(NotificationFilter.ALL) }
    val allItems = DataService.notifications
    val filtered = remember(allItems, selectedFilter, DataService.dataVersion.intValue) {
        if (selectedFilter == NotificationFilter.ALL) {
            allItems
        } else {
            allItems.filter { it.classify() == selectedFilter }
        }
    }
    val listState = rememberLazyListState()

    Column(
        Modifier
            .fillMaxWidth()
            .padding(if (metrics.isWatch) 6.dp else 16.dp)
    ) {
        Text(
            stringResource(R.string.notifications),
            style = if (metrics.isWatch) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val pills = listOf(
                NotificationFilter.ALL to R.string.filter_all,
                NotificationFilter.MARKS to R.string.marks,
                NotificationFilter.HOMEWORKS to R.string.homeworks,
                NotificationFilter.OTHER to R.string.other,
            )
            pills.forEach { (flt, labelRes) ->
                LiquidGlassPill(
                    selected = selectedFilter == flt,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    onClick = { selectedFilter = flt }
                ) {
                    Text(stringResource(labelRes), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (filtered.isEmpty()) {
            Text(
                stringResource(R.string.no_notifications),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.62f),
                modifier = Modifier.padding(vertical = 20.dp)
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (metrics.isWatch) Modifier.watchRotaryLazyScroll(listState) else Modifier),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(filtered) { item ->
                    NotificationCard(item)
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(item: NotificationItem) {
    val category = item.classify()
    val icon = when (category) {
        NotificationFilter.MARKS -> Icons.Rounded.Grade
        NotificationFilter.HOMEWORKS -> Icons.Rounded.Assignment
        else -> Icons.Rounded.Notifications
    }
    val rawDate = item.datetime ?: item.createdAt ?: item.lessonDate ?: item.newDatePreparedFor
    val parsedLong = remember(rawDate) { rawDate?.parseLongDateOrNull() }
    val parsedDay = remember(rawDate) { rawDate?.take(10)?.parseFromDayOrNull() }
    val dateLabel = parsedLong?.formatToHumanDate()
        ?: parsedDay?.formatToLongHumanDateNoTime()
        ?: rawDate
    val isLowMark = item.newMarkValue?.trim() == "2" || item.newMarkValue?.trim() == "1"

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(13.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isLowMark) NothingRed else Color.White.copy(alpha = 0.78f),
                modifier = Modifier
                    .padding(end = 10.dp, top = 2.dp)
                    .size(18.dp)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        item.subjectName ?: item.eventType ?: stringResource(R.string.notifications),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    if (!item.newMarkValue.isNullOrBlank()) {
                        val markText = if (!item.oldMarkValue.isNullOrBlank()) {
                            "${item.oldMarkValue} -> ${item.newMarkValue}"
                        } else {
                            item.newMarkValue
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isLowMark) Color(0xFF2B1010) else Color(0xFF161616))
                                .border(
                                    0.8.dp,
                                    if (isLowMark) NothingRed else Color.White.copy(alpha = 0.45f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                markText,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                fontWeight = FontWeight.Bold,
                                color = if (isLowMark) NothingRed else Color.White
                            )
                        }
                    }
                }
                if (!item.newHwDescription.isNullOrBlank()) {
                    Text(
                        item.newHwDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
                if (!item.controlFormName.isNullOrBlank()) {
                    Text(
                        item.controlFormName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
                if (!item.teacherName.isNullOrBlank()) {
                    Text(
                        item.teacherName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.58f)
                    )
                }
                if (!dateLabel.isNullOrBlank()) {
                    Text(
                        dateLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color.White.copy(alpha = 0.45f)
                    )
                }
            }
        }
    }
}
