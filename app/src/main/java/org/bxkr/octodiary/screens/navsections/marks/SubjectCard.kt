package org.bxkr.octodiary.screens.navsections.marks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.bxkr.octodiary.CloverShape
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.R
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.components.MarkComp
import org.bxkr.octodiary.components.MarkConfig
import org.bxkr.octodiary.components.MarkDynamicsSparkline
import org.bxkr.octodiary.components.settings.CommonPrefs
import org.bxkr.octodiary.domain.GradeRadarEngine
import org.bxkr.octodiary.get
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.modalBottomSheetContentLive
import org.bxkr.octodiary.modalBottomSheetStateLive
import org.bxkr.octodiary.models.events.Mark
import org.bxkr.octodiary.models.marklistsubject.Period
import org.bxkr.octodiary.pxToDp
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassIconButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import kotlin.math.roundToInt

enum class DragValue { Start, Center, End }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SubjectCard(
    period: Period,
    subjectId: Long,
    subjectName: String,
    showRating: Boolean,
    markConfig: MarkConfig,
    showHint: Boolean = false,
    showHintOnce: Boolean = false,
) {
    val density = LocalDensity.current
    val draggableAnchors = remember(density) {
        with(density) {
            DraggableAnchors {
                DragValue.Start at 56.dp.toPx()
                DragValue.Center at 0f
                DragValue.End at -56.dp.toPx()
            }
        }
    }
    var blockShowingSheet by remember { mutableStateOf(showHintOnce) }
    val anchoredDraggableState = remember(period, subjectId, showHint) {
        AnchoredDraggableState(
            initialValue = DragValue.Center,
            anchors = draggableAnchors,
            positionalThreshold = { distance -> distance * .5f },
            velocityThreshold = { with(density) { 56.dp.toPx() } },
            animationSpec = tween(if (showHint) 800 else 500),
            confirmValueChange = {
                if ((it == DragValue.Start || it == DragValue.End) && !showHint && !blockShowingSheet) {
                    modalBottomSheetContentLive.value =
                        { MarkCalculator(period, subjectId, subjectName, markConfig) }
                    modalBottomSheetStateLive.postValue(true)
                }
                if (blockShowingSheet) blockShowingSheet = false
                false
            }
        )
    }
    if (showHint) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(800)
                anchoredDraggableState.animateTo(DragValue.End)
                delay(1600)
                anchoredDraggableState.animateTo(DragValue.Center)
            }
        }
    }
    if (showHintOnce) {
        LaunchedEffect(Unit) {
            delay(2000)
            anchoredDraggableState.animateTo(DragValue.End)
            delay(500)
            anchoredDraggableState.animateTo(DragValue.Center)
        }
    }
    val isGlow = subjectId == scrollToSubjectIdLive.value
    var size by remember { mutableStateOf(IntSize(0, 0)) }
    AnimatedContent(targetState = isGlow, label = "glow_anim") { isGlowA ->
        Box {
            Row(
                Modifier
                    .padding(4.dp)
                    .size(size.width.pxToDp(), size.height.pxToDp())
                    .fillMaxWidth()
                    .padding(8.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.Calculate,
                    stringResource(R.string.mark_calculator),
                    Modifier.padding(horizontal = 16.dp),
                    MaterialTheme.colorScheme.outline
                )
                Icon(
                    Icons.Rounded.Calculate,
                    stringResource(R.string.mark_calculator),
                    Modifier.padding(horizontal = 16.dp),
                    MaterialTheme.colorScheme.outline
                )
            }
            LiquidGlassCard(
                modifier = Modifier
                    .padding(vertical = 3.dp, horizontal = 2.dp)
                    .offset {
                        IntOffset(
                            x = anchoredDraggableState
                                .requireOffset()
                                .roundToInt(),
                            y = 0
                        )
                    }
                    .onGloballyPositioned { size = it.size }
                    .anchoredDraggable(anchoredDraggableState, Orientation.Horizontal)
                    .fillMaxWidth()
                    .then(
                        if (isGlowA) {
                            Modifier.border(
                                1.5.dp,
                                Brush.linearGradient(
                                    0f to LocalAmoledGlow.current.primaryGlow,
                                    1f to LocalAmoledGlow.current.tertiaryGlow
                                ),
                                RoundedCornerShape(20.dp)
                            )
                        } else Modifier
                    ),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                CardContent(period, subjectId, subjectName, showRating, markConfig)
            }
        }
    }
}

