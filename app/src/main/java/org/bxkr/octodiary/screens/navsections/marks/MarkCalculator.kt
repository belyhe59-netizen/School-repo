package org.bxkr.octodiary.screens.navsections.marks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.R
import org.bxkr.octodiary.components.MarkComp
import org.bxkr.octodiary.components.MarkConfig
import org.bxkr.octodiary.components.MarkDynamicsSparkline
import org.bxkr.octodiary.domain.GradeRadarEngine
import org.bxkr.octodiary.get
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.models.events.Mark.MarkCompanion.fromMarkListSubject
import org.bxkr.octodiary.models.marklistsubject.Mark
import org.bxkr.octodiary.models.marklistsubject.Period
import org.bxkr.octodiary.save
import org.bxkr.octodiary.simpleMark
import org.bxkr.octodiary.times
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.DraggableLiquidGlassBar
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.watch.watchRotaryScroll
import java.util.Locale
import kotlin.math.round

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MarkCalculator(
    period: Period,
    subjectId: Long,
    subjectName: String,
    markConfig: MarkConfig,
) {
    val custom = LocalAppCustomization.current
    val metrics = LocalAdaptiveMetrics.current
    var textValue by remember { mutableStateOf("") }
    var marks by remember(period) { mutableStateOf(period.marks) }
    var marksAll by remember(period) { mutableStateOf(period.marks) }
    var targetAvg by remember(custom.gpaFiveThreshold) { mutableDoubleStateOf(custom.gpaFiveThreshold) }
    var plannedWeight by remember { mutableIntStateOf(1) }
    val mainPrefs = LocalContext.current.mainPrefs
    LaunchedEffect(Unit) { mainPrefs.save("show_calc_hint" to false) }
    var choice by remember { mutableStateOf(mainPrefs.get<String>("calculator_mode") ?: "buttons") }

    val goalOptions = remember(custom.gpaFiveThreshold, custom.gpaFourThreshold) {
        buildList<Double> {
            add(custom.gpaFiveThreshold)
            listOf(4.50, 4.60, 4.65, 4.70, custom.gpaFourThreshold, 4.00, 3.50).forEach { g ->
                if (none { kotlin.math.abs(it - g) < 0.005 }) add(g)
            }
        }.sortedDescending()
    }

    val isModified = marks.size != period.marks.size ||
        marks.map { it.id } != period.marks.map { it.id }

    val scrollState = rememberScrollState()
    Box(
        Modifier
            .fillMaxWidth()
            .then(if (metrics.isWatch) Modifier.watchRotaryScroll(scrollState) else Modifier)
            .verticalScroll(scrollState)
    ) {
        if (!metrics.isWatch) {
            Helper(choice, Modifier.align(Alignment.TopEnd))
        }
        Column(
            modifier = Modifier.padding(if (metrics.isWatch) 8.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.mark_calculator),
                        style = if (metrics.isWatch) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        "$subjectName, ${period.title.lowercase()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                }
                if (isModified) {
                    LiquidGlassPill(
                        selected = false,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        onClick = {
                            marks = period.marks
                            marksAll = period.marks
                        }
                    ) {
                        Text("Сбросить", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            val avg = calculateMarkAverage(marks)
            AnimatedVisibility(marks.isValid() && marks.isNotEmpty() && avg != null) {
                val safeAvg = avg ?: 0.0
                val roundedFinal = GradeRadarEngine.roundGrade(
                    average = safeAvg,
                    fiveThreshold = custom.gpaFiveThreshold,
                    fourThreshold = custom.gpaFourThreshold
                )
                val dynamics = remember(marks) {
                    GradeRadarEngine.computeMarkDynamics(marks)
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AverageChip(
                            value = String.format(Locale.US, "%.2f", safeAvg),
                            dynamic = period.dynamic
                        ) {}
                        if (roundedFinal > 0) {
                            FinalChip(roundedFinal.toString())
                        }
                    }

                    Text(
                        text = "Пороги: 5 >= ${String.format(Locale.US, "%.2f", custom.gpaFiveThreshold)} · 4 >= ${String.format(Locale.US, "%.2f", custom.gpaFourThreshold)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color.White.copy(alpha = 0.48f)
                    )

                    // Target goals strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        goalOptions.forEach { goal ->
                            LiquidGlassPill(
                                selected = kotlin.math.abs(targetAvg - goal) < 0.005,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                onClick = { targetAvg = goal }
                            ) {
                                Text(
                                    "Цель ${String.format(Locale.US, "%.2f", goal)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                                )
                            }
                        }
                    }

                    // Weights strip: x1, x2, x3, x5
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Вес:",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.62f),
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 2, 3, 5).forEach { w ->
                                LiquidGlassPill(
                                    selected = plannedWeight == w,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    onClick = { plannedWeight = w }
                                ) {
                                    Text(
                                        "×$w",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                                    )
                                }
                            }
                        }
                    }

                    val addedGrade = if (targetAvg >= 4.0) 5 else 4
                    val needed = computeMarksNeededWithWeight(marks, targetAvg, addedGrade, plannedWeight)
                    val goalFormatted = String.format(Locale.US, "%.2f", targetAvg)
                    val targetHint = when {
                        safeAvg + 1e-9 >= targetAvg -> "Цель $goalFormatted достигнута"
                        needed != null -> "До $goalFormatted: нужно ещё $needed×«$addedGrade» (вес ×$plannedWeight)"
                        else -> "До $goalFormatted нужно более 30 оценок «$addedGrade» (вес ×$plannedWeight)"
                    }
                    Text(
                        text = targetHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (safeAvg < custom.gpaFourThreshold) Color(0xFFE55353) else Color.White.copy(alpha = 0.82f)
                    )

                    if (dynamics.size >= 2) {
                        MarkDynamicsSparkline(
                            points = dynamics,
                            targetThreshold = targetAvg,
                            chartHeight = if (metrics.isWatch) 36.dp else 54.dp,
                            compact = metrics.isWatch,
                            title = "Динамика (симуляция)"
                        )
                    }
                }
            }

            AnimatedVisibility(!marks.isValid()) {
                Text(
                    stringResource(R.string.remove_non_numeric_marks),
                    color = Color(0xFFE55353),
                    style = MaterialTheme.typography.labelMedium
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                marksAll.forEach { mark ->
                    AnimatedVisibility(mark.id in marks.map { it.id }) {
                        MarkComp(
                            fromMarkListSubject(mark),
                            subjectId = subjectId,
                            markConfig = markConfig
                        ) { _, _ ->
                            marks = marks.filter { it.id != mark.id }
                        }
                    }
                }
            }

            val modeLabels = listOf(stringResource(R.string.buttons), stringResource(R.string.keyboard))
            DraggableLiquidGlassBar(
                itemCount = modeLabels.size,
                selectedIndex = if (choice == "keyboard") 1 else 0,
                onSelect = { idx ->
                    choice = if (idx == 1) "keyboard" else "buttons"
                    mainPrefs.save("calculator_mode" to choice)
                },
                modifier = Modifier.fillMaxWidth(),
                barHeight = 40.dp,
                cornerRadius = 20.dp
            ) { idx, isSelected, lensProximity ->
                Text(
                    text = modeLabels[idx],
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = Color.White.copy(alpha = 0.58f + 0.42f * lensProximity),
                    maxLines = 1
                )
            }

            AnimatedContent(choice, label = "mode_anim") { mode ->
                when (mode) {
                    "buttons" -> {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            listOf(5, 4, 3, 2).forEach { value ->
                                MarkComp(
                                    fromMarkListSubject(simpleMark(value, plannedWeight)),
                                    subjectId = subjectId,
                                    markConfig = markConfig,
                                    showPlus = plannedWeight == 1
                                ) { _, _ ->
                                    val newMark = listOf(simpleMark(value, plannedWeight))
                                    marks = marks + newMark
                                    marksAll = marksAll + newMark
                                }
                            }
                        }
                    }

                    "keyboard" -> OutlinedTextField(
                        value = textValue,
                        onValueChange = { textValue = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.add_mark)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color(0xFF333333),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color.White,
                            unfocusedLabelColor = Color(0xFF888888)
                        ),
                        trailingIcon = {
                            IconButton({
                                val newMarks = parseMarksInput(textValue)
                                marks = marks + newMarks
                                marksAll = marksAll + newMarks
                                textValue = ""
                            }) {
                                Icon(
                                    Icons.Rounded.ArrowUpward,
                                    stringResource(R.string.add),
                                    tint = Color.White
                                )
                            }
                        }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Helper(choice: String, modifier: Modifier = Modifier) {
    val tooltipState = rememberTooltipState(isPersistent = true)
    val coroutineScope = rememberCoroutineScope()
    Box(modifier.padding(8.dp)) {
        TooltipBox(
            TooltipDefaults.rememberPlainTooltipPositionProvider(),
            {
                PlainTooltip {
                    Text(
                        stringResource(if (choice == "keyboard") R.string.add_mark_help_keyboard else R.string.add_mark_help_buttons)
                    )
                }
            },
            tooltipState
        ) {
            IconButton({
                coroutineScope.launch { tooltipState.show() }
            }) {
                Icon(
                    Icons.AutoMirrored.Rounded.HelpOutline,
                    stringResource(R.string.help),
                    tint = Color.White.copy(alpha = 0.72f)
                )
            }
        }
    }
}

internal fun List<Mark>.isValid(): Boolean = all { it.value.toIntOrNull() != null }

internal fun calculateMarkAverage(marks: List<Mark>): Double? {
    if (!marks.isValid() || marks.isEmpty()) return null
    val weighted = marks.flatMap { listOf(it.value.toInt()) * it.weight.coerceIn(1, 100) }
    if (weighted.isEmpty()) return null
    val avg = weighted.sum().toDouble() / weighted.size
    if (avg.isNaN() || avg.isInfinite()) return null
    return round(avg * 100.0) / 100.0
}

/**
 * Computes the minimum number of weight-1 [addedMarkValue] marks required
 * for the rounded average of [marks] to reach at least [targetAvg].
 */
internal fun computeMarksNeededForTarget(
    marks: List<Mark>,
    targetAvg: Double,
    addedMarkValue: Int,
    maxAdditional: Int = 30,
): Int? = computeMarksNeededWithWeight(marks, targetAvg, addedMarkValue, weight = 1, maxAdditional = maxAdditional)

internal fun computeMarksNeededWithWeight(
    marks: List<Mark>,
    targetAvg: Double,
    addedMarkValue: Int,
    weight: Int = 1,
    maxAdditional: Int = 30,
): Int? {
    val currentAvg = calculateMarkAverage(marks) ?: return null
    if (currentAvg + 1e-9 >= targetAvg) return 0
    if (addedMarkValue.toDouble() <= targetAvg) return null
    val wAdd = weight.coerceIn(1, 10)
    var totalWeightedSum = 0.0
    var totalWeight = 0
    marks.forEach { m ->
        val w = m.weight.coerceIn(1, 100)
        totalWeightedSum += m.value.toInt() * w
        totalWeight += w
    }
    for (n in 1..maxAdditional) {
        val nextAvg = round(((totalWeightedSum + n * wAdd * addedMarkValue) / (totalWeight + n * wAdd)) * 100.0) / 100.0
        if (nextAvg + 1e-9 >= targetAvg) return n
    }
    return null
}

internal fun parseMarksInput(input: String): List<Mark> {
    val normalized = input.trim().replace(Regex("\\s+"), " ")
    if (normalized.isBlank()) return emptyList()
    val result = mutableListOf<Mark>()
    normalized.split(' ').forEach { token ->
        if ("^" !in token) {
            val value = token.toIntOrNull()
            if (value != null && value in 1..100) {
                result.add(simpleMark(value))
            }
        } else {
            val components = token.split('^')
            if (components.size == 2) {
                val value = components[0].toIntOrNull()
                val weight = components[1].toIntOrNull()
                if (value != null && weight != null && value in 1..100 && weight in 1..100) {
                    result.add(simpleMark(value, weight))
                }
            }
        }
    }
    return result
}
