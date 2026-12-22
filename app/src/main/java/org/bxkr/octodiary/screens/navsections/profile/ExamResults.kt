package org.bxkr.octodiary.screens.navsections.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.components.MarkSimple
import org.bxkr.octodiary.formatToLongHumanDate
import org.bxkr.octodiary.formatToLongHumanDateNoTime
import org.bxkr.octodiary.getMarkConfig
import org.bxkr.octodiary.models.govexams.Exam
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassIconButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.watch.watchRotaryLazyScroll
import org.bxkr.octodiary.watch.watchRotaryScroll
import java.util.Date

private val enterTransition1 = slideInHorizontally(tween(200)) { it }
private val exitTransition1 = slideOutHorizontally(tween(200)) { it }
private val enterTransition2 = slideInHorizontally(tween(200)) { -it }
private val exitTransition2 = slideOutHorizontally(tween(200)) { -it }

@Composable
fun ExamResults() {
    var showDetails by remember { mutableStateOf(false) }
    var detailsExam by remember { mutableStateOf<Exam?>(null) }

    Box(Modifier.animateContentSize()) {
        AnimatedVisibility(!showDetails, enter = enterTransition2, exit = exitTransition2) {
            ExamList {
                detailsExam = it
                showDetails = true
            }
        }
        AnimatedVisibility(showDetails && detailsExam != null, enter = enterTransition1, exit = exitTransition1) {
            detailsExam?.let { exam ->
                ExamDetails(exam) {
                    showDetails = false
                }
            }
        }
    }
}

@Composable
fun ExamList(onClickExam: (Exam) -> Unit) {
    val metrics = LocalAdaptiveMetrics.current
    val govExams = remember(DataService.hasGovExams, DataService.dataVersion.intValue) {
        if (DataService.hasGovExams) DataService.govExams.data else emptyList()
    }
    val shownCategories = remember(govExams) {
        mutableStateMapOf(*govExams.map {
            when (it.formaGia) {
                "ЕГЭ" -> Exam.ExamCategories.UnifiedStateExam
                "ОГЭ" -> Exam.ExamCategories.BasicStateExam
                else -> Exam.ExamCategories.Other
            }
        }.distinct().associateWith { true }.toList().toTypedArray())
    }
    var showApprobation by remember { mutableStateOf(false) }
    val filteredExams = govExams.filter { exam ->
        (shownCategories[exam.examCategory] ?: false) && (!exam.approbation || showApprobation)
    }
    val listState = rememberLazyListState()

    Column(
        Modifier
            .padding(if (metrics.isWatch) 6.dp else 16.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            stringResource(R.string.exam_results),
            style = if (metrics.isWatch) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            stringResource(R.string.gia_title),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.65f)
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            shownCategories.entries.forEach { entry ->
                val labelRes = when (entry.key) {
                    Exam.ExamCategories.UnifiedStateExam -> R.string.ege
                    Exam.ExamCategories.BasicStateExam -> R.string.oge
                    Exam.ExamCategories.Other -> R.string.other
                }
                LiquidGlassPill(
                    selected = entry.value,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    onClick = { shownCategories[entry.key] = !entry.value }
                ) {
                    Text(stringResource(labelRes), style = MaterialTheme.typography.labelSmall)
                }
            }
            LiquidGlassPill(
                selected = showApprobation,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                onClick = { showApprobation = !showApprobation }
            ) {
                Text(stringResource(R.string.approbation), style = MaterialTheme.typography.labelSmall)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (metrics.isWatch) Modifier.watchRotaryLazyScroll(listState) else Modifier),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            itemsIndexed(filteredExams) { _, exam ->
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(14.dp),
                    onClick = { onClickExam(exam) }
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                exam.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            Text(
                                "${exam.formaGia} ${if (exam.approbation) stringResource(R.string.approbation_suffix) else ""}".trim(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.62f)
                            )
                        }
                        MarkSimple(
                            if (exam.normalizedMarkBasis != null) exam.normalizedMarkValue else {
                                if (exam.normalizedMarkValue == "1") stringResource(R.string.exam_passed)
                                else stringResource(R.string.exam_failed)
                            },
                            getMarkConfig()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExamDetails(exam: Exam, onDismiss: () -> Unit) {
    val metrics = LocalAdaptiveMetrics.current
    val scroll = rememberScrollState()
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (metrics.isWatch) Modifier.watchRotaryScroll(scroll) else Modifier)
            .verticalScroll(scroll)
            .padding(if (metrics.isWatch) 6.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LiquidGlassIconButton(onClick = onDismiss) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(id = R.string.back))
        }
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        exam.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        "${exam.formaGia} ${if (exam.approbation) stringResource(R.string.approbation_suffix) else ""}".trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.70f)
                    )
                    Text(
                        exam.date.parseFromDayOrNull()?.formatToLongHumanDateNoTime() ?: exam.date,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.58f)
                    )
                }
                MarkSimple(
                    if (exam.normalizedMarkBasis != null) exam.normalizedMarkValue else {
                        if (exam.normalizedMarkValue == "1") stringResource(R.string.exam_passed)
                        else stringResource(R.string.exam_failed)
                    },
                    getMarkConfig()
                )
            }
        }

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(14.dp)
        ) {
            Text(
                stringResource(R.string.results),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Spacer(Modifier.height(4.dp))
            Text(
                Date().apply { time = exam.timeStamp * 1000 }
                    .formatToLongHumanDate(stringResource(R.string.at_time)),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.62f)
            )
            Spacer(Modifier.height(6.dp))
            val pointsText = if (exam.primaryMarkBasis != 0) {
                stringResource(
                    R.string.t_points_of_t,
                    exam.primaryMarkValue.toString(),
                    exam.primaryMarkBasis.toString()
                )
            } else {
                stringResource(R.string.t_points, exam.primaryMarkValue.toString())
            }
            Text(
                pointsText,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            if (exam.examResult.variant != 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "${stringResource(R.string.variant)}: ${exam.examResult.variant}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
            }
            val partScore = @Composable { part: Int, value: Int ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        stringResource(part),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                    Text(
                        stringResource(R.string.t_points, value.toString()),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = Color.White
                    )
                }
            }
            exam.examResult.run {
                if (scoreA != 0) partScore(R.string.part_a, scoreA)
                if (scoreB != 0) partScore(R.string.part_b, scoreB)
                if (scoreC != 0) partScore(R.string.part_c, scoreC)
                if (scoreD != 0) partScore(R.string.part_d, scoreD)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
