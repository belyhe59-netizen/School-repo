package org.bxkr.octodiary.components.settings

import androidx.compose.runtime.LaunchedEffect

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.MutableLiveData
import kotlinx.coroutines.launch
import org.bxkr.octodiary.ButtonVisualStyle
import org.bxkr.octodiary.CustomShapePreset
import org.bxkr.octodiary.CustomizationPrefs
import org.bxkr.octodiary.DashboardViewMode
import org.bxkr.octodiary.FieldSlotConfig
import org.bxkr.octodiary.FontPreset
import org.bxkr.octodiary.HomeworksViewMode
import org.bxkr.octodiary.LessonsViewMode
import org.bxkr.octodiary.LoadingStyle
import org.bxkr.octodiary.LocalActivity
import org.bxkr.octodiary.MarksViewMode
import org.bxkr.octodiary.NetworkRouteMode
import org.bxkr.octodiary.NormalizedPoint
import org.bxkr.octodiary.WeatherType
import org.bxkr.octodiary.components.showOnboardingGuideLive
import org.bxkr.octodiary.network.NetworkService
import org.bxkr.octodiary.normalizeDrawnPolygon
import org.bxkr.octodiary.resolveCustomShape
import org.bxkr.octodiary.screens.registerNotifier
import org.bxkr.octodiary.toFontFamily
import org.bxkr.octodiary.ui.cosmic.LiquidGlassButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPrimaryButton
import org.bxkr.octodiary.ui.cosmic.LocalGravityChaos
import kotlin.math.roundToInt

val requestOpenElementEditorLive = MutableLiveData(false)

