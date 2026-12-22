package org.bxkr.octodiary.watch

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tonality
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.bxkr.octodiary.BellPreset
import org.bxkr.octodiary.BellSlot
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.LocalNotesStore
import org.bxkr.octodiary.demoScheduleDate
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.parseLongDateOrNull
import org.bxkr.octodiary.parseTimeToMinutes
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.NothingDotMatrixClock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class WristChronographPhase(val labelRu: String) {
    IN_LESSON("УРОК"),
    BREAK("ПЕРЕМЕНА"),
    BEFORE_SCHOOL("ДО УРОКОВ"),
    AFTER_SCHOOL("УРОКИ ОКОНЧЕНЫ"),
}

enum class WatchChronoScreenMode(val shortLabelRu: String) {
    ACTIVE("Актив"),
    AMBIENT("Амб"),
    AUTO_SLEEP("Сон"),
}

enum class WatchChronoBellMode(
    val shortLabelRu: String,
    val fullLabelRu: String,
    val overrideTimes: Boolean,
) {
    AUTO_SCHEDULE("Уроки", "Расписание", false),
    SHORTENED_35("35м", "Сокращённые 35м", true),
    SECOND_SHIFT("2 см", "2-я смена", true),
    SAVED_BELLS("Звонки", "Свои звонки", true),
}

data class WristChronographState(
    val phase: WristChronographPhase,
    val progress: Float,
    val remainingSec: Long,
    val primaryTitle: String,
    val roomLabel: String?,
    val nextLabel: String?,
    val lessonIndexLabel: String?,
    val eventBoundaryId: Long,
    val nextRoomBadge: String? = null,
    val nextCountdownMin: Int? = null,
    val boundaryTimeLabel: String? = null,
    val usingBellFallback: Boolean = false,
)

private data class ChronoSlot(
    val title: String,
    val room: String?,
    val startMs: Long,
    val finishMs: Long,
)

/**
 * Built-in shortened-day (35 min), early (08:00), and 2nd-shift bell schedules
 * delegated directly to [LocalNotesStore.presetBells] for single-source consistency.
 */
fun defaultShortened35Bells(): List<BellSlot> = LocalNotesStore.presetBells(BellPreset.SHORTENED_35)

fun defaultSecondShiftBells(): List<BellSlot> = LocalNotesStore.presetBells(BellPreset.SECOND_SHIFT_1330)

fun defaultEarly800Bells(): List<BellSlot> = LocalNotesStore.presetBells(BellPreset.EARLY_800)

/**
 * Maps current wall-clock HH:mm:ss onto [demoAnchorMs]'s calendar date when running in Demo mode
 * so the Wrist Lesson Chronograph animates live against demo schedule timestamps.
 */
fun resolveChronographNowMs(
    wallNowMs: Long,
    isDemo: Boolean,
    demoAnchorMs: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
): Long {
    if (!isDemo) return wallNowMs
    val wallCal = Calendar.getInstance(timeZone).apply { timeInMillis = wallNowMs }
    val demoCal = Calendar.getInstance(timeZone).apply {
        timeInMillis = demoAnchorMs
        set(Calendar.HOUR_OF_DAY, wallCal.get(Calendar.HOUR_OF_DAY))
        set(Calendar.MINUTE, wallCal.get(Calendar.MINUTE))
        set(Calendar.SECOND, wallCal.get(Calendar.SECOND))
        set(Calendar.MILLISECOND, wallCal.get(Calendar.MILLISECOND))
    }
    return demoCal.timeInMillis
}

/**
 * Pure 4-corner micro-shift (+/- 1.5dp rotating every 60s) for true-black AMOLED burn-in protection.
 */
fun computeAmbientPixelShiftDp(nowMs: Long): Pair<Float, Float> {
    val minutePhase = ((nowMs / 60_000L) % 4L + 4L).toInt() % 4
    return when (minutePhase) {
        0 -> -1.5f to -1.5f
        1 -> 1.5f to -1.5f
        2 -> 1.5f to 1.5f
        else -> -1.5f to 1.5f
    }
}