@Composable
private fun CardContent(
    period: Period,
    subjectId: Long,
    subjectName: String,
    showRating: Boolean,
    markConfig: MarkConfig,
) {
    val glow = LocalAmoledGlow.current
    val custom = LocalAppCustomization.current
    val metrics = LocalAdaptiveMetrics.current
    val avgNumeric = remember(period.value) { period.value.replace(',', '.').toDoubleOrNull() }
    val isAtRisk = avgNumeric != null && avgNumeric < custom.gpaFourThreshold
    val dynamics = remember(period.marks) {
        GradeRadarEngine.computeMarkDynamics(period.marks)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                subjectName,
                Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isAtRisk) Color(0xFF2B1010) else Color.White)
                        .border(
                            1.dp,
                            if (isAtRisk) Color(0xFFE55353) else Color.White,
                            RoundedCornerShape(50)
                        )
                        .clickable {
                            modalBottomSheetContentLive.value =
                                { MarkCalculator(period, subjectId, subjectName, markConfig) }
                            modalBottomSheetStateLive.postValue(true)
                        }
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (period.dynamic == "UP") Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                        contentDescription = period.dynamic,
                        tint = if (isAtRisk) Color(0xFFE55353) else Color.Black,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = period.value,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = if (isAtRisk) Color(0xFFE55353) else Color.Black
                    )
                }
                if (period.fixedValue != null) {
                    val isLowFixed = period.fixedValue.trim() == "2" || period.fixedValue.trim() == "1"
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isLowFixed) Color(0xFF2B1010) else Color(0xFF141414))
                            .border(
                                1.dp,
                                if (isLowFixed) Color(0xFFE55353) else Color.White.copy(alpha = 0.65f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Done,
                            contentDescription = stringResource(R.string.final_mark),
                            tint = if (isLowFixed) Color(0xFFE55353) else Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            period.fixedValue,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.Bold,
                            color = if (isLowFixed) Color(0xFFE55353) else Color.White
                        )
                    }
                }
                if ((LocalContext.current.mainPrefs.get<Boolean>(CommonPrefs.subjectRating.prefKey) != false) && showRating) {
                    DataService.subjectRanking.firstOrNull { it.subjectId == subjectId }?.let { rankItem ->
                        LiquidGlassIconButton(
                            size = 28.dp,
                            accentGlow = glow.secondaryGlow,
                            sound = CosmicSound.CosmicChime,
                            onClick = {
                                modalBottomSheetStateLive.postValue(true)
                                modalBottomSheetContentLive.postValue {
                                    SubjectRatingBottomSheet(subjectId, subjectName)
                                }
                            }
                        ) {
                            Text(
                                text = "#${rankItem.rank.rankPlace}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
        LazyRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            items(period.marks) {
                MarkComp(
                    Mark.fromMarkListSubject(it),
                    subjectId = subjectId,
                    markConfig = markConfig
                )
            }
        }
        if (dynamics.size >= 2 && !metrics.isWatch) {
            MarkDynamicsSparkline(
                points = dynamics,
                targetThreshold = custom.gpaFiveThreshold,
                chartHeight = 28.dp,
                compact = true,
                title = "Динамика"
            )
        }
    }
}

@Composable
fun AverageChip(value: String, dynamic: String, showArrow: Boolean = true, onClick: () -> Unit) {
    val numVal = value.replace(',', '.').toDoubleOrNull()
    val custom = LocalAppCustomization.current
    val isRisk = numVal != null && numVal < custom.gpaFourThreshold
    Row(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(50))
            .background(if (isRisk) Color(0xFF2B1010) else Color.White)
            .border(1.dp, if (isRisk) Color(0xFFE55353) else Color.White, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showArrow) {
            Icon(
                imageVector = if (dynamic == "UP") Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                contentDescription = dynamic,
                tint = if (isRisk) Color(0xFFE55353) else Color.Black,
                modifier = Modifier.size(18.dp)
            )
        }
        AnimatedContent(value, label = "average_anim") { newValue ->
            Text(
                text = newValue,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold
                ),
                color = if (isRisk) Color(0xFFE55353) else Color.Black
            )
        }
    }
}

@Composable
fun FinalChip(fixedValue: String) {
    val isLow = fixedValue.trim() == "2" || fixedValue.trim() == "1"
    Row(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(50))
            .background(if (isLow) Color(0xFF2B1010) else Color(0xFF121212))
            .border(
                1.dp,
                if (isLow) Color(0xFFE55353) else Color.White.copy(alpha = 0.65f),
                RoundedCornerShape(50)
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Done,
            contentDescription = stringResource(id = R.string.final_mark),
            tint = if (isLow) Color(0xFFE55353) else Color.White,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(4.dp))
        AnimatedContent(fixedValue, label = "fixed_anim") { newValue ->
            Text(
                text = newValue,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold
                ),
                color = if (isLow) Color(0xFFE55353) else Color.White
            )
        }
    }
}