@Composable
fun ScreenViewsSettings() {
    val activity = LocalActivity.current
    val custom by CustomizationPrefs.state(activity).collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioHeader("Отображение разделов")

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            EnumPillGroup("Уроки", LessonsViewMode.values().toList(), custom.lessonsViewMode, { it.labelRu }) { m ->
                CustomizationPrefs.update(activity) { it.copy(lessonsViewMode = m) }
            }
            EnumPillGroup("Оценки", MarksViewMode.values().toList(), custom.marksViewMode, { it.labelRu }) { m ->
                CustomizationPrefs.update(activity) { it.copy(marksViewMode = m) }
            }
            EnumPillGroup("Задания", HomeworksViewMode.values().toList(), custom.homeworksViewMode, { it.labelRu }) { m ->
                CustomizationPrefs.update(activity) { it.copy(homeworksViewMode = m) }
            }
            EnumPillGroup("Главная", DashboardViewMode.values().toList(), custom.dashboardViewMode, { it.labelRu }) { m ->
                CustomizationPrefs.update(activity) { it.copy(dashboardViewMode = m) }
            }
            EnumPillGroup("Стиль кнопок", ButtonVisualStyle.values().toList(), custom.buttons.style, { it.labelRu }) { s ->
                CustomizationPrefs.update(activity) { it.copy(buttons = it.buttons.copy(style = s)) }
            }
            EnumPillGroup("Шрифт", FontPreset.values().toList(), custom.fontPreset, { it.labelRu }) { f ->
                CustomizationPrefs.update(activity) { it.copy(fontPreset = f) }
            }
            ToggleRow("Маскот Люм в интерфейсе", custom.showMascot) { v ->
                CustomizationPrefs.update(activity) { it.copy(showMascot = v) }
            }
            ToggleRow("Радар четверти на главной", custom.showGradeRadar) { v ->
                CustomizationPrefs.update(activity) { it.copy(showGradeRadar = v) }
            }
            val viewMetrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current
            if (viewMetrics.isWatch || org.bxkr.octodiary.BuildConfig.IS_WATCH_BUILD) {
                ToggleRow("Деления безеля часов", custom.showWatchBezelTicks) { v ->
                    CustomizationPrefs.update(activity) { it.copy(showWatchBezelTicks = v) }
                }
                ToggleRow("Тихий вибро-звонок за 2 мин до конца", custom.wristBellHapticsEnabled) { v ->
                    CustomizationPrefs.update(activity) { it.copy(wristBellHapticsEnabled = v) }
                }
            }
        }

        StudioHeader("Экран загрузки")

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            val ls = custom.loadingScreen
            EnumPillGroup("Стиль загрузки", LoadingStyle.values().toList(), ls.style, { it.labelRu }) { st ->
                CustomizationPrefs.update(activity) { it.copy(loadingScreen = it.loadingScreen.copy(style = st)) }
            }
            ToggleRow("Точечные часы сверху", ls.showClock) { v ->
                CustomizationPrefs.update(activity) { it.copy(loadingScreen = it.loadingScreen.copy(showClock = v)) }
            }
            ToggleRow("Фразы снизу", ls.showFacts) { v ->
                CustomizationPrefs.update(activity) { it.copy(loadingScreen = it.loadingScreen.copy(showFacts = v)) }
            }
            var titleDraft by remember(ls.customTitle) { mutableStateOf(ls.customTitle) }
            OutlinedTextField(
                value = titleDraft,
                onValueChange = { txt ->
                    titleDraft = txt
                    CustomizationPrefs.update(activity) { it.copy(loadingScreen = it.loadingScreen.copy(customTitle = txt)) }
                },
                label = { Text("Заголовок загрузки") },
                singleLine = true,
                colors = customFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            var factsDraft by remember(ls.customFactsRaw) { mutableStateOf(ls.customFactsRaw) }
            OutlinedTextField(
                value = factsDraft,
                onValueChange = { txt ->
                    factsDraft = txt
                    CustomizationPrefs.update(activity) { it.copy(loadingScreen = it.loadingScreen.copy(customFactsRaw = txt)) }
                },
                label = { Text("Свои фразы (с новой строки)") },
                minLines = 2,
                maxLines = 4,
                colors = customFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ElementEditorSettings() {
    val activity = LocalActivity.current
    val custom by CustomizationPrefs.state(activity).collectAsState()
    var activeFieldTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioHeader("Свободное редактирование экрана")

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Позволяет двигать любые блоки и кнопки пальцем, менять их размер и полностью скрывать ненужные элементы.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f)
            )
            Spacer(Modifier.height(10.dp))
            LiquidGlassPrimaryButton(
                text = "Редактировать элементы на экране",
                modifier = Modifier.fillMaxWidth(),
                onClick = { requestOpenElementEditorLive.value = true }
            )
            if (custom.elementOverrides.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LiquidGlassButton(
                    text = "Вернуть все скрытые и сдвинутые элементы (${custom.elementOverrides.size})",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        CustomizationPrefs.update(activity) { it.copy(elementOverrides = emptyMap()) }
                    }
                )
            }
        }

        StudioHeader("Форма и макет урока (режим «Конструктор»)")

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            EnumPillGroup("Форма узла урока", CustomShapePreset.values().toList(), custom.lessonCustomLayout.shapePreset, { it.labelRu }) { p ->
                CustomizationPrefs.update(activity) {
                    it.copy(lessonCustomLayout = it.lessonCustomLayout.copy(shapePreset = p))
                }
            }

            if (custom.lessonCustomLayout.shapePreset == CustomShapePreset.ROUNDED_RECT) {
                SliderRow("Скругление формы", "${custom.lessonCustomLayout.cornerRadiusDp.roundToInt()} dp", custom.lessonCustomLayout.cornerRadiusDp, 2f..36f) { v ->
                    CustomizationPrefs.update(activity) {
                        it.copy(lessonCustomLayout = it.lessonCustomLayout.copy(cornerRadiusDp = v))
                    }
                }
            }

            if (custom.lessonCustomLayout.shapePreset == CustomShapePreset.DRAWN) {
                Spacer(Modifier.height(6.dp))
                Text("Нарисуй форму пальцем внутри рамки:", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.78f))
                Spacer(Modifier.height(6.dp))
                DrawShapePad(savedPolygon = custom.drawnPolygon) { poly ->
                    CustomizationPrefs.update(activity) {
                        it.copy(
                            drawnPolygon = poly,
                            lessonCustomLayout = it.lessonCustomLayout.copy(shapePreset = CustomShapePreset.DRAWN)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val previewShape = resolveCustomShape(custom.lessonCustomLayout.shapePreset, custom.lessonCustomLayout.cornerRadiusDp, custom.drawnPolygon)
            val l = custom.lessonCustomLayout
            val fontFamily = custom.fontPreset.toFontFamily()
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(136.dp)
                    .clip(previewShape)
                    .background(Color(0xFF0B0B0B))
                    .border(1.3.dp, Color.White, previewShape),
                contentAlignment = Alignment.Center
            ) {
                if (l.numberSlot.visible) {
                    Text(
                        text = "01",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = (10f * l.numberSlot.scale).sp),
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.graphicsLayer {
                            translationX = l.numberSlot.offsetX * 120f
                            translationY = l.numberSlot.offsetY * 120f
                        }
                    )
                }
                if (l.titleSlot.visible) {
                    Text(
                        text = "Алгебра",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = (12f * l.titleSlot.scale).sp),
                        color = Color.White,
                        modifier = Modifier.graphicsLayer {
                            translationX = l.titleSlot.offsetX * 120f
                            translationY = l.titleSlot.offsetY * 120f
                        }
                    )
                }
                if (l.roomSlot.visible) {
                    Text(
                        text = "каб. 304",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = fontFamily, fontSize = (10f * l.roomSlot.scale).sp),
                        color = Color.White.copy(alpha = 0.70f),
                        modifier = Modifier.graphicsLayer {
                            translationX = l.roomSlot.offsetX * 120f
                            translationY = l.roomSlot.offsetY * 120f
                        }
                    )
                }
                if (l.timeSlot.visible) {
                    Text(
                        text = "09:20",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = (9f * l.timeSlot.scale).sp),
                        color = Color.White.copy(alpha = 0.60f),
                        modifier = Modifier.graphicsLayer {
                            translationX = l.timeSlot.offsetX * 120f
                            translationY = l.timeSlot.offsetY * 120f
                        }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            ToggleRow("Линия перемены", l.showBreakLine) { v ->
                CustomizationPrefs.update(activity) { it.copy(lessonCustomLayout = it.lessonCustomLayout.copy(showBreakLine = v)) }
            }
            ToggleRow("Полоса прогресса дня", l.showDayProgress) { v ->
                CustomizationPrefs.update(activity) { it.copy(lessonCustomLayout = it.lessonCustomLayout.copy(showDayProgress = v)) }
            }
            ToggleRow("Соединительные линии", l.showConnectorLines) { v ->
                CustomizationPrefs.update(activity) { it.copy(lessonCustomLayout = it.lessonCustomLayout.copy(showConnectorLines = v)) }
            }
            ToggleRow("Бейдж оценки / ДЗ", l.showHomeworkBadge) { v ->
                CustomizationPrefs.update(activity) { it.copy(lessonCustomLayout = it.lessonCustomLayout.copy(showHomeworkBadge = v)) }
            }

            Spacer(Modifier.height(8.dp))
            val fieldNames = listOf("Название", "Кабинет", "Время", "Номер")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                fieldNames.forEachIndexed { idx, name ->
                    LiquidGlassPill(selected = activeFieldTab == idx, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp), onClick = { activeFieldTab = idx }) {
                        Text(name, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            val currentSlot: FieldSlotConfig = when (activeFieldTab) {
                0 -> l.titleSlot
                1 -> l.roomSlot
                2 -> l.timeSlot
                else -> l.numberSlot
            }
            fun updateSlot(transform: (FieldSlotConfig) -> FieldSlotConfig) {
                CustomizationPrefs.update(activity) { cur ->
                    val lay = cur.lessonCustomLayout
                    val updatedLay = when (activeFieldTab) {
                        0 -> lay.copy(titleSlot = transform(lay.titleSlot))
                        1 -> lay.copy(roomSlot = transform(lay.roomSlot))
                        2 -> lay.copy(timeSlot = transform(lay.timeSlot))
                        else -> lay.copy(numberSlot = transform(lay.numberSlot))
                    }
                    cur.copy(lessonCustomLayout = updatedLay)
                }
            }
            ToggleRow("Показывать «${fieldNames[activeFieldTab]}»", currentSlot.visible) { vis -> updateSlot { it.copy(visible = vis) } }
            SliderRow("Сдвиг X", String.format("%.2f", currentSlot.offsetX), currentSlot.offsetX, -0.45f..0.45f) { v -> updateSlot { it.copy(offsetX = v) } }
            SliderRow("Сдвиг Y", String.format("%.2f", currentSlot.offsetY), currentSlot.offsetY, -0.45f..0.45f) { v -> updateSlot { it.copy(offsetY = v) } }
            SliderRow("Размер шрифта", String.format("%.2f×", currentSlot.scale), currentSlot.scale, 0.7f..1.5f) { v -> updateSlot { it.copy(scale = v) } }
        }

        StudioHeader("Кнопки и панель навигации")

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            val b = custom.buttons
            SliderRow("Размер кнопок", String.format("%.2f×", b.scale), b.scale, 0.75f..1.35f) { v ->
                CustomizationPrefs.update(activity) { it.copy(buttons = it.buttons.copy(scale = v)) }
            }
            SliderRow("Скругление кнопок", "${b.cornerRadiusDp.roundToInt()} dp", b.cornerRadiusDp, 4f..32f) { v ->
                CustomizationPrefs.update(activity) { it.copy(buttons = it.buttons.copy(cornerRadiusDp = v)) }
            }
            SliderRow("Выход Liquid Glass за рамку", String.format("%.2f×", b.liquidGlassOverflow), b.liquidGlassOverflow, 0f..1.6f) { v ->
                CustomizationPrefs.update(activity) { it.copy(buttons = it.buttons.copy(liquidGlassOverflow = v)) }
            }
            ToggleRow("Кнопка выбора профиля сверху", b.showTopProfileBtn) { v ->
                CustomizationPrefs.update(activity) { it.copy(buttons = it.buttons.copy(showTopProfileBtn = v)) }
            }
            ToggleRow("Кнопка календаря сверху", b.showTopCalendarBtn) { v ->
                CustomizationPrefs.update(activity) { it.copy(buttons = it.buttons.copy(showTopCalendarBtn = v)) }
            }
            ToggleRow("Кнопка добавления события", b.showTopAddEventBtn) { v ->
                CustomizationPrefs.update(activity) { it.copy(buttons = it.buttons.copy(showTopAddEventBtn = v)) }
            }
            ToggleRow("Кнопка фильтра / сортировки", b.showTopFilterBtn) { v ->
                CustomizationPrefs.update(activity) { it.copy(buttons = it.buttons.copy(showTopFilterBtn = v)) }
            }
            ToggleRow("Стрелки недель в уроках", b.showWeekArrows) { v ->
                CustomizationPrefs.update(activity) { it.copy(buttons = it.buttons.copy(showWeekArrows = v)) }
            }
            ToggleRow("Кнопка «Сегодня»", b.showTodayBtn) { v ->
                CustomizationPrefs.update(activity) { it.copy(buttons = it.buttons.copy(showTodayBtn = v)) }
            }
            ToggleRow("Подписи в нижней панели", b.showBottomNavLabels) { v ->
                CustomizationPrefs.update(activity) { it.copy(buttons = it.buttons.copy(showBottomNavLabels = v)) }
            }
        }
    }
}

