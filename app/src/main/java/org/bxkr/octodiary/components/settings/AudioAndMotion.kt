package org.bxkr.octodiary.components.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.CustomizationPrefs
import org.bxkr.octodiary.FeaturePrefs
import org.bxkr.octodiary.LocalActivity
import org.bxkr.octodiary.R
import org.bxkr.octodiary.audio.OrganicSoundEngine
import org.bxkr.octodiary.components.SwitchPreference
import org.bxkr.octodiary.get
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.save
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.OrganicAppear
import org.bxkr.octodiary.ui.cosmic.PREF_COSMIC_INTENSITY
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import kotlin.math.roundToInt

@Composable
fun AudioAndMotion() {
    val activity = LocalActivity.current
    val glow = LocalAmoledGlow.current
    val featureConfig by FeaturePrefs.state(activity).collectAsState()
    val custom by CustomizationPrefs.state(activity).collectAsState()

    val hapticsEnabled = remember {
        mutableStateOf(
            activity.mainPrefs.get<Boolean>(OrganicSoundEngine.PREF_HAPTICS_ENABLED) ?: true
        )
    }
    var visualIntensity by remember {
        mutableFloatStateOf(
            (activity.mainPrefs.get<Float>(PREF_COSMIC_INTENSITY) ?: 1.0f).coerceIn(0.3f, 1.4f)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader("Тактильный отклик и контраст")

        SwitchPreference(
            title = stringResource(R.string.cosmic_haptics_title),
            description = stringResource(R.string.cosmic_haptics_desc),
            listenState = hapticsEnabled
        ) { enabled ->
            hapticsEnabled.value = enabled
            activity.mainPrefs.save(OrganicSoundEngine.PREF_HAPTICS_ENABLED to enabled)
        }

        OrganicAppear(visible = true, index = 1) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                accentGlow = glow.tertiaryGlow
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.cosmic_intensity_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                    }
                    Text(
                        "${(visualIntensity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
                Slider(
                    value = visualIntensity,
                    valueRange = 0.3f..1.4f,
                    onValueChange = { visualIntensity = it },
                    onValueChangeFinished = {
                        activity.mainPrefs.save(PREF_COSMIC_INTENSITY to visualIntensity)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White
                    )
                )
            }
        }

        SectionHeader("Вкладки нижней панели")

        FeatureToggleRow(
            title = "Вкладка «Задания»",
            description = "Список и созвездия домашних заданий",
            checked = featureConfig.showTabHomeworks
        ) { enabled ->
            FeaturePrefs.update(activity) { it.copy(showTabHomeworks = enabled) }
        }

        FeatureToggleRow(
            title = "Вкладка «Дашборд»",
            description = "Сводка дня, радар четверти и контрольные",
            checked = featureConfig.showTabDashboard
        ) { enabled ->
            FeaturePrefs.update(activity) { it.copy(showTabDashboard = enabled) }
        }

        FeatureToggleRow(
            title = "Вкладка «Оценки»",
            description = "Предметы, лента, итоги и калькулятор балла",
            checked = featureConfig.showTabMarks
        ) { enabled ->
            FeaturePrefs.update(activity) { it.copy(showTabMarks = enabled) }
        }

        SectionHeader("Модули Дашборда и Профиля")

        FeatureToggleRow(
            title = "Радар четверти",
            description = "Предметы на грани повышения и зоны риска",
            checked = custom.showGradeRadar
        ) { enabled ->
            CustomizationPrefs.update(activity) { it.copy(showGradeRadar = enabled) }
        }

        FeatureToggleRow(
            title = "Контрольные и тесты",
            description = "Ближайшие контрольные, ВПР и проверочные на Дашборде",
            checked = custom.showUpcomingTestsCard
        ) { enabled ->
            CustomizationPrefs.update(activity) { it.copy(showUpcomingTestsCard = enabled) }
        }

        FeatureToggleRow(
            title = "Посещаемость и турникеты",
            description = "Вход/выход по турникетам и журнал пропущенных уроков",
            checked = custom.showAttendanceCard && featureConfig.showModuleVisits
        ) { enabled ->
            CustomizationPrefs.update(activity) { it.copy(showAttendanceCard = enabled) }
            FeaturePrefs.update(activity) { it.copy(showModuleVisits = enabled) }
        }

        FeatureToggleRow(
            title = "Рейтинг в классе",
            description = "Позиция в классе на Дашборде и в Профиле",
            checked = featureConfig.showModuleRating
        ) { enabled ->
            FeaturePrefs.update(activity) { it.copy(showModuleRating = enabled) }
        }

        FeatureToggleRow(
            title = "Питание и баланс",
            description = "Кошелёк и меню столовой в Профиле",
            checked = featureConfig.showModuleMeals
        ) { enabled ->
            FeaturePrefs.update(activity) { it.copy(showModuleMeals = enabled) }
        }

        FeatureToggleRow(
            title = "Результаты экзаменов",
            description = "Блок ОГЭ / ЕГЭ в Профиле",
            checked = featureConfig.showModuleExams
        ) { enabled ->
            FeaturePrefs.update(activity) { it.copy(showModuleExams = enabled) }
        }

        FeatureToggleRow(
            title = "Каникулы и периоды",
            description = "Карточка ближайших каникул и расписание периодов",
            checked = featureConfig.showModuleHolidays
        ) { enabled ->
            FeaturePrefs.update(activity) { it.copy(showModuleHolidays = enabled) }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = Color.White.copy(alpha = 0.85f),
        modifier = Modifier.padding(start = 18.dp, top = 8.dp, bottom = 2.dp)
    )
}

@Composable
private fun FeatureToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val state = remember(checked) { mutableStateOf(checked) }
    SwitchPreference(
        title = title,
        description = description,
        listenState = state
    ) { next ->
        state.value = next
        onCheckedChange(next)
    }
}
