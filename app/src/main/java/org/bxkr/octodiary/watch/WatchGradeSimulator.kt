package org.bxkr.octodiary.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import java.util.Locale
import kotlin.math.ceil

data class SimulatedGradeResult(
    val currentAvg: Double,
    val projectedAvg: Double,
    val delta: Double,
    val nextTarget: Double,
    val neededFivesForTarget: Int,
    val targetGrade: Int = if (nextTarget >= 4.0) 5 else 4,
    val neededMarkWeight: Int = 1,
)

private val WATCH_GRADE_WEIGHTS = listOf(1, 2, 3, 5)
private val WATCH_TARGET_THRESHOLDS = listOf(4.50, 4.60, 4.65, 4.70)

/**
 * Backward-compatible pure weighted grade calculator for Wear OS & Phone:
 * [existingMarks] contains (markValue, weight) pairs; [hypotheticalMarks] assumes weight 1
 * with classic 3.50 / 4.50 rounding boundaries.
 */
fun simulateWeightedAverage(
    existingMarks: List<Pair<Int, Int>>,
    hypotheticalMarks: List<Int>,
): SimulatedGradeResult {
    return simulateWeightedAverageWeighted(
        existingMarks = existingMarks,
        hypotheticalWeightedMarks = hypotheticalMarks.map { it to 1 },
        fiveThreshold = 4.50,
        fourThreshold = 3.50,
        neededMarkWeight = 1,
        fallbackAverage = null,
    )
}

/**
 * Upgraded weighted grade simulator supporting mark weights (`x1 / x2 / x3 / x5`),
 * customizable GPA rounding thresholds (`fiveThreshold` e.g. 4.50/4.60/4.65/4.70, `fourThreshold`),
 * and exact fractional [fallbackAverage] when a subject period only exposes an average string.
 */
fun simulateWeightedAverageWeighted(
    existingMarks: List<Pair<Int, Int>>,
    hypotheticalWeightedMarks: List<Pair<Int, Int>>,
    fiveThreshold: Double = 4.65,
    fourThreshold: Double = 3.65,
    neededMarkWeight: Int = 1,
    fallbackAverage: Double? = null,
): SimulatedGradeResult {
    val safeFive = fiveThreshold.coerceIn(4.50, 4.95)
    val safeFour = fourThreshold.coerceIn(3.50, 3.95)
    val safeWeight = neededMarkWeight.coerceIn(1, 10)

    var baseSum = 0.0
    var baseWeight = 0.0
    existingMarks.forEach { (v, w) ->
        if (v in 1..5 && w > 0) {
            baseSum += v * w
            baseWeight += w
        }
    }
    if (baseWeight <= 0.0 && fallbackAverage != null && fallbackAverage.isFinite() && fallbackAverage in 1.0..5.0) {
        baseSum = fallbackAverage
        baseWeight = 1.0
    }
    val currentAvg = if (baseWeight > 0.0) baseSum / baseWeight else 0.0

    var simSum = baseSum
    var simWeight = baseWeight
    hypotheticalWeightedMarks.forEach { (v, w) ->
        if (v in 1..5 && w > 0) {
            simSum += v * w
            simWeight += w
        }
    }
    val projectedAvg = if (simWeight > 0.0) simSum / simWeight else 0.0
    val delta = projectedAvg - currentAvg

    val eps = 1e-9
    val (targetGrade, nextTarget) = when {
        projectedAvg + eps < safeFour -> 4 to safeFour
        projectedAvg + eps < safeFive -> 5 to safeFive
        else -> 5 to 5.0
    }

    val needed = if (simWeight <= 0.0 || projectedAvg + eps >= nextTarget || nextTarget >= 5.0) {
        0
    } else {
        // (simSum + 5*w*n) / (simWeight + w*n) >= nextTarget
        val denom = safeWeight.toDouble() * (5.0 - nextTarget)
        if (denom <= 1e-9) 0 else {
            val raw = (nextTarget * simWeight - simSum) / denom
            ceil(raw - eps).toInt().coerceAtLeast(1)
        }
    }

    return SimulatedGradeResult(
        currentAvg = currentAvg,
        projectedAvg = projectedAvg,
        delta = delta,
        nextTarget = nextTarget,
        neededFivesForTarget = needed,
        targetGrade = targetGrade,
        neededMarkWeight = safeWeight,
    )
}