@Composable
fun EffectsTogglesSettings() {
    val activity = LocalActivity.current
    val custom by CustomizationPrefs.state(activity).collectAsState()
    val ef = custom.effects
    val chaos = LocalGravityChaos.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioHeader("Переключатели визуальных эффектов")

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            ToggleRow("Эффект Liquid Glass", ef.liquidGlassEnabled) { v ->
                CustomizationPrefs.update(activity) { it.copy(effects = it.effects.copy(liquidGlassEnabled = v)) }
            }
            ToggleRow("Анимации интерфейса", ef.animationsEnabled) { v ->
                CustomizationPrefs.update(activity) { it.copy(effects = it.effects.copy(animationsEnabled = v)) }
            }
            ToggleRow("Анимации открытия окон", ef.windowAnimationsEnabled) { v ->
                CustomizationPrefs.update(activity) { it.copy(effects = it.effects.copy(windowAnimationsEnabled = v)) }
            }
            ToggleRow("Гироскоп (3D-параллакс)", ef.gyroscopeEnabled) { v ->
                CustomizationPrefs.update(activity) { it.copy(effects = it.effects.copy(gyroscopeEnabled = v)) }
            }
            ToggleRow("Упругое перетягивание элементов", ef.rubberPhysicsEnabled) { v ->
                CustomizationPrefs.update(activity) { it.copy(effects = it.effects.copy(rubberPhysicsEnabled = v)) }
            }
            ToggleRow("Волна от нажатия в уроках", ef.waveRepulsionEnabled) { v ->
                CustomizationPrefs.update(activity) { it.copy(effects = it.effects.copy(waveRepulsionEnabled = v)) }
            }
            ToggleRow("Притягивание звёзд в оценках", ef.blackHoleStarsEnabled) { v ->
                CustomizationPrefs.update(activity) { it.copy(effects = it.effects.copy(blackHoleStarsEnabled = v)) }
            }
            ToggleRow("Нити созвездий в заданиях", ef.constellationThreadsEnabled) { v ->
                CustomizationPrefs.update(activity) { it.copy(effects = it.effects.copy(constellationThreadsEnabled = v)) }
            }
            val metrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current
            EnumPillGroup(
                "Профиль производительности (${metrics.tier.labelRu})",
                org.bxkr.octodiary.PerformanceProfile.values().toList(),
                custom.performanceProfile,
                { it.labelRu }
            ) { p ->
                CustomizationPrefs.update(activity) { it.copy(performanceProfile = p) }
            }
        }

        StudioHeader("Гравитационный хаос (тряска 5 сек)")

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            ToggleRow("Отцеплять кнопки при тряске 5 сек", custom.shakeChaosEnabled) { v ->
                CustomizationPrefs.update(activity) { it.copy(shakeChaosEnabled = v) }
            }
            Spacer(Modifier.height(8.dp))
            LiquidGlassButton(
                text = if (chaos.isChaosActive) "Собрать кнопки обратно" else "Запустить отцепление (тест)",
                modifier = Modifier.fillMaxWidth(),
                onClick = { if (chaos.isChaosActive) chaos.restoreAll() else chaos.triggerChaos() }
            )
        }

        StudioHeader("Обучение")

        LiquidGlassButton(
            text = "Запустить интерактивный гид",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            onClick = { showOnboardingGuideLive.value = true }
        )
    }
}

