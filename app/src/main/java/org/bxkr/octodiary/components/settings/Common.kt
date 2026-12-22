package org.bxkr.octodiary.components.settings

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import org.bxkr.octodiary.BellPreset
import org.bxkr.octodiary.BellSlot
import org.bxkr.octodiary.BuildConfig
import org.bxkr.octodiary.CustomizationPrefs
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LocalActivity
import org.bxkr.octodiary.LocalNotesStore
import org.bxkr.octodiary.R
import org.bxkr.octodiary.parseTimeToMinutes
import org.bxkr.octodiary.screens.navsections.daybook.shareScheduleAsIcs
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPrimaryButton
import java.util.Locale
import kotlin.math.roundToInt

object CommonPrefs {
    val breaks = SwitchPreferenceSpec(
        titleRes = R.string.show_breaks,
        prefKey = "breaks",
        defaultValue = true
    )
    val showLessonNumbers = SwitchPreferenceSpec(
        titleRes = R.string.show_lesson_numbers,
        prefKey = "show_lesson_numbers",
        defaultValue = true
    )
    val showOnlyPlan = SwitchPreferenceSpec(
        titleRes = R.string.show_only_plan,
        descriptionRes = R.string.show_only_plan_desc,
        prefKey = "show_only_plan",
        defaultValue = false
    )
    val weekStartsAlwaysMonday = SwitchPreferenceSpec(
        titleRes = R.string.week_starts_always_on_monday,
        descriptionRes = R.string.week_starts_always_on_monday_desc,
        prefKey = "week_starts_always_on_monday",
        defaultValue = false
    )
    val mainRating = SwitchPreferenceSpec(
        titleRes = R.string.main_rating,
        prefKey = "main_rating",
        defaultValue = true
    )
    val subjectRating = SwitchPreferenceSpec(
        titleRes = R.string.subject_rating,
        prefKey = "subject_rating",
        defaultValue = true
    )
    val hideDefaultWeight = SwitchPreferenceSpec(
        titleRes = R.string.hide_default_weight,
        prefKey = "hide_default_weight",
        defaultValue = true
    )
    val markHighlighting = SwitchPreferenceSpec(
        titleRes = R.string.mark_highlighting,
        descriptionRes = R.string.mark_highlighting_desc,
        prefKey = "mark_highlighting",
        defaultValue = true
    )
}