private fun bellSlotToRangeMs(
    slot: BellSlot,
    dayAnchorMs: Long,
    timeZone: TimeZone,
): Pair<Long, Long>? {
    val sMin = parseTimeToMinutes(slot.start) ?: return null
    val eMin = parseTimeToMinutes(slot.end) ?: return null
    if (eMin <= sMin) return null
    val cal = Calendar.getInstance(timeZone).apply {
        timeInMillis = dayAnchorMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val dayStart = cal.timeInMillis
    return (dayStart + sMin * 60_000L) to (dayStart + eMin * 60_000L)
}

private fun formatHourMinute(ms: Long, timeZone: TimeZone): String {
    val fmt = SimpleDateFormat("HH:mm", Locale.US)
    fmt.timeZone = timeZone
    return fmt.format(Date(ms))
}

/**
 * Pure domain state engine for the Wear OS Wrist Lesson Chronograph.
 * Computes exact phase, circular bezel progress [0f..1f], MM:SS countdown,
 * next-class room badge, and optional bell-schedule fallback / shortened-day remapping.
 */
fun computeWristChronographState(
    nowMs: Long,
    dayEvents: List<Event>,
    bellSlots: List<BellSlot> = emptyList(),
    overrideEventTimesWithBells: Boolean = false,
    timeZone: TimeZone = TimeZone.getDefault(),
): WristChronographState {
    val parsedEvents = dayEvents
        .filter { it.cancelled != true }
        .mapNotNull { ev ->
            val s = ev.startAt.parseLongDateOrNull()?.time ?: return@mapNotNull null
            val f = ev.finishAt.parseLongDateOrNull()?.time ?: return@mapNotNull null
            if (f <= s) null else Triple(ev, s, f)
        }
        .sortedBy { it.second }

    val parsedBells = bellSlots
        .mapNotNull { slot ->
            val range = bellSlotToRangeMs(slot, nowMs, timeZone) ?: return@mapNotNull null
            Triple(slot, range.first, range.second)
        }
        .sortedBy { it.second }

    var usedBellFallback = false
    val slots: List<ChronoSlot> = when {
        parsedEvents.isNotEmpty() && overrideEventTimesWithBells && parsedBells.isNotEmpty() -> {
            usedBellFallback = true
            parsedEvents.mapIndexed { idx, (ev, origStart, origFinish) ->
                val bell = parsedBells.getOrNull(idx)
                val room = ev.roomNumber?.takeIf { it.isNotBlank() } ?: ev.place?.takeIf { it.isNotBlank() }
                ChronoSlot(
                    title = ev.subjectName ?: ev.title ?: "Урок ${idx + 1}",
                    room = room,
                    startMs = bell?.second ?: origStart,
                    finishMs = bell?.third ?: origFinish,
                )
            }.sortedBy { it.startMs }
        }
        parsedEvents.isNotEmpty() -> {
            parsedEvents.map { (ev, s, f) ->
                val room = ev.roomNumber?.takeIf { it.isNotBlank() } ?: ev.place?.takeIf { it.isNotBlank() }
                ChronoSlot(
                    title = ev.subjectName ?: ev.title ?: "Урок",
                    room = room,
                    startMs = s,
                    finishMs = f,
                )
            }
        }
        parsedBells.isNotEmpty() -> {
            usedBellFallback = true
            parsedBells.map { (slot, s, f) ->
                ChronoSlot(
                    title = "Урок ${slot.number}",
                    room = null,
                    startMs = s,
                    finishMs = f,
                )
            }
        }
        else -> emptyList()
    }

    if (slots.isEmpty()) {
        return WristChronographState(
            phase = WristChronographPhase.AFTER_SCHOOL,
            progress = 0f,
            remainingSec = 0L,
            primaryTitle = "Свободный день",
            roomLabel = null,
            nextLabel = null,
            lessonIndexLabel = null,
            eventBoundaryId = 0L,
            usingBellFallback = usedBellFallback,
        )
    }

    val total = slots.size
    val liveIdx = slots.indexOfFirst { nowMs in it.startMs until it.finishMs }
    if (liveIdx >= 0) {
        val current = slots[liveIdx]
        val duration = (current.finishMs - current.startMs).coerceAtLeast(1L)
        val progress = ((nowMs - current.startMs).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        val remainingSec = ((current.finishMs - nowMs) / 1000L).coerceAtLeast(0L)
        val nextSlot = slots.getOrNull(liveIdx + 1)
        val nextStartMin = nextSlot?.let { ((it.startMs - nowMs) / 60_000L).toInt().coerceAtLeast(1) }
        val nextText = nextSlot?.let { ns ->
            val nRoom = ns.room?.takeIf { it.isNotBlank() }
            if (nRoom != null) "Далее: ${ns.title} · $nRoom" else "Далее: ${ns.title}"
        }
        return WristChronographState(
            phase = WristChronographPhase.IN_LESSON,
            progress = progress,
            remainingSec = remainingSec,
            primaryTitle = current.title,
            roomLabel = current.room?.let { "КАБ. $it" },
            nextLabel = nextText,
            lessonIndexLabel = "${(liveIdx + 1).toString().padStart(2, '0')}/${total.toString().padStart(2, '0')}",
            eventBoundaryId = current.finishMs,
            nextRoomBadge = nextSlot?.room,
            nextCountdownMin = nextStartMin,
            boundaryTimeLabel = formatHourMinute(current.finishMs, timeZone),
            usingBellFallback = usedBellFallback,
        )
    }

    val firstSlot = slots.first()
    if (nowMs < firstSlot.startMs) {
        val remainingSec = ((firstSlot.startMs - nowMs) / 1000L).coerceAtLeast(0L)
        val windowSec = 3600f
        val progress = (1f - (remainingSec.toFloat() / windowSec)).coerceIn(0f, 1f)
        val startLabel = formatHourMinute(firstSlot.startMs, timeZone)
        return WristChronographState(
            phase = WristChronographPhase.BEFORE_SCHOOL,
            progress = progress,
            remainingSec = remainingSec,
            primaryTitle = firstSlot.title,
            roomLabel = firstSlot.room?.let { "КАБ. $it" },
            nextLabel = "Начало в $startLabel · уроков: $total",
            lessonIndexLabel = "01/${total.toString().padStart(2, '0')}",
            eventBoundaryId = firstSlot.startMs,
            nextRoomBadge = firstSlot.room,
            nextCountdownMin = ((firstSlot.startMs - nowMs) / 60_000L).toInt().coerceAtLeast(1),
            boundaryTimeLabel = startLabel,
            usingBellFallback = usedBellFallback,
        )
    }

    val nextIdx = slots.indexOfFirst { it.startMs > nowMs }
    if (nextIdx > 0) {
        val prevFinish = slots[nextIdx - 1].finishMs
        val nextSlot = slots[nextIdx]
        val breakDur = (nextSlot.startMs - prevFinish).coerceAtLeast(1L)
        val progress = ((nowMs - prevFinish).toFloat() / breakDur.toFloat()).coerceIn(0f, 1f)
        val remainingSec = ((nextSlot.startMs - nowMs) / 1000L).coerceAtLeast(0L)
        val startLabel = formatHourMinute(nextSlot.startMs, timeZone)
        return WristChronographState(
            phase = WristChronographPhase.BREAK,
            progress = progress,
            remainingSec = remainingSec,
            primaryTitle = nextSlot.title,
            roomLabel = nextSlot.room?.let { "КАБ. $it" },
            nextLabel = "До звонка · в $startLabel",
            lessonIndexLabel = "${(nextIdx + 1).toString().padStart(2, '0')}/${total.toString().padStart(2, '0')}",
            eventBoundaryId = nextSlot.startMs,
            nextRoomBadge = nextSlot.room,
            nextCountdownMin = ((nextSlot.startMs - nowMs) / 60_000L).toInt().coerceAtLeast(1),
            boundaryTimeLabel = startLabel,
            usingBellFallback = usedBellFallback,
        )
    }

    return WristChronographState(
        phase = WristChronographPhase.AFTER_SCHOOL,
        progress = 1f,
        remainingSec = 0L,
        primaryTitle = "Уроки завершены",
        roomLabel = null,
        nextLabel = "Пройдено уроков: $total",
        lessonIndexLabel = "$total/$total",
        eventBoundaryId = 0L,
        usingBellFallback = usedBellFallback,
    )
}

fun formatChronographCountdown(remainingSec: Long): String {
    val safe = remainingSec.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return if (mins >= 60L) {
        val hrs = mins / 60L
        val remMins = mins % 60L
        String.format(Locale.US, "%02d:%02d", hrs, remMins)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun formatChronographCountdownWithUnit(remainingSec: Long): Pair<String, String> {
    val safe = remainingSec.coerceAtLeast(0L)
    val text = formatChronographCountdown(safe)
    val unit = if (safe >= 3600L) "ЧЧ:ММ" else "ММ:СС"
    return text to unit
}

private fun triggerSilentWristBellPulse(context: Context, doublePulse: Boolean = true) {
    runCatching {
        val pattern = if (doublePulse) {
            longArrayOf(0L, 35L, 70L, 45L)
        } else {
            longArrayOf(0L, 45L)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            @Suppress("DEPRECATION")
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(pattern, -1)
            }
        }
    }
}

/**
 * Pure #000000 AMOLED circular wrist chronograph ("Циферблат урока"):
 * - Radial lesson/break progress ring hugging the circular Wear OS bezel
 * - Tap center dot-matrix display to toggle between Countdown (MM:SS) and Live Clock (HH:mm)
 * - Shortened-day (35m) / 2nd shift / Saved Bells mode switcher
 * - True-black AMOLED Ambient mode with dimmed luminance & 1.5dp/min burn-in pixel shift
 * - Silent 2-minute wrist warning pulse + boundary confirmation pulse
 */
@Composable
fun WatchLessonChronographModal(
    dayEvents: List<Event>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val metrics = LocalAdaptiveMetrics.current
    val custom = LocalAppCustomization.current
    val hapticsEnabled = custom.wristBellHapticsEnabled
    val isDemoMode = remember(context) { context.isDemo }
    val bellsVersion by LocalNotesStore.bellsVersion.collectAsState()
    val savedPreset = remember(bellsVersion, custom.bellPresetId) {
        LocalNotesStore.loadBellPreset(context)
    }

    var screenMode by remember { mutableStateOf(WatchChronoScreenMode.ACTIVE) }
    var bellMode by remember(savedPreset) {
        mutableStateOf(
            when (savedPreset) {
                BellPreset.SHORTENED_35 -> WatchChronoBellMode.SHORTENED_35
                BellPreset.SECOND_SHIFT_1330 -> WatchChronoBellMode.SECOND_SHIFT
                BellPreset.CUSTOM -> WatchChronoBellMode.SAVED_BELLS
                else -> WatchChronoBellMode.AUTO_SCHEDULE
            }
        )
    }
    var showWallClock by remember { mutableStateOf(false) }
    var wallNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var lastTwoMinPulseBoundary by remember { mutableLongStateOf(-1L) }
    var lastEndPulseBoundary by remember { mutableLongStateOf(-1L) }

    val keepAwake = screenMode != WatchChronoScreenMode.AUTO_SLEEP
    val isAmbient = screenMode == WatchChronoScreenMode.AMBIENT

    DisposableEffect(view, keepAwake) {
        val previous = view.keepScreenOn
        view.keepScreenOn = keepAwake
        onDispose {
            view.keepScreenOn = previous
        }
    }

    // Battery-friendly refresh cadence: 5s in ambient wall-clock mode, 1s during active countdown
    LaunchedEffect(isAmbient, showWallClock) {
        while (true) {
            wallNowMs = System.currentTimeMillis()
            delay(if (isAmbient && showWallClock) 5000L else 1000L)
        }
    }

    val effectiveNowMs = remember(wallNowMs, isDemoMode) {
        resolveChronographNowMs(
            wallNowMs = wallNowMs,
            isDemo = isDemoMode,
            demoAnchorMs = demoScheduleDate.time
        )
    }

    val activeBellSlots = remember(bellMode, bellsVersion) {
        when (bellMode) {
            WatchChronoBellMode.AUTO_SCHEDULE -> LocalNotesStore.loadBells(context)
            WatchChronoBellMode.SHORTENED_35 -> LocalNotesStore.presetBells(BellPreset.SHORTENED_35)
            WatchChronoBellMode.SECOND_SHIFT -> LocalNotesStore.presetBells(BellPreset.SECOND_SHIFT_1330)
            WatchChronoBellMode.SAVED_BELLS -> LocalNotesStore.loadBells(context)
        }
    }

    val state = remember(effectiveNowMs, dayEvents, activeBellSlots, bellMode) {
        computeWristChronographState(
            nowMs = effectiveNowMs,
            dayEvents = dayEvents,
            bellSlots = activeBellSlots,
            overrideEventTimesWithBells = bellMode.overrideTimes
        )
    }

    LaunchedEffect(state.remainingSec, state.eventBoundaryId, hapticsEnabled) {
        if (!hapticsEnabled || state.eventBoundaryId <= 0L) return@LaunchedEffect
        val isActiveSchoolPhase =
            state.phase == WristChronographPhase.IN_LESSON || state.phase == WristChronographPhase.BREAK
        if (!isActiveSchoolPhase) return@LaunchedEffect

        if (state.eventBoundaryId != lastTwoMinPulseBoundary && state.remainingSec in 118L..120L) {
            lastTwoMinPulseBoundary = state.eventBoundaryId
            triggerSilentWristBellPulse(context, doublePulse = true)
        } else if (state.eventBoundaryId != lastEndPulseBoundary && state.remainingSec in 0L..1L) {
            lastEndPulseBoundary = state.eventBoundaryId
            triggerSilentWristBellPulse(context, doublePulse = false)
        }
    }

    val wallClockText = remember(wallNowMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(wallNowMs))
    }
    val (countdownText, countdownUnit) = remember(state.remainingSec) {
        formatChronographCountdownWithUnit(state.remainingSec)
    }
    val showingClock = showWallClock || state.phase == WristChronographPhase.AFTER_SCHOOL
    val displayClock = if (showingClock) wallClockText else countdownText

    val (shiftX, shiftY) = remember(wallNowMs, isAmbient) {
        if (isAmbient) computeAmbientPixelShiftDp(wallNowMs) else 0f to 0f
    }

    val primaryAlpha = if (isAmbient) 0.56f else 1f
    val secondaryAlpha = if (isAmbient) 0.36f else 0.64f

    WatchFullScreenModal(
        title = state.lessonIndexLabel ?: "Циферблат",
        ambientDim = isAmbient,
        onDismiss = onDismiss
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            // Radial circular progress arc hugging the round Wear OS bezel
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val ringRadius = min(cx, cy) - 5.dp.toPx()
                val strokePx = if (isAmbient) 2.0.dp.toPx() else 3.2.dp.toPx()
                val arcTopLeft = Offset(cx - ringRadius, cy - ringRadius)
                val arcSize = Size(ringRadius * 2f, ringRadius * 2f)

                drawArc(
                    color = Color.White.copy(alpha = if (isAmbient) 0.07f else 0.12f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                val sweep = (state.progress * 360f).coerceIn(0f, 360f)
                if (sweep > 1f) {
                    val isUrgentEnd =
                        state.phase == WristChronographPhase.IN_LESSON && state.remainingSec in 1L..120L && !isAmbient
                    val arcColor = when {
                        isUrgentEnd -> Color(0xFFE55353)
                        isAmbient -> Color.White.copy(alpha = 0.44f)
                        state.phase == WristChronographPhase.BREAK -> Color.White.copy(alpha = 0.65f)
                        else -> Color.White
                    }
                    drawArc(
                        color = arcColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    if (!isAmbient) {
                        val headRad = ((sweep - 90f) * PI / 180.0)
                        val hx = cx + (cos(headRad) * ringRadius).toFloat()
                        val hy = cy + (sin(headRad) * ringRadius).toFloat()
                        drawCircle(
                            color = arcColor,
                            radius = 3.6.dp.toPx(),
                            center = Offset(hx, hy)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .offset(x = shiftX.dp, y = shiftY.dp)
                    .padding(horizontal = if (metrics.isWatch) 20.dp else 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (metrics.isWatch) 4.dp else 7.dp)
            ) {
                val phaseHeader = buildString {
                    append(state.phase.labelRu)
                    if (bellMode != WatchChronoBellMode.AUTO_SCHEDULE) {
                        append(" · ")
                        append(bellMode.shortLabelRu.uppercase(Locale.getDefault()))
                    } else if (state.usingBellFallback) {
                        append(" · ЗВОНКИ")
                    }
                }
                Text(
                    text = phaseHeader,
                    color = Color.White.copy(alpha = secondaryAlpha),
                    fontSize = if (metrics.isWatch) 8.5.sp else 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Tap-to-toggle Dot-Matrix display: Countdown <-> Live Clock
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showWallClock = !showWallClock }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    NothingDotMatrixClock(
                        timeText = displayClock,
                        dotSize = if (metrics.isWatch) 3.0.dp else 5.0.dp,
                        gap = if (metrics.isWatch) 1.4.dp else 2.4.dp,
                        activeColor = Color.White.copy(alpha = primaryAlpha),
                        inactiveColor = if (isAmbient) Color.Transparent else Color.White.copy(alpha = 0.13f)
                    )
                    val modeCaption = when {
                        state.phase == WristChronographPhase.AFTER_SCHOOL -> "ЧАСЫ"
                        showingClock -> "ЧАСЫ · ТАП: ТАЙМЕР"
                        state.boundaryTimeLabel != null -> "$countdownUnit · ДО ${state.boundaryTimeLabel}"
                        else -> "$countdownUnit · ТАП: ЧАСЫ"
                    }
                    Text(
                        text = modeCaption,
                        color = Color.White.copy(alpha = secondaryAlpha * 0.85f),
                        fontSize = if (metrics.isWatch) 7.5.sp else 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }

                Text(
                    text = state.primaryTitle,
                    color = Color.White.copy(alpha = primaryAlpha),
                    fontSize = if (metrics.isWatch) 12.sp else 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )

                if (!state.roomLabel.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isAmbient) Color(0xFF141414) else Color.White)
                            .border(
                                0.75.dp,
                                Color.White.copy(alpha = if (isAmbient) 0.30f else 1f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = state.roomLabel,
                            color = if (isAmbient) Color.White.copy(alpha = 0.75f) else Color.Black,
                            fontSize = if (metrics.isWatch) 8.5.sp else 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                if (!state.nextLabel.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = state.nextLabel,
                            color = Color.White.copy(alpha = secondaryAlpha),
                            fontSize = if (metrics.isWatch) 8.5.sp else 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = if (metrics.isWatch) 120.dp else 220.dp)
                        )
                        val nextMins = state.nextCountdownMin
                        if (state.phase == WristChronographPhase.IN_LESSON && nextMins != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF121212))
                                    .border(0.6.dp, Color.White.copy(alpha = if (isAmbient) 0.16f else 0.28f), RoundedCornerShape(50))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "${nextMins}м",
                                    color = Color.White.copy(alpha = primaryAlpha * 0.85f),
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Bottom-arc compact control bar strictly inside the 225dp-233dp circular chord (<= 118dp wide)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .widthIn(max = 118.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Screen mode toggle: Active -> Ambient AMOLED -> Auto-sleep
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            when (screenMode) {
                                WatchChronoScreenMode.ACTIVE -> Color.White
                                WatchChronoScreenMode.AMBIENT -> Color(0xFF0A0A0A)
                                WatchChronoScreenMode.AUTO_SLEEP -> Color(0xFF141414)
                            }
                        )
                        .border(
                            0.75.dp,
                            Color.White.copy(alpha = if (isAmbient) 0.22f else 0.36f),
                            RoundedCornerShape(50)
                        )
                        .clickable {
                            screenMode = when (screenMode) {
                                WatchChronoScreenMode.ACTIVE -> WatchChronoScreenMode.AMBIENT
                                WatchChronoScreenMode.AMBIENT -> WatchChronoScreenMode.AUTO_SLEEP
                                WatchChronoScreenMode.AUTO_SLEEP -> WatchChronoScreenMode.ACTIVE
                            }
                        }
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = when (screenMode) {
                            WatchChronoScreenMode.ACTIVE -> Icons.Rounded.LightMode
                            WatchChronoScreenMode.AMBIENT -> Icons.Rounded.Tonality
                            WatchChronoScreenMode.AUTO_SLEEP -> Icons.Rounded.NightlightRound
                        },
                        contentDescription = "Режим экрана",
                        tint = if (screenMode == WatchChronoScreenMode.ACTIVE) Color.Black else Color.White.copy(alpha = primaryAlpha),
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = screenMode.shortLabelRu,
                        color = if (screenMode == WatchChronoScreenMode.ACTIVE) Color.Black else Color.White.copy(alpha = primaryAlpha),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                // Bell mode cycler: Schedule -> Shortened 35m -> 2nd Shift -> Saved Bells
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (bellMode != WatchChronoBellMode.AUTO_SCHEDULE && !isAmbient) {
                                Color.White
                            } else {
                                Color(0xFF141414)
                            }
                        )
                        .border(
                            0.75.dp,
                            Color.White.copy(alpha = if (isAmbient) 0.20f else 0.34f),
                            RoundedCornerShape(50)
                        )
                        .clickable {
                            val values = WatchChronoBellMode.values()
                            bellMode = values[(bellMode.ordinal + 1) % values.size]
                        }
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val highlighted = bellMode != WatchChronoBellMode.AUTO_SCHEDULE && !isAmbient
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = "Режим звонков",
                        tint = if (highlighted) Color.Black else Color.White.copy(alpha = primaryAlpha),
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = bellMode.shortLabelRu,
                        color = if (highlighted) Color.Black else Color.White.copy(alpha = primaryAlpha),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