@Composable
fun WatchGradeSimulatorModal(
    initialSubjectId: Long? = null,
    onDismiss: () -> Unit,
    defaultFiveThreshold: Double? = null,
    defaultFourThreshold: Double? = null,
) {
    val metrics = LocalAdaptiveMetrics.current
    val custom = LocalAppCustomization.current
    val resolvedDefaultFive = (defaultFiveThreshold ?: custom.gpaFiveThreshold).coerceIn(4.50, 4.90)
    val resolvedDefaultFour = (defaultFourThreshold ?: custom.gpaFourThreshold).coerceIn(3.50, 3.90)
    val dataVersion = DataService.dataVersion.intValue
    val subjects = remember(DataService.marksSubject, dataVersion) {
        if (DataService.hasMarksSubject) {
            DataService.marksSubject.filter { it.currentPeriod != null }
        } else emptyList()
    }
    val initialIdx = remember(subjects, initialSubjectId) {
        if (initialSubjectId == null) 0
        else subjects.indexOfFirst { it.subjectId == initialSubjectId }.coerceAtLeast(0)
    }
    var subjectIdx by remember(subjects.size) { mutableIntStateOf(initialIdx) }
    var selectedWeight by remember { mutableIntStateOf(1) }
    var fiveThreshold by remember(resolvedDefaultFive) {
        mutableDoubleStateOf(resolvedDefaultFive)
    }
    val fourThreshold = remember(fiveThreshold, resolvedDefaultFive, resolvedDefaultFour) {
        val deltaFromDefault = fiveThreshold - resolvedDefaultFive
        (resolvedDefaultFour + deltaFromDefault).coerceIn(3.50, 3.90)
    }
    val addedMarks = remember { mutableStateListOf<Pair<Int, Int>>() }
    val scrollState = rememberScrollState()

    val safeSubjectIdx = subjectIdx.coerceIn(0, (subjects.size - 1).coerceAtLeast(0))
    val activeSubject = subjects.getOrNull(safeSubjectIdx)
    val existingPairs = remember(activeSubject, dataVersion) {
        val marks = activeSubject?.currentPeriod?.marks.orEmpty()
        marks.mapNotNull { m ->
            val v = m.value.trim().toIntOrNull() ?: return@mapNotNull null
            val w = m.weight.coerceAtLeast(1)
            v to w
        }
    }
    val fallbackAverage = remember(activeSubject, dataVersion) {
        activeSubject?.currentPeriod?.value?.trim()?.replace(',', '.')?.toDoubleOrNull()
    }
    val result = remember(existingPairs, fallbackAverage, addedMarks.toList(), selectedWeight, fiveThreshold, fourThreshold) {
        simulateWeightedAverageWeighted(
            existingMarks = existingPairs,
            hypotheticalWeightedMarks = addedMarks.toList(),
            fiveThreshold = fiveThreshold,
            fourThreshold = fourThreshold,
            neededMarkWeight = selectedWeight,
            fallbackAverage = fallbackAverage,
        )
    }

    WatchFullScreenModal(
        title = "Балл",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .watchRotaryScroll(scrollState)
                .verticalScroll(scrollState)
                .padding(
                    PaddingValues(
                        top = metrics.roundTopPadding + 4.dp,
                        bottom = metrics.roundBottomPadding,
                        start = 15.dp,
                        end = 15.dp
                    )
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (subjects.isEmpty()) {
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "Нет оценок для расчета",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            } else {
                // Subject switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF141414))
                            .border(0.75.dp, Color(0xFF2E2E2E), CircleShape)
                            .clickable {
                                subjectIdx = if (safeSubjectIdx == 0) subjects.lastIndex else safeSubjectIdx - 1
                                addedMarks.clear()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Предыдущий",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    Text(
                        text = activeSubject?.subjectName.orEmpty(),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    )

                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF141414))
                            .border(0.75.dp, Color(0xFF2E2E2E), CircleShape)
                            .clickable {
                                subjectIdx = (safeSubjectIdx + 1) % subjects.size
                                addedMarks.clear()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Следующий",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Live simulated average card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0E0E0E))
                        .border(
                            0.75.dp,
                            if (result.projectedAvg > 0.0 && result.projectedAvg < fourThreshold) {
                                Color(0xFFE55353).copy(alpha = 0.65f)
                            } else {
                                Color.White.copy(alpha = 0.22f)
                            },
                            RoundedCornerShape(16.dp)
                        )
                        .padding(vertical = 7.dp, horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val deltaSign = if (result.delta >= 0) "+" else ""
                    Text(
                        text = String.format(Locale.US, "%.2f", result.projectedAvg),
                        color = if (result.projectedAvg > 0.0 && result.projectedAvg < fourThreshold) {
                            Color(0xFFE55353)
                        } else {
                            Color.White
                        },
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    if (addedMarks.isNotEmpty()) {
                        val addedPreview = addedMarks.joinToString(",") { (v, w) ->
                            if (w > 1) "${v}x$w" else "$v"
                        }
                        Text(
                            text = String.format(
                                Locale.US,
                                "было %.2f (%s%.2f) · +%s",
                                result.currentAvg,
                                deltaSign,
                                result.delta,
                                addedPreview
                            ),
                            color = if (result.delta < 0) Color(0xFFE55353) else Color.White.copy(alpha = 0.72f),
                            fontSize = 8.5.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Tap target pill to cycle rounding threshold (4.50 / 4.60 / 4.65 / 4.70)
                    val targetHint = if (result.neededFivesForTarget > 0) {
                        val weightSuffix = if (selectedWeight > 1) " (x$selectedWeight)" else ""
                        String.format(
                            Locale.US,
                            "До %.2f: +%d пят.%s",
                            result.nextTarget,
                            result.neededFivesForTarget,
                            weightSuffix
                        )
                    } else {
                        String.format(Locale.US, "Цель %.2f+ достигнута", fiveThreshold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF161616))
                            .clickable {
                                val nextIdx = (WATCH_TARGET_THRESHOLDS.indexOfFirst {
                                    kotlin.math.abs(it - fiveThreshold) < 0.01
                                } + 1) % WATCH_TARGET_THRESHOLDS.size
                                fiveThreshold = WATCH_TARGET_THRESHOLDS[nextIdx]
                            }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = targetHint,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 8.5.sp,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }

                // Weight selector pills: x1 / x2 / x3 / x5
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WATCH_GRADE_WEIGHTS.forEach { weight ->
                        val active = weight == selectedWeight
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) Color.White else Color(0xFF121212))
                                .border(
                                    0.75.dp,
                                    if (active) Color.White else Color.White.copy(alpha = 0.24f),
                                    RoundedCornerShape(50)
                                )
                                .clickable { selectedWeight = weight }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "x$weight",
                                color = if (active) Color.Black else Color.White.copy(alpha = 0.80f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                // +5 / +4 / +3 / +2 tactile circular pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(5, 4, 3, 2).forEach { mark ->
                        val isLow = mark == 2
                        Box(
                            modifier = Modifier
                                .size(33.dp)
                                .clip(CircleShape)
                                .background(if (mark == 5) Color.White else Color(0xFF141414))
                                .border(
                                    0.75.dp,
                                    if (isLow) Color(0xFFE55353).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.35f),
                                    CircleShape
                                )
                                .clickable {
                                    if (addedMarks.size < 12) addedMarks.add(mark to selectedWeight)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+$mark",
                                color = when {
                                    mark == 5 -> Color.Black
                                    isLow -> Color(0xFFE55353)
                                    else -> Color.White
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                if (addedMarks.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF141414))
                                .border(0.75.dp, Color(0xFF323232), RoundedCornerShape(50))
                                .clickable {
                                    if (addedMarks.isNotEmpty()) addedMarks.removeAt(addedMarks.lastIndex)
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Назад",
                                color = Color.White.copy(alpha = 0.80f),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF141414))
                                .border(0.75.dp, Color(0xFF323232), RoundedCornerShape(50))
                                .clickable { addedMarks.clear() }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Сброс",
                                color = Color.White.copy(alpha = 0.80f),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