@Composable
fun Common() {
    val activity = LocalActivity.current
    val metrics = LocalAdaptiveMetrics.current
    val custom by CustomizationPrefs.state(activity).collectAsState()
    val bellsVersion by LocalNotesStore.bellsVersion.collectAsState()

    with(CommonPrefs) {
        Category(stringResource(R.string.diary)) {
            breaks.BasicSwitchPreference()
            showLessonNumbers.BasicSwitchPreference()
            showOnlyPlan.BasicSwitchPreference()
            weekStartsAlwaysMonday.BasicSwitchPreference()
        }

        // Bell schedule presets & custom slot editor
        Category(stringResource(R.string.bell_schedule_title)) {
            val activePreset = remember(bellsVersion, custom.bellPresetId) {
                LocalNotesStore.loadBellPreset(activity)
            }
            val loadedBells = remember(bellsVersion, custom.bellPresetId) {
                LocalNotesStore.loadBells(activity)
            }
            var showBellEditor by remember { mutableStateOf(false) }
            val draftSlots = remember { mutableStateListOf<BellSlot>() }
            LaunchedEffect(loadedBells) {
                draftSlots.clear()
                draftSlots.addAll(loadedBells)
            }

            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (metrics.isWatch) 8.dp else 16.dp, vertical = 4.dp),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Пресет звонков",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = activePreset.shortLabelRu,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            BellPreset.STANDARD_830,
                            BellPreset.EARLY_800,
                            BellPreset.SHORTENED_35,
                            BellPreset.SECOND_SHIFT_1330
                        ).forEach { preset ->
                            LiquidGlassPill(
                                selected = activePreset == preset,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                onClick = {
                                    LocalNotesStore.applyBellPreset(activity, preset)
                                    Toast.makeText(activity, preset.labelRu, Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text(
                                    text = if (metrics.isWatch) preset.shortLabelRu else preset.labelRu,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    // Compact preview of current bell times
                    val previewText = loadedBells.take(4).joinToString(" · ") { "${it.number}: ${it.start}–${it.end}" }
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color.White.copy(alpha = 0.58f)
                    )

                    if (!metrics.isWatch) {
                        LiquidGlassPill(
                            selected = showBellEditor,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            onClick = { showBellEditor = !showBellEditor }
                        ) {
                            Text(
                                text = if (showBellEditor) "Скрыть редактор звонков" else "Редактировать звонки (${draftSlots.size})",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        if (showBellEditor) {
                            val fieldColors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color(0xFF2A2A2A),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = Color.White,
                                unfocusedLabelColor = Color(0xFF888888)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                draftSlots.forEachIndexed { idx, slot ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "${slot.number}.",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                            color = Color.White.copy(alpha = 0.72f),
                                            modifier = Modifier.width(22.dp)
                                        )
                                        OutlinedTextField(
                                            value = slot.start,
                                            onValueChange = { v ->
                                                draftSlots[idx] = slot.copy(start = v.take(5))
                                            },
                                            label = { Text("Начало") },
                                            singleLine = true,
                                            colors = fieldColors,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = slot.end,
                                            onValueChange = { v ->
                                                draftSlots[idx] = slot.copy(end = v.take(5))
                                            },
                                            label = { Text("Конец") },
                                            singleLine = true,
                                            colors = fieldColors,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                LiquidGlassPrimaryButton(
                                    text = "Сохранить звонки",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        val valid = draftSlots.filter { s ->
                                            val sm = parseTimeToMinutes(s.start)
                                            val em = parseTimeToMinutes(s.end)
                                            sm != null && em != null && em > sm
                                        }
                                        if (valid.isEmpty()) {
                                            Toast.makeText(activity, "Укажите корректное время ЧЧ:ММ", Toast.LENGTH_SHORT).show()
                                        } else {
                                            LocalNotesStore.saveBells(activity, valid, markCustom = true)
                                            Toast.makeText(activity, "Расписание звонков сохранено", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // GPA Rounding Thresholds
        Category(stringResource(R.string.gpa_threshold_title)) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (metrics.isWatch) 8.dp else 16.dp, vertical = 4.dp),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Порог округления для радара четверти и калькулятора оценок",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(4.50, 4.60, 4.65, 4.70).forEach { fivePreset ->
                            val fourPreset = ((fivePreset - 1.0) * 100.0).roundToInt() / 100.0
                            val isSelected = kotlin.math.abs(custom.gpaFiveThreshold - fivePreset) < 0.015
                            LiquidGlassPill(
                                selected = isSelected,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                onClick = {
                                    CustomizationPrefs.update(activity) {
                                        it.copy(
                                            gpaFiveThreshold = fivePreset,
                                            gpaFourThreshold = fourPreset
                                        )
                                    }
                                }
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.2f", fivePreset),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Порог на «5»", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        Text(
                            String.format(Locale.US, "%.2f", custom.gpaFiveThreshold),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Slider(
                        value = custom.gpaFiveThreshold.toFloat().coerceIn(4.50f, 4.90f),
                        valueRange = 4.50f..4.90f,
                        onValueChange = { v ->
                            val snapped = (v * 20f).roundToInt() / 20.0
                            CustomizationPrefs.update(activity) { it.copy(gpaFiveThreshold = snapped) }
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Порог на «4»", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        Text(
                            String.format(Locale.US, "%.2f", custom.gpaFourThreshold),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Slider(
                        value = custom.gpaFourThreshold.toFloat().coerceIn(3.50f, 3.90f),
                        valueRange = 3.50f..3.90f,
                        onValueChange = { v ->
                            val snapped = (v * 20f).roundToInt() / 20.0
                            CustomizationPrefs.update(activity) { it.copy(gpaFourThreshold = snapped) }
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        )
                    )
                }
            }
        }

        if (!metrics.isWatch && !BuildConfig.IS_WATCH_BUILD) {
            Category("Помощник ГДЗ") {
                val detectedGrade = remember(DataService.hasProfile, DataService.currentProfile) {
                    org.bxkr.octodiary.domain.GdzResolver.resolveStudentGrade(DataService.currentChildOrNull(), 0)
                }
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Авто-поиск ГДЗ в заданиях",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Определяет предмет, класс и номер и открывает решение напрямую на GDZ.ru в браузере телефона",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = custom.showGdzHelper,
                                onCheckedChange = { checked ->
                                    CustomizationPrefs.update(activity) { it.copy(showGdzHelper = checked) }
                                }
                            )
                        }

                        if (custom.showGdzHelper) {
                            Text(
                                text = "Класс для ГДЗ${detectedGrade?.let { " (из профиля: $it)" }.orEmpty()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LiquidGlassPill(
                                    selected = custom.gdzGradeOverride == 0,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                    onClick = {
                                        CustomizationPrefs.update(activity) { it.copy(gdzGradeOverride = 0) }
                                    }
                                ) {
                                    Text("Авто", style = MaterialTheme.typography.labelSmall)
                                }
                                (1..11).forEach { g ->
                                    LiquidGlassPill(
                                        selected = custom.gdzGradeOverride == g,
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp),
                                        onClick = {
                                            CustomizationPrefs.update(activity) { it.copy(gdzGradeOverride = g) }
                                        }
                                    ) {
                                        Text(
                                            text = "$g",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                                        )
                                    }
                                }
                            }

                            LiquidGlassButton(
                                text = "Сбросить выбранные учебники ГДЗ",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    LocalNotesStore.clearAllGdzPrefs(activity)
                                    Toast.makeText(activity, "Выбранные учебники ГДЗ сброшены", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }

            Category(stringResource(R.string.export_ics_label)) {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Сохраните или отправьте текущее расписание в любой внешний календарь (Google Calendar, Яндекс, iCloud) в формате RFC 5545 (.ics).",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.70f)
                        )
                        LiquidGlassButton(
                            text = stringResource(R.string.export_ics_label),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val events = if (DataService.hasEventCalendar) DataService.eventCalendar else emptyList()
                                shareScheduleAsIcs(activity, events)
                            }
                        )
                    }
                }
            }
        }

        Category(stringResource(R.string.ratings)) {
            mainRating.BasicSwitchPreference()
            subjectRating.BasicSwitchPreference()
        }
        Category(stringResource(R.string.marks)) {
            hideDefaultWeight.BasicSwitchPreference()
            markHighlighting.BasicSwitchPreference()
        }
    }
}
