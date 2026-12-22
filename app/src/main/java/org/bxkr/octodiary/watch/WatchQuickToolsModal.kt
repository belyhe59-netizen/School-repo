package org.bxkr.octodiary.watch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AssignmentLate
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.bxkr.octodiary.BellPreset
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LocalNotesStore
import org.bxkr.octodiary.components.FocusTimerSheet
import org.bxkr.octodiary.computeBellCountdown
import org.bxkr.octodiary.demoScheduleDate
import org.bxkr.octodiary.domain.AcademicInsightsEngine
import org.bxkr.octodiary.domain.FocusTimerController
import org.bxkr.octodiary.formatToDay
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.parseTimeToMinutes
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

enum class WatchQuickTool(
    val shortLabelRu: String,
    val titleRu: String,
    val icon: ImageVector,
    val angleDeg: Float,
) {
    CHRONOGRAPH("Часы", "Циферблат", Icons.Rounded.AccessTime, -60f),
    GRADE_SIM("Балл", "Симулятор", Icons.Rounded.Calculate, 0f),
    FOCUS("Фокус", "Фокус-таймер", Icons.Rounded.Timer, 60f),
    TESTS("Тесты", "Контрольные", Icons.Rounded.AssignmentLate, 120f),
    VISITS("Визиты", "Посещения", Icons.AutoMirrored.Rounded.DirectionsWalk, 180f),
    BELLS("Звонки", "Звонки", Icons.Rounded.NotificationsActive, -120f),
}

data class RadialToolNode(
    val tool: WatchQuickTool,
    val angleDeg: Float,
    val offsetXDp: Float,
    val offsetYDp: Float,
)

data class RadialHubSizing(
    val orbitRadiusDp: Float,
    val nodeDiameterDp: Float,
    val centerHubDiameterDp: Float,
    val centerOffsetYDp: Float,
)

/**
 * Pure geometry resolver for the 6-node circular radial launcher.
 * Scales smoothly across 192dp..260dp round Wear OS screens (including Xiaomi Watch 2 225dp-233dp)
 * with guaranteed zero clipping and clear separation from the top dismiss capsule.
 */
fun resolveRadialHubSizing(watchDiameterDp: Float): RadialHubSizing {
    val d = watchDiameterDp.coerceAtLeast(180f)
    val orbit = (d * 0.275f).coerceIn(54f, 72f)
    val node = (d * 0.186f).coerceIn(38f, 46f)
    val center = ((orbit * 2f) - node - 14f).coerceIn(56f, 76f)
    return RadialHubSizing(
        orbitRadiusDp = orbit,
        nodeDiameterDp = node,
        centerHubDiameterDp = center,
        centerOffsetYDp = 8f,
    )
}

/**
 * Computes exact center-relative (x, y) dp coordinates for all 6 radial wrist tools
 * arranged at 1, 3, 5, 7, 9, and 11 o'clock (leaving 12 o'clock clear for the top capsule).
 */
fun computeRadialHubNodes(
    orbitRadiusDp: Float,
    centerOffsetYDp: Float = 8f,
): List<RadialToolNode> {
    return WatchQuickTool.values().map { tool ->
        val rad = tool.angleDeg.toDouble() * (PI / 180.0)
        RadialToolNode(
            tool = tool,
            angleDeg = tool.angleDeg,
            offsetXDp = (cos(rad) * orbitRadiusDp).toFloat(),
            offsetYDp = centerOffsetYDp + (sin(rad) * orbitRadiusDp).toFloat(),
        )
    }
}

/**
 * Pure geometry verifier confirming that all 6 radial nodes fit strictly inside the circular
 * watch bezel, clear the top dismiss capsule, and never overlap adjacent buttons.
 */
fun isRadialHubInsideRoundWatch(
    watchDiameterDp: Float,
    orbitRadiusDp: Float,
    nodeDiameterDp: Float,
    centerOffsetYDp: Float = 8f,
    topCapsuleBottomDp: Float = WATCH_TOP_CAPSULE_MARGIN_DP + WATCH_TOP_CAPSULE_HEIGHT_DP,
): Boolean {
    if (watchDiameterDp <= 0f || orbitRadiusDp <= 0f || nodeDiameterDp <= 0f) return false
    val watchR = watchDiameterDp / 2f
    val nodeR = nodeDiameterDp / 2f
    // For 6 evenly spaced nodes (60 deg apart), chord between adjacent centers equals orbitRadiusDp
    if (orbitRadiusDp < nodeDiameterDp + 6f) return false

    val nodes = computeRadialHubNodes(orbitRadiusDp, centerOffsetYDp)
    return nodes.all { node ->
        val distFromScreenCenter = hypot(node.offsetXDp.toDouble(), node.offsetYDp.toDouble()).toFloat()
        val fitsBezel = distFromScreenCenter + nodeR <= watchR - 2f
        val topEdgeFromScreenTop = watchR + node.offsetYDp - nodeR
        val clearsTopCapsule = topEdgeFromScreenTop >= topCapsuleBottomDp + 3f
        fitsBezel && clearsTopCapsule
    }
}

