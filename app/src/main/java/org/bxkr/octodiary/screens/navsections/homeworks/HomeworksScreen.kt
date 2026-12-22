package org.bxkr.octodiary.screens.navsections.homeworks

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.MutableLiveData
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import org.bxkr.octodiary.watch.watchRotaryLazyScroll
import org.bxkr.octodiary.CustomizationPrefs
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.FeaturePrefs
import org.bxkr.octodiary.HomeworksViewMode
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.R
import org.bxkr.octodiary.resolveCustomShape
import org.bxkr.octodiary.toFontFamily
import org.bxkr.octodiary.ui.cosmic.chaosDetachable
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.audio.rememberSoundPlayer
import org.bxkr.octodiary.components.WebViewDialog
import org.bxkr.octodiary.contentDependentActionIconLive
import org.bxkr.octodiary.contentDependentActionLive
import org.bxkr.octodiary.formatToDay
import org.bxkr.octodiary.formatToLongHumanDay
import org.bxkr.octodiary.formatToWeekday
import org.bxkr.octodiary.fullName
import org.bxkr.octodiary.getDemoProperty
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.models.homeworks2.Homework
import org.bxkr.octodiary.models.lesson2.LessonResponse
import org.bxkr.octodiary.openUri
import org.bxkr.octodiary.parseFromDay
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.parseLongDateOrNull
import org.bxkr.octodiary.ui.cosmic.ConstellationTouchCanvas
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassDivider
import org.bxkr.octodiary.ui.cosmic.LiquidGlassIconButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.ui.cosmic.LocalGyroTilt
import org.bxkr.octodiary.ui.cosmic.OrganicAppear
import org.bxkr.octodiary.ui.cosmic.RubberMass
import org.bxkr.octodiary.ui.cosmic.computeRubberPull
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import org.bxkr.octodiary.webViewDialogLive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

val enabledSubjectsLive = MutableLiveData<List<Long>>(emptyList())
private val disabledSubjectsLive = MutableLiveData<Set<Long>>(emptySet())

private enum class HwStatusFilter {
    ALL, ACTIVE, DONE
}

