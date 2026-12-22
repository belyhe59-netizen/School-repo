package org.bxkr.octodiary.screens.navsections.marks

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.R
import org.bxkr.octodiary.contentDependentActionLive
import org.bxkr.octodiary.get
import org.bxkr.octodiary.getMarkConfig
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.watch.watchRotaryLazyScroll
import java.util.Date
import java.util.Locale

private val NothingRed = Color(0xFFE55353)

@Composable
fun MarksBySubject(scrollToSubjectId: Long? = null) {
    val filterState = remember { mutableStateOf(SubjectMarkFilterType.ByAverage) }
    val dataVersion = DataService.dataVersion.intValue
    val custom = LocalAppCustomization.current
    val watchMetrics = LocalAdaptiveMetrics.current

    LaunchedEffect(Unit) {
        contentDependentActionLive.postValue { SubjectMarkFilter(state = filterState) }
    }

    val periods = remember(DataService.marksSubject, dataVersion) {
        DataService.marksSubject
            .maxByOrNull { it.periods?.size ?: 0 }
            ?.periods
            ?.map { it.title to (it.startIso to it.endIso) }
            .orEmpty()
    }

    val defaultPeriod = remember(periods, DataService.marksSubject, dataVersion) {
        val nowMs = Date().time
        periods.firstOrNull {
            val start = it.second.first.parseFromDayOrNull()?.time ?: return@firstOrNull false
            val end = it.second.second.parseFromDayOrNull()?.time ?: return@firstOrNull false
            nowMs in start..(end + 86_399_999L)
        }?.first
            ?: periods.lastOrNull { (title, _) ->
                DataService.marksSubject.any { subj ->
                    subj.periods?.firstOrNull { p -> p.title == title }?.marks?.isNotEmpty() == true
                }
            }?.first
            ?: periods.lastOrNull()?.first
    }

    var selectedPeriodTitle by remember(defaultPeriod) { mutableStateOf(defaultPeriod) }
    val activePeriod = selectedPeriodTitle?.takeIf { title -> periods.any { it.first == title } } ?: defaultPeriod
    val activePeriodIndex = periods.indexOfFirst { it.first == activePeriod }
    val previousPeriodTitle = if (activePeriodIndex > 0) periods[activePeriodIndex - 1].first else null

    val markConfig = getMarkConfig()
    if (periods.isNotEmpty() && activePeriod != null) {
        Column(Modifier.fillMaxSize()) {
            if (periods.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(
                            horizontal = if (watchMetrics.isWatch) 10.dp else 14.dp,
                            vertical = if (watchMetrics.isWatch) 2.dp else 4.dp
                        ),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    periods.forEach { (title, _) ->
                        LiquidGlassPill(
                            selected = title == activePeriod,
                            contentPadding = PaddingValues(
                                horizontal = if (watchMetrics.isWatch) 8.dp else 11.dp,
                                vertical = if (watchMetrics.isWatch) 3.dp else 5.dp
                            ),
                            onClick = { selectedPeriodTitle = title }
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            val periodGpaNum = remember(DataService.marksSubject, activePeriod, dataVersion) {
                val avgs = DataService.marksSubject.mapNotNull {
                    it.periods?.firstOrNull { p -> p.title == activePeriod }?.value?.replace(',', '.')?.toDoubleOrNull()
                }
                if (avgs.isEmpty()) null else avgs.average()
            }
            val prevPeriodGpaNum = remember(DataService.marksSubject, previousPeriodTitle, dataVersion) {
                if (previousPeriodTitle == null) null else {
                    val avgs = DataService.marksSubject.mapNotNull {
                        it.periods?.firstOrNull { p -> p.title == previousPeriodTitle }?.value?.replace(',', '.')?.toDoubleOrNull()
                    }
                    if (avgs.isEmpty()) null else avgs.average()
                }
            }
            val periodDelta = if (periodGpaNum != null && prevPeriodGpaNum != null) {
                periodGpaNum - prevPeriodGpaNum
            } else null

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (watchMetrics.isWatch) 12.dp else 16.dp,
                        vertical = if (watchMetrics.isWatch) 3.dp else 6.dp
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = activePeriod,
                    style = if (watchMetrics.isWatch) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (periodDelta != null && kotlin.math.abs(periodDelta) >= 0.01) {
                        Text(
                            text = String.format(Locale.US, "%+.2f", periodDelta),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (periodDelta < 0.0) NothingRed else Color.White.copy(alpha = 0.78f)
                        )
                    }
                    Text(
                        text = if (periodGpaNum != null) {
                            "Средний: ${String.format(Locale.US, "%.2f", periodGpaNum)}"
                        } else "Средний: —",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (periodGpaNum != null && periodGpaNum < custom.gpaFourThreshold) NothingRed else Color.White
                    )
                }
            }

            AnimatedContent(
                targetState = filterState.value to activePeriod,
                modifier = Modifier.weight(1f),
                label = "filter_anim"
            ) { (filter, targetPeriod) ->
                val subjects = remember(DataService.marksSubject, targetPeriod, filter, dataVersion) {
                    DataService.marksSubject
                        .filter { subject ->
                            subject.periods?.any { it.title == targetPeriod } == true
                        }
                        .run {
                            when (filter) {
                                SubjectMarkFilterType.Alphabetical -> sortedBy { it.subjectName }
                                SubjectMarkFilterType.ByAverage -> sortedByDescending { subject ->
                                    subject.periods?.firstOrNull { it.title == targetPeriod }?.value
                                        ?.replace(',', '.')?.toDoubleOrNull()
                                        ?: -1.0
                                }
                                SubjectMarkFilterType.ByRanking -> sortedBy { subject ->
                                    DataService.subjectRanking.firstOrNull { it.subjectId == subject.subjectId }?.rank?.rankPlace
                                        ?: Int.MAX_VALUE
                                }
                                SubjectMarkFilterType.ByUpdated -> sortedByDescending { subject ->
                                    subject.periods
                                        ?.firstOrNull { it.title == targetPeriod }
                                        ?.marks
                                        ?.maxOfOrNull { it1 ->
                                            it1.date.parseFromDayOrNull()?.toInstant()?.toEpochMilli() ?: 0L
                                        } ?: 0L
                                }
                            }
                        }
                }
                val lazyColumnState = rememberLazyListState()
                val context = LocalContext.current
                val helpingIndex = remember { (0..3).random() }
                val showHints = remember {
                    context.mainPrefs.get<Boolean>("show_calc_hint") ?: true
                }
                Column(Modifier.fillMaxSize()) {
                    LazyColumn(
                        Modifier
                            .fillMaxHeight()
                            .then(if (watchMetrics.isWatch) Modifier.watchRotaryLazyScroll(lazyColumnState) else Modifier)
                            .padding(horizontal = if (watchMetrics.isWatch) 8.dp else 12.dp)
                            .weight(1f),
                        lazyColumnState,
                        contentPadding = PaddingValues(
                            bottom = if (watchMetrics.isWatch) watchMetrics.roundBottomPadding + 8.dp else 112.dp
                        )
                    ) {
                        itemsIndexed(subjects, key = { _, s -> s.subjectId }) { index, subject ->
                            val sentPeriod = subject.periods?.firstOrNull { it.title == targetPeriod }
                            if (sentPeriod != null) {
                                SubjectCard(
                                    period = sentPeriod,
                                    subjectId = subject.subjectId,
                                    subjectName = subject.subjectName,
                                    showRating = sentPeriod == subject.currentPeriod,
                                    markConfig = markConfig,
                                    showHintOnce = (index == helpingIndex) && showHints && !watchMetrics.isWatch
                                )
                            }
                        }
                    }
                    LaunchedEffect(scrollToSubjectId, subjects) {
                        if (scrollToSubjectId != null) {
                            val targetIdx = subjects.indexOfFirst { it.subjectId == scrollToSubjectId }
                            if (targetIdx >= 0) {
                                lazyColumnState.animateScrollToItem(targetIdx)
                            }
                            scrollToSubjectIdLive.postValue(null)
                        }
                    }
                }
            }
        }
    } else {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                stringResource(R.string.no_periods_yet),
                Modifier.alpha(.8f),
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}
