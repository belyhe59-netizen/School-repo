package org.bxkr.octodiary.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.MutableLiveData
import org.bxkr.octodiary.NavSection
import org.bxkr.octodiary.navControllerLive
import org.bxkr.octodiary.ui.cosmic.LiquidGlassButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPrimaryButton

const val PREF_ONBOARDING_DONE = "onboarding_guide_v6_done"
val showOnboardingGuideLive = MutableLiveData(false)

fun shouldShowOnboardingGuide(
    isLoggedIn: Boolean,
    isLoaded: Boolean,
    alreadyCompleted: Boolean,
): Boolean = isLoggedIn && isLoaded && !alreadyCompleted

object TourRegistry {
    val targets = mutableStateMapOf<String, Rect>()
}

fun Modifier.tourTarget(id: String): Modifier = composed {
    this.onGloballyPositioned { coords ->
        val b = coords.boundsInRoot()
        if (b.width > 1f && b.height > 1f) {
            TourRegistry.targets[id] = b
        }
    }
}

private data class TourStep(
    val targetId: String,
    val route: String?,
    val title: String,
    val description: String,
)

private val tourSteps = listOf(
    TourStep(
        targetId = "bottom_nav",
        route = NavSection.Daybook.route,
        title = "Нижняя панель навигации",
        description = "Зажми и води палец по панели — стеклянная линза переключает разделы: Уроки, Задания, Главная, Оценки и Профиль."
    ),
    TourStep(
        targetId = "calendar_bar",
        route = NavSection.Daybook.route,
        title = "Календарь и каникулы",
        description = "Выходные и каникулы подсвечены красным. Проводи пальцем по дням недели или свайпай расписание через границы недель."
    ),
    TourStep(
        targetId = "top_add_event",
        route = NavSection.Daybook.route,
        title = "Кнопка «+» — личное событие",
        description = "Нажми сюда, чтобы добавить собственное событие, кружок или напоминание прямо в расписание."
    ),
    TourStep(
        targetId = "top_calendar",
        route = NavSection.Daybook.route,
        title = "Быстрый переход к дате",
        description = "Открывает календарь месяца для быстрого перехода к любому дню учебного года."
    ),
    TourStep(
        targetId = "hw_section",
        route = NavSection.Homeworks.route,
        title = "Домашние задания",
        description = "Звёзды можно оттягивать пальцем, а при ведении по фону появляются линии созвездий. В настройках доступен и обычный список."
    ),
    TourStep(
        targetId = "dash_section",
        route = NavSection.Dashboard.route,
        title = "Главная сводка",
        description = "Часы, статус учебного дня, количество уроков, активные задания, средний балл и последние оценки на одном экране."
    ),
    TourStep(
        targetId = "marks_section",
        route = NavSection.Marks.route,
        title = "3D Солнечная система оценок",
        description = "Вращай 3D-камеру одним пальцем, приближай до 10x двумя пальцами, удерживай фон для притягивания звёзд или выбери планету для 3D-обзора."
    ),
    TourStep(
        targetId = "profile_section",
        route = NavSection.Profile.route,
        title = "Профиль, Настройки и Конструктор",
        description = "Открой Настройки (шестерёнка в Профиле): там можно менять виды экранов, перемещать и скрывать любые элементы, включать погоду и сохранять конфиги."
    ),
)

@Composable
fun OnboardingGuideOverlay(
    onFinish: () -> Unit,
) {
    var stepIndex by remember { mutableIntStateOf(0) }
    val step = tourSteps[stepIndex]

    LaunchedEffect(step.route) {
        val route = step.route
        if (route != null) {
            runCatching {
                navControllerLive.value?.navigate(route) {
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    BackHandler(enabled = true) {
        if (stepIndex > 0) stepIndex-- else onFinish()
    }

    val rawRect = TourRegistry.targets[step.targetId]
    val density = androidx.compose.ui.platform.LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        val maxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val maxHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val fallbackRect = Rect(
            left = maxWidthPx * 0.12f,
            top = maxHeightPx * 0.28f,
            right = maxWidthPx * 0.88f,
            bottom = maxHeightPx * 0.42f
        )
        val animatedRect by animateRectAsState(
            targetValue = (rawRect ?: fallbackRect).inflate(14f),
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
            label = "spotlight_rect"
        )
        val pulseTransition = rememberInfiniteTransition(label = "spotlight_pulse")
        val pulse by pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "spotlight_pulse_val"
        )
        // Darkened backdrop with live cut-out spotlight hole
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fullPath = Path().apply {
                addRect(Rect(0f, 0f, size.width, size.height))
            }
            val holePath = Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = animatedRect,
                        cornerRadius = CornerRadius(28f, 28f)
                    )
                )
            }
            val overlayPath = Path.combine(PathOperation.Difference, fullPath, holePath)
            drawPath(overlayPath, color = Color.Black.copy(alpha = 0.80f))

            // Glowing white spotlight ring
            drawRoundRect(
                color = Color.White.copy(alpha = 0.65f + 0.35f * pulse),
                topLeft = animatedRect.topLeft,
                size = animatedRect.size,
                cornerRadius = CornerRadius(28f, 28f),
                style = Stroke(width = 2.5f + 1.5f * pulse)
            )
        }

        val isWatch = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current.isWatch
        // Top skip & counter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(
                    horizontal = if (isWatch) 26.dp else 20.dp,
                    vertical = if (isWatch) 8.dp else 14.dp
                ),
            horizontalArrangement = if (isWatch) Arrangement.Center else Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isWatch) {
                Text(
                    text = "Гид · ${stepIndex + 1} / ${tourSteps.size}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
            LiquidGlassPill(
                onClick = onFinish,
                contentPadding = if (isWatch) PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                else PaddingValues(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    if (isWatch) "Пропустить (${stepIndex + 1}/${tourSteps.size})" else "Пропустить",
                    style = if (isWatch) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
                )
            }
        }

        // Position tooltip card opposite the highlighted rect so it never covers the target
        val placeAtTop = !isWatch && animatedRect.center.y > maxHeightPx * 0.5f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(
                    horizontal = if (isWatch) 14.dp else 18.dp,
                    vertical = if (isWatch) 36.dp else 68.dp
                ),
            contentAlignment = if (isWatch) Alignment.Center else if (placeAtTop) Alignment.TopCenter else Alignment.BottomCenter
        ) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(if (isWatch) 18.dp else 22.dp),
                contentPadding = PaddingValues(if (isWatch) 10.dp else 18.dp)
            ) {
                Column(
                    modifier = if (isWatch) Modifier.verticalScroll(rememberScrollState()) else Modifier,
                    verticalArrangement = Arrangement.spacedBy(if (isWatch) 6.dp else 10.dp)
                ) {
                    Text(
                        text = step.title,
                        style = if (isWatch) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = step.description,
                        style = if (isWatch) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                    Spacer(Modifier.height(if (isWatch) 2.dp else 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (isWatch) 6.dp else 10.dp)
                    ) {
                        if (stepIndex > 0) {
                            LiquidGlassButton(
                                text = "Назад",
                                modifier = Modifier.weight(1f),
                                onClick = { stepIndex-- }
                            )
                        }
                        val isLast = stepIndex == tourSteps.lastIndex
                        LiquidGlassPrimaryButton(
                            text = if (isLast) "Готово" else "Далее",
                            modifier = Modifier.weight(if (stepIndex == 0) 1f else 1.3f),
                            onClick = {
                                if (isLast) onFinish() else stepIndex++
                            }
                        )
                    }
                }
            }
        }
    }
}