@Composable
fun HomeworksScreen() {
    val soundPlayer = rememberSoundPlayer()
    val glow = LocalAmoledGlow.current

    LaunchedEffect(DataService.homeworks) {
        val allIds = DataService.homeworks.map { it.subjectId }.distinct()
        val syncEnabled = { disabled: Set<Long> ->
            disabledSubjectsLive.postValue(disabled)
            enabledSubjectsLive.postValue(allIds.filter { it !in disabled })
        }
        val enable = { enabled: Boolean, id: Long ->
            val currentDisabled = disabledSubjectsLive.value.orEmpty()
            val nextDisabled = if (enabled) currentDisabled - id else currentDisabled + id
            syncEnabled(nextDisabled)
        }
        syncEnabled(disabledSubjectsLive.value.orEmpty().intersect(allIds.toSet()))
        contentDependentActionIconLive.postValue(Icons.Rounded.FilterAlt)
        contentDependentActionLive.postValue {
            val disabledSubjects by disabledSubjectsLive.observeAsState(emptySet())
            DataService.homeworks.map { it.subjectId to it.subjectName.orEmpty() }.toSet().forEach { (id, name) ->
                val checked = id !in disabledSubjects
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked, { isChecked ->
                                enable(isChecked, id)
                            })
                            Text(
                                name.ifBlank { "Предмет" },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    },
                    onClick = { enable(!checked, id) }
                )
            }
        }
    }

    val disabledSubjects by disabledSubjectsLive.observeAsState(emptySet())
    var statusFilter by remember { mutableStateOf(HwStatusFilter.ALL) }
    var constellationSeed by remember { mutableIntStateOf(1) }
    var selectedHomework by remember { mutableStateOf<Homework?>(null) }

    val dataVersion = DataService.dataVersion.intValue
    val visibleHomeworks = remember(DataService.homeworks, disabledSubjects, statusFilter, dataVersion) {
        DataService.homeworks
            .filter { it.subjectId !in disabledSubjects }
            .filter {
                when (statusFilter) {
                    HwStatusFilter.ALL -> true
                    HwStatusFilter.ACTIVE -> !it.isDone
                    HwStatusFilter.DONE -> it.isDone
                }
            }
            .sortedBy { it.date.orEmpty().parseFromDayOrNull()?.time ?: Long.MAX_VALUE }
    }

    val dayGroups = remember(visibleHomeworks) {
        visibleHomeworks.groupBy { it.date.orEmpty() }.toList()
    }
    var selectedDayIndex by remember(dayGroups.size, statusFilter) { mutableIntStateOf(0) }
    val safeDayIndex = selectedDayIndex.coerceIn(0, (dayGroups.size - 1).coerceAtLeast(0))

    val horizonProgress by animateFloatAsState(
        targetValue = if (selectedHomework != null) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "horizon_push"
    )

    val context = LocalContext.current
    val custom = LocalAppCustomization.current
    val hwViewMode = custom.homeworksViewMode
    val watchMetrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = if (watchMetrics.isWatch) watchMetrics.roundTopPadding + 2.dp else 0.dp,
                bottom = if (watchMetrics.isWatch) watchMetrics.roundBottomPadding else 0.dp
            )
    ) {
        // Compact status + date-sector controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(
                    horizontal = if (watchMetrics.isWatch) 14.dp else 12.dp,
                    vertical = if (watchMetrics.isWatch) 3.dp else 6.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(if (watchMetrics.isWatch) 5.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val pillPad = if (watchMetrics.isWatch) PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            else PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            val pillStyle = if (watchMetrics.isWatch) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
            LiquidGlassPill(
                selected = statusFilter == HwStatusFilter.ALL,
                sound = CosmicSound.SoftTap,
                contentPadding = pillPad,
                onClick = { statusFilter = HwStatusFilter.ALL }
            ) {
                Text("${stringResource(R.string.filter_all)} (${DataService.homeworks.size})", style = pillStyle)
            }
            LiquidGlassPill(
                selected = statusFilter == HwStatusFilter.ACTIVE,
                sound = CosmicSound.SoftTap,
                contentPadding = pillPad,
                onClick = { statusFilter = HwStatusFilter.ACTIVE }
            ) {
                val activeCount = DataService.homeworks.count { !it.isDone }
                Text("${stringResource(R.string.hw_status_active)} ($activeCount)", style = pillStyle)
            }
            LiquidGlassPill(
                selected = statusFilter == HwStatusFilter.DONE,
                sound = CosmicSound.SoftTap,
                contentPadding = pillPad,
                onClick = { statusFilter = HwStatusFilter.DONE }
            ) {
                val doneCount = DataService.homeworks.count { it.isDone }
                Text("${stringResource(R.string.hw_status_done)} ($doneCount)", style = pillStyle)
            }
            if (!watchMetrics.isWatch) {
                val clipboardManager = LocalClipboardManager.current
                LiquidGlassPill(
                    selected = false,
                    sound = CosmicSound.SoftTap,
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                    onClick = {
                        val text = org.bxkr.octodiary.domain.formatActiveHomeworksPlainText(visibleHomeworks)
                        clipboardManager.setText(AnnotatedString(text))
                        Toast.makeText(context, "Домашние задания скопированы", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Копировать ДЗ", style = MaterialTheme.typography.labelMedium)
                }
            }
            LiquidGlassIconButton(
                size = if (watchMetrics.isWatch) 26.dp else 34.dp,
                sound = CosmicSound.CosmicChime,
                onClick = { constellationSeed++ }
            ) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.shuffle_constellation),
                    modifier = Modifier.size(if (watchMetrics.isWatch) 13.dp else 17.dp)
                )
            }
        }

        if (dayGroups.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassCard {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        KineticLetterText(
                            text = stringResource(R.string.hw_constellation_empty),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            triggerKey = statusFilter
                        )
                        if (disabledSubjects.isNotEmpty() || statusFilter != HwStatusFilter.ALL) {
                            Spacer(Modifier.height(10.dp))
                            LiquidGlassPill(
                                selected = true,
                                onClick = {
                                    statusFilter = HwStatusFilter.ALL
                                    disabledSubjectsLive.postValue(emptySet())
                                    enabledSubjectsLive.postValue(DataService.homeworks.map { it.subjectId }.distinct())
                                }
                            ) {
                                Text("Сбросить фильтры", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        } else if (hwViewMode != HomeworksViewMode.CONSTELLATION) {
            val activeDayList = dayGroups[safeDayIndex].second
            val hwListState = rememberLazyListState()
            val cardShape = if (hwViewMode == HomeworksViewMode.CUSTOM) {
                resolveCustomShape(
                    preset = custom.lessonCustomLayout.shapePreset,
                    cornerDp = custom.lessonCustomLayout.cornerRadiusDp,
                    drawnPolygon = custom.drawnPolygon
                )
            } else {
                androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
            }
            val fontFamily = custom.fontPreset.toFontFamily()
            if (dayGroups.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dayGroups.forEachIndexed { idx, (dateStr, list) ->
                        val date = remember(dateStr) { dateStr.parseFromDayOrNull() ?: java.util.Date() }
                        LiquidGlassPill(
                            selected = idx == safeDayIndex,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            onClick = { selectedDayIndex = idx }
                        ) {
                            Text(
                                text = "${date.formatToLongHumanDay(includeYear = false)} (${list.size})",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
            LazyColumn(
                state = hwListState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (watchMetrics.isWatch) Modifier.watchRotaryLazyScroll(hwListState) else Modifier)
                    .padding(horizontal = if (watchMetrics.isWatch) 8.dp else 12.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = if (watchMetrics.isWatch) 10.dp else 108.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(activeDayList, key = { it.homeworkEntryStudentId }) { hw ->
                    val matsCount = runCatching { hw.materials.size }.getOrDefault(0)
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .chaosDetachable("hw_${hw.homeworkEntryStudentId}"),
                        shape = cardShape,
                        onClick = {
                            soundPlayer.play(CosmicSound.StarChime)
                            selectedHomework = hw
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (hw.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = stringResource(if (hw.isDone) R.string.hw_status_done else R.string.hw_mark_done),
                                tint = if (hw.isDone) Color.White else Color.White.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .size(if (watchMetrics.isWatch) 18.dp else 22.dp)
                                    .clickable {
                                        val next = !hw.isDone
                                        soundPlayer.play(CosmicSound.SoftTap)
                                        if (context.isDemo) {
                                            DataService.homeworks = DataService.homeworks.map { item ->
                                                if (item.homeworkEntryStudentId == hw.homeworkEntryStudentId) {
                                                    item.copy(isDone = next)
                                                } else item
                                            }
                                            DataService.dataVersion.intValue += 1
                                        } else {
                                            DataService.setHomeworkDoneState(
                                                homeworkId = hw.homeworkEntryStudentId,
                                                state = next,
                                                onError = { err ->
                                                    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                                }
                                            ) {
                                                DataService.homeworks = DataService.homeworks.map { item ->
                                                    if (item.homeworkEntryStudentId == hw.homeworkEntryStudentId) {
                                                        item.copy(isDone = next)
                                                    } else item
                                                }
                                                DataService.dataVersion.intValue += 1
                                            }
                                        }
                                    }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = hw.subjectName.orEmpty(),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = fontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (hw.isDone) Color.White.copy(alpha = 0.60f) else Color.White
                                )
                                Text(
                                    text = hw.homework.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = fontFamily),
                                    color = Color.White.copy(alpha = if (hw.isDone) 0.50f else 0.76f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                org.bxkr.octodiary.components.GdzQuickPillsRow(
                                    subjectName = hw.subjectName,
                                    homeworkText = hw.homework.orEmpty(),
                                    description = hw.description.orEmpty(),
                                    maxInlineTasks = 3,
                                    showCatalogWhenNoNumbers = false
                                )
                                if (matsCount > 0) {
                                    Spacer(Modifier.height(3.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.MenuBook,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.62f),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "Материалы: $matsCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.62f)
                                        )
                                    }
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(start = 8.dp)
                            ) {
                                val urgency = if (!hw.isDone) {
                                    org.bxkr.octodiary.domain.classifyHomeworkUrgency(hw.date)
                                } else {
                                    org.bxkr.octodiary.domain.HomeworkUrgency.UPCOMING
                                }
                                if (urgency.labelRu.isNotEmpty()) {
                                    Text(
                                        text = urgency.labelRu,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (urgency == org.bxkr.octodiary.domain.HomeworkUrgency.OVERDUE) {
                                            Color(0xFFE55353)
                                        } else {
                                            Color.White
                                        }
                                    )
                                }
                                Text(
                                    text = if (hw.isDone) "Готово" else "Активно",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = if (hw.isDone) 0.50f else 0.85f)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (dayGroups.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dayGroups.forEachIndexed { idx, (dateStr, list) ->
                        val date = remember(dateStr) { dateStr.parseFromDayOrNull() ?: java.util.Date() }
                        LiquidGlassPill(
                            selected = idx == safeDayIndex,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            onClick = { selectedDayIndex = idx }
                        ) {
                            Text(
                                text = "${date.formatToLongHumanDay(includeYear = false)} (${list.size})",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            val (dateStr, dayHomeworks) = dayGroups[safeDayIndex]
            val date = remember(dateStr) { dateStr.parseFromDayOrNull() ?: java.util.Date() }
            val dayNodes = remember(dateStr, dayHomeworks.size, constellationSeed) {
                val seed = dateStr.hashCode().toLong() * 131L + constellationSeed.toLong() * 997L + dayHomeworks.size
                computeStarConstellation(dayHomeworks.size, seed)
            }

            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .graphicsLayer {
                        alpha = (1f - horizonProgress).coerceIn(0f, 1f)
                        translationY = -horizonProgress * 32f
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = date.formatToLongHumanDay(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.90f)
                )
                Text(
                    text = date.formatToWeekday(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.50f)
                )
            }

            val effects = LocalAppCustomization.current.effects
            val gyroTilt = LocalGyroTilt.current
            var constellationTouch by remember { mutableStateOf<Offset?>(null) }

            // Compact single-screen star sky (no nested verticalScroll crash)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(
                        start = if (watchMetrics.isWatch) 8.dp else 12.dp,
                        end = if (watchMetrics.isWatch) 8.dp else 12.dp,
                        bottom = if (watchMetrics.isWatch) 4.dp else 92.dp
                    )
                    .pointerInput(effects.constellationThreadsEnabled) {
                        if (!effects.constellationThreadsEnabled) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            constellationTouch = down.position
                            while (true) {
                                val ev = awaitPointerEvent(pass = PointerEventPass.Initial)
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                                if (ch == null || !ch.pressed) break
                                constellationTouch = ch.position
                            }
                            constellationTouch = null
                        }
                    }
            ) {
                val density = LocalDensity.current
                val maxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val maxHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                val count = dayHomeworks.size.coerceAtLeast(1)
                val minSlotPx = with(density) { 64.dp.toPx() }
                val slotPx = (maxHeightPx / count).coerceIn(minSlotPx, with(density) { 148.dp.toPx() })
                val slotDp = with(density) { slotPx.toDp() }
                val gyroX = gyroTilt.x * with(density) { 8.dp.toPx() }
                val gyroY = gyroTilt.y * with(density) { 6.dp.toPx() }

                ConstellationTouchCanvas(
                    touchPos = constellationTouch,
                    gyroTilt = gyroTilt,
                    enabled = effects.constellationThreadsEnabled
                )

                if (dayHomeworks.size > 1) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = (1f - horizonProgress).coerceIn(0f, 1f) }
                    ) {
                        val safeMargin = (slotPx * 0.40f).coerceAtMost(maxWidthPx * 0.45f)
                        val maxX = (maxWidthPx - safeMargin).coerceAtLeast(safeMargin)
                        for (i in 0 until dayNodes.lastIndex) {
                            val a = dayNodes[i]
                            val b = dayNodes[i + 1]
                            val ax = (a.normalizedX * maxWidthPx).coerceIn(safeMargin, maxX)
                            val ay = slotPx * i + slotPx * 0.5f
                            val bx = (b.normalizedX * maxWidthPx).coerceIn(safeMargin, maxX)
                            val by = slotPx * (i + 1) + slotPx * 0.5f
                            drawLine(
                                color = Color.White.copy(alpha = 0.14f),
                                start = Offset(ax, ay),
                                end = Offset(bx, by),
                                strokeWidth = 1.1f
                            )
                        }
                    }
                }

                dayHomeworks.forEachIndexed { idx, hw ->
                    key(hw.homeworkEntryStudentId, idx) {
                        val node = dayNodes.getOrNull(idx) ?: StarNode(idx, 0.5f, 0f, 0f, 0f, 0f, 0f)
                        val hwText = hw.homework.orEmpty()
                        val hwDesc = hw.description.orEmpty()
                        val matsCount = hw.materials.size
                        val analysis = remember(hw.homeworkEntryStudentId, hwText, hwDesc, matsCount) {
                            analyzeHomeworkComplexity(
                                text = hwText,
                                description = hwDesc,
                                materialsCount = matsCount
                            )
                        }

                        val starVisualDp = when (analysis.tier) {
                            ComplexityTier.Easy -> 26.dp
                            ComplexityTier.Medium -> 34.dp
                            ComplexityTier.Hard -> 42.dp
                            ComplexityTier.Cosmic -> 48.dp
                        }
                        val nodeBoxW = 104.dp
                        val nodeBoxH = (starVisualDp + 34.dp).coerceAtMost(slotDp)
                        val nodeWPx = with(density) { nodeBoxW.toPx() }
                        val nodeHPx = with(density) { nodeBoxH.toPx() }
                        val halfW = (nodeWPx * 0.5f).coerceAtMost(maxWidthPx * 0.45f)
                        val maxCenterX = (maxWidthPx - halfW).coerceAtLeast(halfW)
                        val centerX = (node.normalizedX * maxWidthPx).coerceIn(halfW, maxCenterX)
                        val leftPx = (centerX - halfW).coerceAtLeast(0f) + gyroX
                        val topPx = (slotPx * idx + (slotPx - nodeHPx) * 0.5f).coerceAtLeast(0f) + gyroY

                        var rawStarDrag by remember(hw.homeworkEntryStudentId) { mutableStateOf(Offset.Zero) }
                        var isDraggingStar by remember(hw.homeworkEntryStudentId) { mutableStateOf(false) }
                        val starMaxStretchPx = with(density) { RubberMass.Star.maxStretchDp.dp.toPx() }
                        val targetStarPull = if (effects.rubberPhysicsEnabled && isDraggingStar) {
                            Offset(
                                computeRubberPull(rawStarDrag.x, starMaxStretchPx, RubberMass.Star.resistance),
                                computeRubberPull(rawStarDrag.y, starMaxStretchPx, RubberMass.Star.resistance)
                            )
                        } else Offset.Zero
                        val animStarPullX by animateFloatAsState(
                            targetValue = targetStarPull.x,
                            animationSpec = spring(dampingRatio = RubberMass.Star.damping, stiffness = RubberMass.Star.stiffness),
                            label = "star_rubber_x"
                        )
                        val animStarPullY by animateFloatAsState(
                            targetValue = targetStarPull.y,
                            animationSpec = spring(dampingRatio = RubberMass.Star.damping, stiffness = RubberMass.Star.stiffness),
                            label = "star_rubber_y"
                        )
                        val touchSlopPx = with(density) { 8.dp.toPx() }

                        val isSelected = selectedHomework?.homeworkEntryStudentId == hw.homeworkEntryStudentId
                        val dirX = if (node.normalizedX < 0.5f) -1f else 1f
                        val dirY = if (idx % 2 == 0) -1f else 1f
                        val horizonRetreatX = if (isSelected) 0f else dirX * horizonProgress * (maxWidthPx * 0.85f)
                        val horizonRetreatY = if (isSelected) 0f else dirY * horizonProgress * 420f

                        HomeworkStarNode(
                            homework = hw,
                            analysis = analysis,
                            starSize = starVisualDp,
                            baseTiltDeg = node.tiltDeg,
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (leftPx + horizonRetreatX + animStarPullX).roundToInt(),
                                        (topPx + horizonRetreatY + animStarPullY).roundToInt()
                                    )
                                }
                                .size(nodeBoxW, nodeBoxH)
                                .graphicsLayer {
                                    alpha = if (isSelected) {
                                        (1f - horizonProgress * 0.45f).coerceIn(0f, 1f)
                                    } else {
                                        (1f - horizonProgress).coerceIn(0f, 1f)
                                    }
                                    val dragBoost = if (isDraggingStar) 1.12f else 1f
                                    val s = (if (isSelected) (1f + horizonProgress * 0.45f) else (1f - horizonProgress * 0.65f)) * dragBoost
                                    scaleX = s.coerceAtLeast(0.1f)
                                    scaleY = s.coerceAtLeast(0.1f)
                                }
                                .pointerInput(hw.homeworkEntryStudentId, effects.rubberPhysicsEnabled) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        var totalDrag = Offset.Zero
                                        var moved = false
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                            if (change == null || !change.pressed) break
                                            val delta = change.position - change.previousPosition
                                            totalDrag += delta
                                            if (!moved && hypot(totalDrag.x, totalDrag.y) > touchSlopPx) {
                                                moved = true
                                                if (effects.rubberPhysicsEnabled) {
                                                    isDraggingStar = true
                                                }
                                            }
                                            if (moved && effects.rubberPhysicsEnabled) {
                                                rawStarDrag = totalDrag
                                                change.consume()
                                            }
                                        }
                                        isDraggingStar = false
                                        rawStarDrag = Offset.Zero
                                        if (!moved) {
                                            soundPlayer.play(CosmicSound.StarChime)
                                            selectedHomework = hw
                                        }
                                    }
                                }
                        )
                    }
                }
            }
        }
    }

    val activeHw = selectedHomework
    if (activeHw != null) {
        val analysis = remember(activeHw.homeworkEntryStudentId, activeHw.homework, activeHw.description, activeHw.materials.size) {
            analyzeHomeworkComplexity(
                text = activeHw.homework.orEmpty(),
                description = activeHw.description.orEmpty(),
                materialsCount = activeHw.materials.size
            )
        }
        HomeworkStarDetailPortal(
            homework = activeHw,
            analysis = analysis,
            onDismiss = {
                soundPlayer.play(CosmicSound.SoftTap)
                selectedHomework = null
            }
        )
    }
}

@Composable
private fun HomeworkStarNode(
    homework: Homework,
    analysis: ComplexityAnalysis,
    starSize: androidx.compose.ui.unit.Dp,
    baseTiltDeg: Float,
    modifier: Modifier = Modifier,
) {
    val pureWhite = Color.White
    val starPath = remember { Path() }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(starSize),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 1f || h <= 1f) return@Canvas
                val cx = w * 0.5f
                val cy = h * 0.5f
                val outerR = (minOf(w, h) * 0.48f).coerceAtLeast(1f)
                val innerR = (outerR * 0.24f).coerceAtLeast(0.5f)
                val points = analysis.tier.starPoints

                // Subtle monochrome astronomical halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            pureWhite.copy(alpha = if (homework.isDone) 0.10f else 0.20f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = outerR * 1.15f
                    ),
                    radius = outerR * 1.15f,
                    center = Offset(cx, cy)
                )

                // Sharp pure white star rays
                starPath.reset()
                val tiltRad = Math.toRadians(baseTiltDeg.toDouble())
                val totalVertices = points * 2
                for (i in 0 until totalVertices) {
                    val angle = tiltRad - Math.PI / 2.0 + i * (Math.PI / points)
                    val r = if (i % 2 == 0) outerR else innerR
                    val px = cx + (cos(angle) * r).toFloat()
                    val py = cy + (sin(angle) * r).toFloat()
                    if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                }
                starPath.close()

                drawPath(
                    path = starPath,
                    color = pureWhite.copy(alpha = if (homework.isDone) 0.45f else 0.96f)
                )

                // Bright white pinpoint core
                drawCircle(
                    color = pureWhite,
                    radius = (innerR * 0.72f).coerceAtLeast(1.5f),
                    center = Offset(cx, cy)
                )
            }
        }

        Spacer(Modifier.height(3.dp))
        Text(
            text = homework.subjectName.orEmpty(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 12.sp
            ),
            color = if (homework.isDone) Color.White.copy(alpha = 0.55f) else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (homework.isDone) "Готово · ${analysis.tier.labelRu}" else analysis.tier.labelRu,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = Color.White.copy(alpha = 0.50f),
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeworkStarDetailPortal(
    homework: Homework,
    analysis: ComplexityAnalysis,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val glow = LocalAmoledGlow.current
    val soundPlayer = rememberSoundPlayer()
    val starAccent = Color(analysis.tier.glowHex)

    val zoomAnim = remember(homework.homeworkEntryStudentId) { Animatable(0f) }
    LaunchedEffect(homework.homeworkEntryStudentId) {
        zoomAnim.snapTo(0f)
        zoomAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    var isDone by remember(homework.homeworkEntryStudentId) { mutableStateOf(homework.isDone) }
    var matchedLesson by remember(homework.homeworkEntryStudentId) { mutableStateOf<LessonResponse?>(null) }

    val matchedEvent = remember(homework.subjectId, homework.subjectName, DataService.eventCalendar) {
        if (DataService.hasEventCalendar) {
            DataService.eventCalendar.firstOrNull {
                it.subjectId == homework.subjectId ||
                    it.subjectName.equals(homework.subjectName, ignoreCase = true)
            }
        } else null
    }

    LaunchedEffect(matchedEvent?.id) {
        if (matchedEvent != null && matchedEvent.source == "PLAN") {
            if (context.isDemo) {
                matchedLesson = context.getDemoProperty(R.raw.demo_lesson_info)
            } else {
                DataService.getLessonInfo(matchedEvent.id, {}) {
                    matchedLesson = it
                }
            }
        }
    }

    val teacherName = matchedLesson?.teacher?.let { fullName(it.lastName, it.firstName, it.middleName) }
        ?: remember(homework.subjectName) {
            if (DataService.hasSchoolInfo) {
                DataService.schoolInfo.teachers.firstOrNull { t ->
                    t.subjectNames.any { it.equals(homework.subjectName, ignoreCase = true) }
                }?.let { fullName(it.lastName, it.firstName, it.middleName) }
            } else null
        }

    val cabinet = matchedLesson?.roomNumber
        ?: matchedEvent?.roomNumber
        ?: matchedEvent?.place
        ?: matchedEvent?.roomName
    val building = matchedLesson?.buildingName ?: matchedEvent?.buildingName

    val bodyText = remember(homework.homework, homework.description) {
        when {
            homework.homework.isNotBlank() -> homework.homework
            homework.description.isNotBlank() -> homework.description
            else -> ""
        }
    }

    val hwWatchMetrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        if (hwWatchMetrics.isWatch) {
            org.bxkr.octodiary.watch.WatchFullScreenModal(
                title = homework.subjectName ?: "Задание",
                onDismiss = onDismiss
            ) {
                val hwScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            with(org.bxkr.octodiary.watch.WatchScrollExt) {
                                Modifier.rotaryVertical(hwScroll)
                            }
                        )
                        .verticalScroll(hwScroll)
                        .padding(
                            top = hwWatchMetrics.roundTopPadding + 4.dp,
                            bottom = hwWatchMetrics.roundBottomPadding,
                            start = 12.dp,
                            end = 12.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = homework.subjectName.orEmpty(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = bodyText.ifBlank { "Без описания" },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    if (!cabinet.isNullOrBlank()) {
                        Text(
                            text = "Кабинет: $cabinet${building?.let { " · $it" }.orEmpty()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                    if (!teacherName.isNullOrBlank()) {
                        Text(
                            text = teacherName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                    LiquidGlassPill(
                        selected = isDone,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        onClick = {
                            val next = !isDone
                            isDone = next
                            DataService.setHomeworkDoneState(homework.homeworkEntryStudentId, next) {
                                soundPlayer.play(CosmicSound.StarChime)
                            }
                        }
                    ) {
                        Text(
                            text = if (isDone) "Выполнено" else "Отметить готовым",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            return@Dialog
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.85f * zoomAnim.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 650.dp)
                    .graphicsLayer {
                        val p = zoomAnim.value
                        val s = 0.42f + 0.58f * p
                        scaleX = s
                        scaleY = s
                        alpha = p.coerceIn(0f, 1f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                accentGlow = starAccent,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = starAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${analysis.tier.labelRu} • ${stringResource(R.string.hw_complexity_meta_t, analysis.numberCount, analysis.charCount)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = starAccent
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            KineticLetterText(
                                text = homework.subjectName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                triggerKey = homework.homeworkEntryStudentId
                            )
                        }
                        LiquidGlassIconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
                        }
                    }

                    LiquidGlassDivider(accentGlow = starAccent)

                    // Teacher, Cabinet & Dates
                    OrganicAppear(visible = true, index = 1) {
                        LiquidGlassCard(
                            contentPadding = PaddingValues(14.dp),
                            accentGlow = glow.secondaryGlow
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                if (!teacherName.isNullOrBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.Person,
                                            null,
                                            tint = glow.primaryGlow,
                                            modifier = Modifier
                                                .padding(end = 8.dp)
                                                .size(17.dp)
                                        )
                                        Text(
                                            text = teacherName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = Color.White
                                        )
                                    }
                                }
                                if (!cabinet.isNullOrBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.MeetingRoom,
                                            null,
                                            tint = glow.secondaryGlow,
                                            modifier = Modifier
                                                .padding(end = 8.dp)
                                                .size(17.dp)
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                "${stringResource(R.string.cabinet_label)} $cabinet",
                                                building?.takeIf { it.isNotBlank() }
                                            ).joinToString(" • "),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.9f)
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Event,
                                        null,
                                        tint = starAccent,
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .size(17.dp)
                                    )
                                    val preparedDate = homework.date.parseFromDayOrNull()?.formatToLongHumanDay() ?: homework.date
                                    val assignedDate = homework.dateAssignedOn.parseFromDayOrNull()?.formatToLongHumanDay()
                                    Text(
                                        text = if (assignedDate != null) {
                                            "${stringResource(R.string.hw_due_t, preparedDate)} • ${stringResource(R.string.hw_assigned_t, assignedDate)}"
                                        } else {
                                            stringResource(R.string.hw_due_t, preparedDate)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }

                    // Homework text body
                    if (bodyText.isNotBlank()) {
                        OrganicAppear(visible = true, index = 2) {
                            LiquidGlassCard(
                                accentGlow = starAccent,
                                onClick = {
                                    clipboard.setText(AnnotatedString(bodyText))
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.copied_to_clipboard),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = bodyText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color.White,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.5f),
                                        modifier = Modifier
                                            .padding(start = 8.dp)
                                            .size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Auto-GDZ resolver block (subject + grade + parsed exercise numbers)
                    OrganicAppear(visible = true, index = 3) {
                        org.bxkr.octodiary.components.GdzHomeworkDetailCard(
                            subjectName = homework.subjectName,
                            homeworkText = homework.homework.orEmpty(),
                            description = homework.description.orEmpty()
                        )
                    }

                    // Fallback raw numbers copy row only when GDZ helper is disabled
                    if (!LocalAppCustomization.current.showGdzHelper && analysis.extractedNumbers.isNotEmpty()) {
                        OrganicAppear(visible = true, index = 3) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.hw_detected_numbers),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = starAccent
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    analysis.extractedNumbers.forEach { num ->
                                        LiquidGlassPill(
                                            selected = false,
                                            accentGlow = starAccent,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            onClick = {
                                                clipboard.setText(AnnotatedString(num))
                                                Toast.makeText(context, "#$num", Toast.LENGTH_SHORT).show()
                                            }
                                        ) {
                                            Text("№ $num", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Toggle completion pill
                    OrganicAppear(visible = true, index = 4) {
                        LiquidGlassPill(
                            selected = isDone,
                            accentGlow = Color.White,
                            sound = CosmicSound.CosmicChime,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val next = !isDone
                                val prev = isDone
                                isDone = next
                                if (context.isDemo) {
                                    DataService.homeworks = DataService.homeworks.map { item ->
                                        if (item.homeworkEntryStudentId == homework.homeworkEntryStudentId) {
                                            item.copy(isDone = next)
                                        } else item
                                    }
                                    return@LiquidGlassPill
                                }
                                DataService.setHomeworkDoneState(
                                    homeworkId = homework.homeworkEntryStudentId,
                                    state = next,
                                    onError = { err ->
                                        isDone = prev
                                        Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    DataService.homeworks = DataService.homeworks.map { item ->
                                        if (item.homeworkEntryStudentId == homework.homeworkEntryStudentId) {
                                            item.copy(isDone = next)
                                        } else item
                                    }
                                }
                            }
                        ) {
                            Icon(
                                if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = androidx.compose.material3.LocalContentColor.current,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(if (isDone) R.string.hw_status_done else R.string.hw_mark_done),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    // Attached digital / lesson materials
                    if (homework.materials.isNotEmpty()) {
                        OrganicAppear(visible = true, index = 5) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.lesson_materials),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glow.secondaryGlow
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    homework.materials.forEach { mat ->
                                        LiquidGlassPill(
                                            selected = true,
                                            accentGlow = glow.secondaryGlow,
                                            onClick = {
                                                if (mat.type == "attachments" || context.isDemo) {
                                                    val urlStr = mat.urls.firstNotNullOfOrNull { raw ->
                                                        (raw as? Map<*, *>)?.get("url")?.toString()
                                                    }
                                                    if (!urlStr.isNullOrBlank()) {
                                                        context.openUri(urlStr)
                                                    } else {
                                                        Toast.makeText(
                                                            context,
                                                            context.getString(R.string.unsupported_url),
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                } else {
                                                    DataService.getLaunchUrl(
                                                        homeworkId = homework.homeworkEntryId,
                                                        materialId = mat.uuid,
                                                        onError = { err ->
                                                            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                                        }
                                                    ) { url ->
                                                        webViewDialogLive.postValue {
                                                            WebViewDialog(url) {
                                                                webViewDialogLive.postValue(null)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.MenuBook,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = mat.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Private note + Focus Timer launch
                    run {
                        val noteKey = "hw:${homework.homeworkEntryStudentId}"
                        var noteDraft by remember(noteKey) {
                            mutableStateOf(org.bxkr.octodiary.LocalNotesStore.getNote(context, noteKey))
                        }
                        androidx.compose.material3.OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { txt ->
                                noteDraft = txt
                                org.bxkr.octodiary.LocalNotesStore.setNote(context, noteKey, txt)
                            },
                            label = { Text("Личная заметка") },
                            minLines = 1,
                            maxLines = 3,
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color(0xFF2A2A2A),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedLabelColor = Color.White,
                                unfocusedLabelColor = Color(0xFF888888)
                            ),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    org.bxkr.octodiary.ui.cosmic.LiquidGlassButton(
                        text = "Запустить фокус-таймер",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onDismiss()
                            org.bxkr.octodiary.modalBottomSheetContentLive.value = {
                                org.bxkr.octodiary.components.FocusTimerSheet(linkedTitle = homework.subjectName)
                            }
                            org.bxkr.octodiary.modalBottomSheetStateLive.postValue(true)
                        }
                    )
                }
            }
        }
    }
}
