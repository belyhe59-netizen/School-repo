package org.bxkr.octodiary.screens.navsections.daybook

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.audio.rememberSoundPlayer
import org.bxkr.octodiary.formatToDay
import java.util.Calendar
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun CalendarRow(
    selectedDate: Date,
    weekStartsAlwaysMonday: Boolean,
    onDaySelect: (Date) -> Unit,
    modifier: Modifier = Modifier,
) {
    val soundPlayer = rememberSoundPlayer()
    val weekDays = remember(selectedDate.formatToDay(), weekStartsAlwaysMonday) {
        computeWeekDays(selectedDate, weekStartsAlwaysMonday)
    }
    val selectedKey = selectedDate.formatToDay()
    val selectedIndex = remember(weekDays, selectedKey) {
        weekDays.indexOfFirst { it.formatToDay() == selectedKey }.coerceIn(0, 6)
    }

    var cellWidthPx by remember { mutableIntStateOf(0) }
    var cellSize by remember { mutableStateOf(IntSize.Zero) }
    var targetX by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(selectedIndex, cellWidthPx) {
        if (cellWidthPx > 0) {
            targetX = selectedIndex * cellWidthPx.toFloat()
        }
    }

    val animatedX by animateFloatAsState(
        targetValue = targetX,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "calendar_pos"
    )

    Box(modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
        val density = LocalDensity.current
        val indicatorShape = RoundedCornerShape(14.dp)
        if (cellSize.width > 0 && cellSize.height > 0) {
            Box(
                Modifier
                    .offset { IntOffset(animatedX.roundToInt(), 0) }
                    .size(with(density) { cellSize.toSize().toDpSize() })
                    .clip(indicatorShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.White.copy(alpha = 0.06f)
                            )
                        )
                    )
                    .border(
                        0.75.dp,
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.36f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        indicatorShape,
                    )
            )
        }
        Row(Modifier.fillMaxWidth()) {
            weekDays.forEachIndexed { idx, dayDate ->
                val cal = remember(dayDate) {
                    Calendar.getInstance().apply { time = dayDate }
                }
                val isSelected = idx == selectedIndex
                CalendarCell(
                    date = cal,
                    selected = isSelected,
                    modifier = Modifier
                        .weight(1f)
                        .clip(indicatorShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            soundPlayer.play(CosmicSound.WaterDrop)
                            onDaySelect(dayDate)
                        }
                        .onSizeChanged { sz ->
                            if (sz.width > 0) {
                                cellWidthPx = sz.width
                                cellSize = sz
                            }
                        }
                )
            }
        }
    }
}