/**
 * 1-tap circular Wear OS Quick Hub / Radial Tools Sheet.
 * Provides instant wrist access to Lesson Chronograph, Weighted Grade Simulator,
 * Focus Timer, Upcoming Tests/Control Works, Today's Visits/Attendance, and Bell Schedule presets.
 */
@Composable
fun WatchQuickToolsModal(
    dayEvents: List<Event>,
    onDismiss: () -> Unit,
    initialTool: WatchQuickTool? = null,
) {
    val context = LocalContext.current
    val dataVersion = DataService.dataVersion.intValue
    val isDemoMode = remember(context) { context.isDemo }
    val focusState by FocusTimerController.state.collectAsState()
    val bellsVersion by LocalNotesStore.bellsVersion.collectAsState()

    var activeTool by remember(initialTool) { mutableStateOf(initialTool) }
    var focusedIndex by remember { mutableIntStateOf(0) }
    var wallNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        FocusTimerController.hydrate(context)
        while (true) {
            wallNowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val effectiveNowMs = remember(wallNowMs, isDemoMode) {
        resolveChronographNowMs(
            wallNowMs = wallNowMs,
            isDemo = isDemoMode,
            demoAnchorMs = demoScheduleDate.time
        )
    }
    val todayIso = remember(effectiveNowMs) { Date(effectiveNowMs).formatToDay() }

    val upcomingTests = remember(DataService.eventCalendar, DataService.homeworks, effectiveNowMs, dataVersion) {
        AcademicInsightsEngine.extractUpcomingTests(
            events = if (DataService.hasEventCalendar) DataService.eventCalendar else emptyList(),
            homeworks = DataService.homeworks,
            nowMs = effectiveNowMs,
            horizonDays = 14
        )
    }
    val urgentTestsCount = remember(upcomingTests) { upcomingTests.count { it.daysUntil <= 1 } }

    val attendanceSummary = remember(DataService.visits, DataService.eventCalendar, todayIso, dataVersion) {
        AcademicInsightsEngine.buildAttendanceSummary(
            visits = DataService.visits,
            events = if (DataService.hasEventCalendar) DataService.eventCalendar else emptyList(),
            todayIso = todayIso
        )
    }

    val activeBellPreset = remember(bellsVersion) { LocalNotesStore.loadBellPreset(context) }
    val savedBells = remember(bellsVersion) { LocalNotesStore.loadBells(context) }
    val chronoPreview = remember(effectiveNowMs, dayEvents, savedBells) {
        computeWristChronographState(
            nowMs = effectiveNowMs,
            dayEvents = dayEvents,
            bellSlots = savedBells
        )
    }

    when (activeTool) {
        WatchQuickTool.CHRONOGRAPH -> {
            WatchLessonChronographModal(
                dayEvents = dayEvents,
                onDismiss = { activeTool = null }
            )
            return
        }
        WatchQuickTool.GRADE_SIM -> {
            WatchGradeSimulatorModal(
                onDismiss = { activeTool = null }
            )
            return
        }
        WatchQuickTool.FOCUS -> {
            WatchFocusSubModal(onDismiss = { activeTool = null })
            return
        }
        WatchQuickTool.TESTS -> {
            WatchUpcomingTestsSubModal(
                items = upcomingTests,
                onDismiss = { activeTool = null }
            )
            return
        }
        WatchQuickTool.VISITS -> {
            WatchAttendanceSubModal(
                summary = attendanceSummary,
                onDismiss = { activeTool = null }
            )
            return
        }
        WatchQuickTool.BELLS -> {
            WatchBellScheduleSubModal(
                effectiveNowMs = effectiveNowMs,
                activePreset = activeBellPreset,
                bells = savedBells,
                onSelectPreset = { preset -> LocalNotesStore.applyBellPreset(context, preset) },
                onDismiss = { activeTool = null }
            )
            return
        }
        null -> Unit
    }

    val tools = WatchQuickTool.values()
    val focusedTool = tools[focusedIndex.coerceIn(0, tools.lastIndex)]
    val activeBezelTick = remember(focusedTool) {
        // Angle -90 deg is tick 0 (12 o'clock); each tick is 6 degrees clockwise
        (((focusedTool.angleDeg + 90f) / 6f).toInt() % 60 + 60) % 60
    }
    val wallTimeText = remember(wallNowMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(wallNowMs))
    }

    WatchFullScreenModal(
        title = "Хаб",
        onDismiss = onDismiss
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .watchRotaryStepped(enabled = activeTool == null) { dir ->
                    focusedIndex = (focusedIndex + dir + tools.size) % tools.size
                },
            contentAlignment = Alignment.Center
        ) {
            val minDimDp = min(maxWidth.value, maxHeight.value).coerceAtLeast(180f)
            val sizing = remember(minDimDp) { resolveRadialHubSizing(minDimDp) }
            val nodes = remember(sizing) {
                computeRadialHubNodes(sizing.orbitRadiusDp, sizing.centerOffsetYDp)
            }

            // Perimeter ticks highlighting the active radial tool angle
            WatchBezelTicksOverlay(activeTickIndex = activeBezelTick)

            // Subtle dotted orbit guide ring linking the 6 radial buttons
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f + sizing.centerOffsetYDp.dp.toPx()
                val orbitPx = sizing.orbitRadiusDp.dp.toPx()
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = orbitPx,
                    center = Offset(cx, cy),
                    style = Stroke(
                        width = 0.85.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
                    )
                )
            }

            // Center interactive hub showing live clock/focus & focused tool preview
            val centerSubtitle = when (focusedTool) {
                WatchQuickTool.CHRONOGRAPH -> if (chronoPreview.remainingSec > 0L) {
                    "${(chronoPreview.remainingSec / 60L).coerceAtLeast(1L)}м"
                } else {
                    chronoPreview.phase.labelRu.take(7)
                }
                WatchQuickTool.GRADE_SIM -> "x1-x5"
                WatchQuickTool.FOCUS -> if (focusState.running) focusState.formattedTime else "${focusState.totalMinutes}м"
                WatchQuickTool.TESTS -> if (upcomingTests.isEmpty()) "0" else "${upcomingTests.size} раб."
                WatchQuickTool.VISITS -> attendanceSummary.todayEntry?.entryTime ?: "${attendanceSummary.attendancePercent}%"
                WatchQuickTool.BELLS -> activeBellPreset.shortLabelRu
            }

            Column(
                modifier = Modifier
                    .offset(y = sizing.centerOffsetYDp.dp)
                    .size(sizing.centerHubDiameterDp.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0C0C0C))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                    .clickable { activeTool = focusedTool }
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (focusState.running) focusState.formattedTime else wallTimeText,
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 8.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
                Text(
                    text = focusedTool.shortLabelRu,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = centerSubtitle,
                    color = if (focusedTool == WatchQuickTool.TESTS && urgentTestsCount > 0) {
                        Color(0xFFE55353)
                    } else {
                        Color.White.copy(alpha = 0.56f)
                    },
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 6 circular radial tool nodes
            nodes.forEachIndexed { idx, node ->
                val isSelected = idx == focusedIndex
                val badgeText: String? = when (node.tool) {
                    WatchQuickTool.FOCUS -> if (focusState.running) "ON" else null
                    WatchQuickTool.TESTS -> upcomingTests.size.takeIf { it > 0 }?.coerceAtMost(9)?.toString()
                    WatchQuickTool.VISITS -> if (attendanceSummary.todayEntry?.isWarning == true) "!" else null
                    WatchQuickTool.BELLS -> if (activeBellPreset == BellPreset.SHORTENED_35) "35" else null
                    else -> null
                }
                val isAlertBadge = (node.tool == WatchQuickTool.TESTS && urgentTestsCount > 0) ||
                    (node.tool == WatchQuickTool.VISITS && attendanceSummary.todayEntry?.isWarning == true)

                Box(
                    modifier = Modifier
                        .offset(x = node.offsetXDp.dp, y = node.offsetYDp.dp)
                        .size(sizing.nodeDiameterDp.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(if (isSelected) Color.White else Color(0xFF111111))
                            .border(
                                width = if (isSelected) 1.2.dp else 0.85.dp,
                                color = when {
                                    isSelected -> Color.White
                                    isAlertBadge -> Color(0xFFE55353).copy(alpha = 0.72f)
                                    else -> Color.White.copy(alpha = 0.24f)
                                },
                                shape = CircleShape
                            )
                            .clickable {
                                focusedIndex = idx
                                activeTool = node.tool
                            }
                            .padding(2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = node.tool.icon,
                            contentDescription = node.tool.titleRu,
                            tint = if (isSelected) Color.Black else Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = node.tool.shortLabelRu,
                            color = if (isSelected) Color.Black else Color.White.copy(alpha = 0.80f),
                            fontSize = 7.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }

                    if (!badgeText.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(if (isAlertBadge) Color(0xFFE55353) else Color.White)
                                .border(0.75.dp, Color.Black, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = badgeText,
                                color = if (isAlertBadge) Color.White else Color.Black,
                                fontSize = 6.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchFocusSubModal(onDismiss: () -> Unit) {
    val metrics = LocalAdaptiveMetrics.current
    WatchFullScreenModal(
        title = "Фокус",
        showBezelTicks = true,
        onDismiss = onDismiss
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    PaddingValues(
                        top = metrics.roundTopPadding + 4.dp,
                        bottom = metrics.roundBottomPadding,
                        start = 12.dp,
                        end = 12.dp
                    )
                )
        ) {
            FocusTimerSheet()
        }
    }
}

@Composable
private fun WatchUpcomingTestsSubModal(
    items: List<org.bxkr.octodiary.domain.UpcomingTestItem>,
    onDismiss: () -> Unit,
) {
    val metrics = LocalAdaptiveMetrics.current
    val scrollState = rememberScrollState()

    WatchFullScreenModal(
        title = "Тесты (${items.size})",
        showBezelTicks = true,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .watchRotaryScroll(scrollState)
                .verticalScroll(scrollState)
                .padding(
                    PaddingValues(
                        top = metrics.roundTopPadding + 6.dp,
                        bottom = metrics.roundBottomPadding,
                        start = 15.dp,
                        end = 15.dp
                    )
                ),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (items.isEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Контрольных и тестов на 14 дней не найдено",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            } else {
                items.take(12).forEach { item ->
                    val isUrgent = item.daysUntil <= 1
                    val dayBadge = when (item.daysUntil) {
                        0 -> "СЕГОДНЯ"
                        1 -> "ЗАВТРА"
                        else -> "ЧЕРЕЗ ${item.daysUntil}Д"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0E0E0E))
                            .border(
                                0.75.dp,
                                if (isUrgent) Color(0xFFE55353).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.18f),
                                RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dayBadge,
                                color = if (isUrgent) Color(0xFFE55353) else Color.White.copy(alpha = 0.62f),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = item.timeLabel ?: item.dateIso.takeLast(5),
                                color = Color.White.copy(alpha = 0.56f),
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Text(
                            text = item.subjectName,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.kind.labelRu} · ${item.title}",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 9.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchAttendanceSubModal(
    summary: org.bxkr.octodiary.domain.AttendanceSummary,
    onDismiss: () -> Unit,
) {
    val metrics = LocalAdaptiveMetrics.current
    val scrollState = rememberScrollState()

    WatchFullScreenModal(
        title = "Визиты",
        showBezelTicks = true,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .watchRotaryScroll(scrollState)
                .verticalScroll(scrollState)
                .padding(
                    PaddingValues(
                        top = metrics.roundTopPadding + 6.dp,
                        bottom = metrics.roundBottomPadding,
                        start = 15.dp,
                        end = 15.dp
                    )
                ),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Today status card
            val today = summary.todayEntry
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0E0E0E))
                    .border(
                        0.75.dp,
                        if (today?.isWarning == true) Color(0xFFE55353) else Color.White.copy(alpha = 0.24f),
                        RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "СЕГОДНЯ",
                    color = Color.White.copy(alpha = 0.56f),
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
                if (today != null && (today.entryTime != null || today.exitTime != null)) {
                    Text(
                        text = "${today.entryTime ?: "--:--"} - ${today.exitTime ?: "--:--"}",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    if (!today.duration.isNullOrBlank()) {
                        Text(
                            text = today.duration,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 9.sp
                        )
                    }
                    if (today.isWarning) {
                        Text(
                            text = "Отмечено опоздание / предупреждение",
                            color = Color(0xFFE55353),
                            fontSize = 8.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Text(
                        text = "Нет отметок турникета",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 10.5.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Summary KPIs
            if (summary.recordedDays > 0 || summary.missedLessons.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WatchMiniMetricBox(
                        modifier = Modifier.weight(1f),
                        value = "${summary.attendancePercent}%",
                        label = "Явка",
                        alert = summary.attendancePercent < 80
                    )
                    WatchMiniMetricBox(
                        modifier = Modifier.weight(1f),
                        value = "${summary.missedLessons.size}",
                        label = "Пропуски",
                        alert = summary.missedLessons.isNotEmpty()
                    )
                }

                if (summary.avgEntryTime != null) {
                    Text(
                        text = "Ср. вход ${summary.avgEntryTime}" +
                            (summary.avgExitTime?.let { " · выход $it" } ?: ""),
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )
                }

                // Recent turnstile entries
                summary.days.take(5).forEach { day ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0A0A0A))
                            .border(
                                0.6.dp,
                                if (day.isWarning || day.missedLessonsCount > 0) {
                                    Color(0xFFE55353).copy(alpha = 0.45f)
                                } else {
                                    Color.White.copy(alpha = 0.14f)
                                },
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = day.dateIso.takeLast(5),
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        val detail = when {
                            day.entryTime != null -> "${day.entryTime}-${day.exitTime ?: "..."}"
                            day.missedLessonsCount > 0 -> "Пропусков: ${day.missedLessonsCount}"
                            else -> "Нет входа"
                        }
                        Text(
                            text = detail,
                            color = if (day.isWarning || (!day.present && day.missedLessonsCount > 0)) {
                                Color(0xFFE55353)
                            } else {
                                Color.White
                            },
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchMiniMetricBox(
    modifier: Modifier,
    value: String,
    label: String,
    alert: Boolean,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0C0C0C))
            .border(
                0.75.dp,
                if (alert) Color(0xFFE55353).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f),
                RoundedCornerShape(12.dp)
            )
            .padding(vertical = 6.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = if (alert) Color(0xFFE55353) else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.58f),
            fontSize = 8.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun WatchBellScheduleSubModal(
    effectiveNowMs: Long,
    activePreset: BellPreset,
    bells: List<org.bxkr.octodiary.BellSlot>,
    onSelectPreset: (BellPreset) -> Unit,
    onDismiss: () -> Unit,
) {
    val metrics = LocalAdaptiveMetrics.current
    val scrollState = rememberScrollState()
    val nowMinutes = remember(effectiveNowMs) {
        val cal = Calendar.getInstance().apply { timeInMillis = effectiveNowMs }
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }
    val bellStatus = remember(nowMinutes, bells) {
        computeBellCountdown(nowMinutes, bells)
    }

    WatchFullScreenModal(
        title = "Звонки",
        showBezelTicks = true,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .watchRotaryScroll(scrollState)
                .verticalScroll(scrollState)
                .padding(
                    PaddingValues(
                        top = metrics.roundTopPadding + 6.dp,
                        bottom = metrics.roundBottomPadding,
                        start = 15.dp,
                        end = 15.dp
                    )
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = bellStatus.labelRu,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 9.5.sp,
                textAlign = TextAlign.Center,
                lineHeight = 12.sp
            )

            // 1-tap preset chips (2x2 compact grid strictly inside circular chord)
            val selectablePresets = listOf(
                BellPreset.STANDARD_830,
                BellPreset.EARLY_800,
                BellPreset.SHORTENED_35,
                BellPreset.SECOND_SHIFT_1330,
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                selectablePresets.chunked(2).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        rowPresets.forEach { preset ->
                            val selected = preset == activePreset
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) Color.White else Color(0xFF121212))
                                    .border(
                                        0.75.dp,
                                        if (selected) Color.White else Color.White.copy(alpha = 0.22f),
                                        RoundedCornerShape(50)
                                    )
                                    .clickable { onSelectPreset(preset) }
                                    .padding(vertical = 5.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset.shortLabelRu,
                                    color = if (selected) Color.Black else Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            // Bell slots list
            bells.forEach { slot ->
                val sMin = parseTimeToMinutes(slot.start)
                val eMin = parseTimeToMinutes(slot.end)
                val isCurrent = sMin != null && eMin != null && nowMinutes in sMin until eMin
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isCurrent) Color.White else Color(0xFF0C0C0C))
                        .border(
                            0.75.dp,
                            if (isCurrent) Color.White else Color.White.copy(alpha = 0.14f),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${slot.number} урок",
                        color = if (isCurrent) Color.Black else Color.White.copy(alpha = 0.72f),
                        fontSize = 9.5.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                    )
                    Text(
                        text = "${slot.start}-${slot.end}",
                        color = if (isCurrent) Color.Black else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}