@Composable
fun WeatherSettings() {
    val activity = LocalActivity.current
    val custom by CustomizationPrefs.state(activity).collectAsState()
    val weather = custom.weather

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StudioHeader("Погода поверх экрана")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WeatherType.values().forEach { type ->
                LiquidGlassPill(
                    selected = weather.type == type,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                    onClick = {
                        CustomizationPrefs.update(activity) {
                            it.copy(weather = it.weather.copy(type = type))
                        }
                    }
                ) {
                    Text(type.labelRu, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            SliderRow("Количество частиц", "${weather.particleCount}", weather.particleCount.toFloat(), 8f..140f) { v ->
                CustomizationPrefs.update(activity) { it.copy(weather = it.weather.copy(particleCount = v.roundToInt())) }
            }
            SliderRow("Скорость", String.format("%.1f×", weather.speed), weather.speed, 0.3f..2.5f) { v ->
                CustomizationPrefs.update(activity) { it.copy(weather = it.weather.copy(speed = v)) }
            }
            SliderRow("Размер", String.format("%.1f×", weather.sizeScale), weather.sizeScale, 0.5f..2.2f) { v ->
                CustomizationPrefs.update(activity) { it.copy(weather = it.weather.copy(sizeScale = v)) }
            }
            SliderRow("Яркость", "${(weather.brightness * 100).roundToInt()}%", weather.brightness, 0.15f..1.0f) { v ->
                CustomizationPrefs.update(activity) { it.copy(weather = it.weather.copy(brightness = v)) }
            }
            SliderRow("Ветер", String.format("%.2f", weather.wind), weather.wind, -1.0f..1.0f) { v ->
                CustomizationPrefs.update(activity) { it.copy(weather = it.weather.copy(wind = v)) }
            }
            ToggleRow("Реакция на гироскоп", weather.reactToGyro) { checked ->
                CustomizationPrefs.update(activity) { it.copy(weather = it.weather.copy(reactToGyro = checked)) }
            }
        }
    }
}

@Composable
fun ConfigsSettings() {
    val activity = LocalActivity.current
    val clipboard = LocalClipboardManager.current
    val custom by CustomizationPrefs.state(activity).collectAsState()
    var savedConfigs by remember { mutableStateOf(CustomizationPrefs.loadNamedConfigs(activity)) }
    var newName by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioHeader("Готовые профили")

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CustomizationPrefs.builtInPresets().forEach { preset ->
                    LiquidGlassPill(
                        onClick = {
                            CustomizationPrefs.applyConfig(activity, preset.config)
                            Toast.makeText(activity, "Применён профиль «${preset.name}»", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text(preset.name, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        StudioHeader("Мои конфиги")

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Название нового конфига") },
                singleLine = true,
                colors = customFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LiquidGlassPrimaryButton(
                text = "Сохранить текущие настройки",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val title = newName.trim().ifBlank { "Мой конфиг" }
                    savedConfigs = CustomizationPrefs.saveNamedConfig(activity, title, custom)
                    newName = ""
                    Toast.makeText(activity, "Сохранено: $title", Toast.LENGTH_SHORT).show()
                }
            )
            if (savedConfigs.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                savedConfigs.forEach { cfg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(cfg.name, style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LiquidGlassPill(
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                onClick = {
                                    CustomizationPrefs.applyConfig(activity, cfg.config)
                                    Toast.makeText(activity, "Загружен «${cfg.name}»", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text("Применить", style = MaterialTheme.typography.labelSmall)
                            }
                            LiquidGlassPill(
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                onClick = {
                                    savedConfigs = CustomizationPrefs.deleteNamedConfig(activity, cfg.name)
                                }
                            ) {
                                Text("Удалить", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        StudioHeader("Экспорт и импорт JSON")

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            LiquidGlassButton(
                text = "Скопировать JSON-конфиг",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    clipboard.setText(AnnotatedString(CustomizationPrefs.exportToJson(custom)))
                    Toast.makeText(activity, "JSON скопирован в буфер", Toast.LENGTH_SHORT).show()
                }
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = importText,
                onValueChange = { importText = it },
                label = { Text("Вставьте JSON для импорта") },
                minLines = 2,
                maxLines = 4,
                colors = customFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LiquidGlassButton(
                text = "Импортировать JSON",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val parsed = CustomizationPrefs.importFromJson(importText)
                    if (parsed != null) {
                        CustomizationPrefs.applyConfig(activity, parsed)
                        importText = ""
                        Toast.makeText(activity, "Конфиг импортирован", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(activity, "Некорректный JSON", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }
}

@Composable
fun NetworkAndSyncSettings() {
    val activity = LocalActivity.current
    val custom by CustomizationPrefs.state(activity).collectAsState()
    val net = custom.network

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioHeader("Фоновая синхронизация и офлайн-кэш")

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            ToggleRow("Проверять оценки и ДЗ в фоне", net.bgSyncEnabled) { v ->
                CustomizationPrefs.update(activity) { it.copy(network = it.network.copy(bgSyncEnabled = v)) }
                activity.registerNotifier()
            }
            Spacer(Modifier.height(6.dp))
            Text("Интервал проверки (мин)", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.72f))
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(15, 30, 60, 120).forEach { mins ->
                    LiquidGlassPill(
                        selected = net.bgSyncIntervalMinutes == mins,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                        onClick = {
                            CustomizationPrefs.update(activity) { it.copy(network = it.network.copy(bgSyncIntervalMinutes = mins)) }
                            activity.registerNotifier()
                        }
                    ) {
                        Text("$mins мин", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Минимальный интервал Android WorkManager — 15 минут. При сбое сети приложение автоматически открывает сохранённый офлайн-кэш.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f)
            )
        }

        StudioHeader("Сеть, VPN и прокси")

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            EnumPillGroup("Режим маршрутизации", NetworkRouteMode.values().toList(), net.routeMode, { it.labelRu }) { mode ->
                CustomizationPrefs.update(activity) {
                    val next = it.network.copy(routeMode = mode)
                    NetworkService.applyNetworkConfig(next)
                    it.copy(network = next)
                }
            }
            Text(
                text = "«Совместимость с VPN» отключает HTTP/2 и использует IPv4-приоритет, помогая при зависаниях через VPN или блокировках.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f)
            )
            if (net.routeMode == NetworkRouteMode.CUSTOM_PROXY) {
                Spacer(Modifier.height(8.dp))
                var hostDraft by remember { mutableStateOf(net.proxyHost) }
                var portDraft by remember { mutableStateOf(net.proxyPort.toString()) }
                LaunchedEffect(net) {
                    kotlinx.coroutines.delay(400L)
                    NetworkService.applyNetworkConfig(net)
                }
                OutlinedTextField(
                    value = hostDraft,
                    onValueChange = { h ->
                        hostDraft = h
                        val next = net.copy(proxyHost = h)
                        CustomizationPrefs.update(activity) { it.copy(network = next) }
                    },
                    label = { Text("Хост прокси (например 127.0.0.1)") },
                    singleLine = true,
                    colors = customFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = portDraft,
                    onValueChange = { p ->
                        portDraft = p
                        val parsedPort = p.toIntOrNull()
                        if (parsedPort != null && parsedPort in 1..65535) {
                            val next = net.copy(proxyPort = parsedPort)
                            CustomizationPrefs.update(activity) { it.copy(network = next) }
                        }
                    },
                    label = { Text("Порт прокси") },
                    singleLine = true,
                    colors = customFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                ToggleRow("Использовать SOCKS5 вместо HTTP", net.proxyIsSocks) { s ->
                    val next = net.copy(proxyIsSocks = s)
                    CustomizationPrefs.update(activity) { it.copy(network = next) }
                }
            }
        }

        val adaptive = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current
        if (!adaptive.isWatch && !org.bxkr.octodiary.BuildConfig.IS_WATCH_BUILD) {
            StudioHeader("Смарт-часы Wear OS (вход в 1 клик)")

            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                var watchIp by remember { mutableStateOf("") }
                var watchPin by remember { mutableStateOf("") }
                var watchBusy by remember { mutableStateOf(false) }
                var watchStatus by remember { mutableStateOf("Откройте «Вход по Wi-Fi» на часах, затем нажмите поиск.") }

                Text(
                    text = watchStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
                Spacer(Modifier.height(8.dp))
                LiquidGlassButton(
                    text = if (watchBusy) "Поиск в сети Wi-Fi..." else "Найти часы в Wi-Fi",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (watchBusy) return@LiquidGlassButton
                        watchBusy = true
                        watchStatus = "Сканирование локальной сети (порт 8788)..."
                        scope.launch {
                            val found = org.bxkr.octodiary.watch.WatchCompanionClient.discoverWatchIpOnLan()
                            watchBusy = false
                            if (found != null) {
                                watchIp = found
                                watchStatus = "Часы найдены: $found. Введите 4-значный PIN с экрана часов."
                            } else {
                                watchStatus = "Часы не найдены автоматически. Проверьте, что «Вход по Wi-Fi» открыт на часах, или введите IP вручную."
                            }
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = watchIp,
                    onValueChange = { watchIp = it },
                    label = { Text("IP-адрес часов (например 192.168.0.74)") },
                    singleLine = true,
                    colors = customFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = watchPin,
                    onValueChange = { watchPin = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text("4-значный PIN с экрана часов") },
                    singleLine = true,
                    colors = customFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LiquidGlassButton(
                    text = "Передать аккаунт на часы",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (watchBusy) return@LiquidGlassButton
                        val activeToken = org.bxkr.octodiary.DataService.token.ifBlank {
                            org.bxkr.octodiary.security.SecureTokenStore.getSecret(
                                activity,
                                org.bxkr.octodiary.security.SecureTokenStore.KEY_ACCESS_TOKEN
                            ).orEmpty()
                        }
                        val activeDiary = if (org.bxkr.octodiary.DataService.hasProfile) {
                            org.bxkr.octodiary.DataService.subsystem
                        } else {
                            org.bxkr.octodiary.Diary.MySchool
                        }
                        watchBusy = true
                        watchStatus = "Передача сессии на часы..."
                        scope.launch {
                            val res = org.bxkr.octodiary.watch.WatchCompanionClient.pushAccountToWatch(
                                host = watchIp,
                                pin = watchPin,
                                diary = activeDiary,
                                token = activeToken
                            )
                            watchBusy = false
                            res.onSuccess { msg ->
                                watchStatus = msg
                                Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                            }.onFailure { err ->
                                watchStatus = err.message ?: "Ошибка передачи входа"
                                Toast.makeText(activity, watchStatus, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun customFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Color.White,
    unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
    focusedLabelColor = Color.White,
    unfocusedLabelColor = Color.White.copy(alpha = 0.6f)
)

@Composable
private fun DrawShapePad(
    savedPolygon: List<NormalizedPoint>,
    onSavePolygon: (List<NormalizedPoint>) -> Unit,
) {
    val activeStroke = remember { mutableStateListOf<NormalizedPoint>() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
                .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        activeStroke.clear()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        activeStroke.add(NormalizedPoint((down.position.x / w).coerceIn(0f, 1f), (down.position.y / h).coerceIn(0f, 1f)))
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                            if (ch == null || !ch.pressed) break
                            activeStroke.add(NormalizedPoint((ch.position.x / w).coerceIn(0f, 1f), (ch.position.y / h).coerceIn(0f, 1f)))
                            ch.consume()
                        }
                        val normalized = normalizeDrawnPolygon(activeStroke.toList())
                        if (normalized.size >= 3) {
                            onSavePolygon(normalized)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val poly = if (activeStroke.size >= 3) activeStroke.toList() else savedPolygon
                if (poly.size >= 3) {
                    val path = Path().apply {
                        poly.forEachIndexed { idx, p ->
                            val x = p.x * size.width
                            val y = p.y * size.height
                            if (idx == 0) moveTo(x, y) else lineTo(x, y)
                        }
                        close()
                    }
                    drawPath(path, color = Color.White.copy(alpha = 0.14f))
                    drawPath(path, color = Color.White, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            LiquidGlassPill(
                onClick = {
                    activeStroke.clear()
                    onSavePolygon(emptyList())
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text("Очистить форму", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun StudioHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = Color.White.copy(alpha = 0.88f),
        modifier = Modifier.padding(start = 18.dp, top = 6.dp)
    )
}

@Composable
private fun <T> EnumPillGroup(
    title: String,
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.72f)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { item ->
                LiquidGlassPill(
                    selected = item == selected,
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                    onClick = { onSelect(item) }
                ) {
                    Text(labelOf(item), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.82f))
            Text(valueText, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = Color.White)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            valueRange = range,
            onValueChange = onChange,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
            )
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = Color.White,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color.Black,
                uncheckedBorderColor = Color.White.copy(alpha = 0.4f)
            )
        )
    }
}
