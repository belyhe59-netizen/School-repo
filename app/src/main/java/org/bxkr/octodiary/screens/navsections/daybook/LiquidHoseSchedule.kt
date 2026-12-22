package org.bxkr.octodiary.screens.navsections.daybook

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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.bxkr.octodiary.FeaturePrefs
import org.bxkr.octodiary.LocalActivity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.bxkr.octodiary.R
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.audio.rememberSoundPlayer
import org.bxkr.octodiary.formatToTime
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.parseLongDate
import org.bxkr.octodiary.parseLongDateOrNull
import org.bxkr.octodiary.ui.cosmic.LocalGyroTilt
import org.bxkr.octodiary.ui.cosmic.RubberMass
import org.bxkr.octodiary.ui.cosmic.WaterRippleOverlay
import org.bxkr.octodiary.ui.cosmic.computeRubberPull
import org.bxkr.octodiary.ui.cosmic.rememberWaterRippleController
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class HoseBulge(
    val event: Event,
    val lessonIndex: Int?,
    val centerX: Float,
    val topY: Float,
    val bottomY: Float,
    val halfWidth: Float,
    val startMs: Long,
    val finishMs: Long,
)

internal data class HoseWaist(
    val centerX: Float,
    val topY: Float,
    val bottomY: Float,
    val halfWidth: Float,
    val breakInfo: BreakInfo,
)

internal fun computeHoseWaterPositionY(
    bulges: List<HoseBulge>,
    waists: List<HoseWaist>,
    nowMillis: Long,
): Float? {
    if (bulges.isEmpty()) return null
    val firstStart = bulges.first().startMs
    val lastFinish = bulges.last().finishMs
    if (nowMillis <= firstStart) return bulges.first().topY
    if (nowMillis >= lastFinish) return bulges.last().bottomY

    bulges.forEachIndexed { idx, b ->
        if (nowMillis in b.startMs..b.finishMs) {
            val frac = computeLessonProgress(b.startMs, b.finishMs, nowMillis)
            return b.topY + (b.bottomY - b.topY) * frac
        }
        if (idx < waists.size) {
            val w = waists[idx]
            val nextB = bulges[idx + 1]
            if (nowMillis in b.finishMs..nextB.startMs) {
                val span = (nextB.startMs - b.finishMs).coerceAtLeast(1L)
                val frac = ((nowMillis - b.finishMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                return w.topY + (w.bottomY - w.topY) * frac
            }
        }
    }
    return bulges.first().topY
}

/**
 * Continuous thin glass-and-water cable (~8dp) that swells into TRUE CIRCLES at each lesson,
 * fitting the entire day on ONE screen with zero scrolling.
 */
@Composable
fun LiquidHoseSchedule(
    dayEvents: List<Event>,
    dayKey: String,
    showLessonNumbers: Boolean,
    showBreaks: Boolean,
) {
    val context = LocalContext.current
    val soundPlayer = rememberSoundPlayer()
    val isDemo = context.isDemo

    var nowMillis by remember(dayKey, isDemo) {
        mutableLongStateOf(
            if (isDemo) {
                dayEvents.firstOrNull()?.startAt?.parseLongDateOrNull()?.time?.plus(30 * 60_000L)
                    ?: System.currentTimeMillis()
            } else {
                System.currentTimeMillis()
            }
        )
    }

    val activity = LocalActivity.current
    var isResumed by remember(activity) {
        mutableStateOf(activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(dayKey, isDemo, isResumed) {
        if (!isDemo && isResumed) {
            nowMillis = System.currentTimeMillis()
            while (true) {
                delay(15_000L)
                nowMillis = System.currentTimeMillis()
            }
        }
    }

    var selectedEvent by remember { mutableStateOf<Event?>(null) }
    val planEvents = remember(dayEvents) { dayEvents.filter { it.source == "PLAN" } }
    val effects = org.bxkr.octodiary.LocalAppCustomization.current.effects
    val gyroTilt = LocalGyroTilt.current
    val rippleController = rememberWaterRippleController()
    val dragOffsets = remember(dayKey) { mutableStateMapOf<Long, Offset>() }

    val watchMetrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = if (watchMetrics.isWatch) watchMetrics.roundBottomPadding else 86.dp)
            .pointerInput(effects.waveRepulsionEnabled) {
                if (!effects.waveRepulsionEnabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    rippleController.spawn(down.position)
                }
            }
    ) {
        val density = LocalDensity.current
        val rippleMaxRadiusPx = with(density) { 175.dp.toPx() }
        val w = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val h = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val count = dayEvents.size.coerceAtLeast(1)
        val gyroOffsetX = gyroTilt.x * with(density) { 6.dp.toPx() }
        val gyroOffsetY = gyroTilt.y * with(density) { 4.dp.toPx() }

        val circleRadiusPx = remember(w, h, count) {
            val maxRByHeight = (h / (count * 2.15f)).coerceIn(with(density) { 28.dp.toPx() }, with(density) { 46.dp.toPx() })
            val maxRByWidth = (w * 0.23f)
            minOf(maxRByHeight, maxRByWidth).coerceAtLeast(with(density) { 26.dp.toPx() })
        }
        val cableHalfPx = with(density) { 4.dp.toPx() }
        val topCenterY = circleRadiusPx + with(density) { 6.dp.toPx() }
        val botCenterY = (h - circleRadiusPx - with(density) { 6.dp.toPx() }).coerceAtLeast(topCenterY)

        val baseBulges = remember(dayEvents, w, h, circleRadiusPx, showLessonNumbers) {
            dayEvents.mapIndexed { idx, ev ->
                val startMs = ev.startAt.parseLongDateOrNull()?.time ?: 0L
                val finishMs = ev.finishAt.parseLongDateOrNull()?.time ?: 0L
                val cy = if (count == 1) h * 0.45f else {
                    topCenterY + (botCenterY - topCenterY) * (idx.toFloat() / (count - 1).toFloat())
                }
                val cx = if (count <= 3) {
                    w * 0.50f
                } else {
                    val leftX = (w * 0.30f).coerceAtLeast(circleRadiusPx + with(density) { 8.dp.toPx() })
                    val rightX = (w * 0.70f).coerceAtMost(w - circleRadiusPx - with(density) { 8.dp.toPx() })
                    if (idx % 2 == 0) leftX else rightX
                }
                val num = if (showLessonNumbers) {
                    val pIdx = planEvents.indexOf(ev)
                    if (pIdx >= 0) pIdx + 1 else null
                } else null

                HoseBulge(
                    event = ev,
                    lessonIndex = num,
                    centerX = cx,
                    topY = cy - circleRadiusPx,
                    bottomY = cy + circleRadiusPx,
                    halfWidth = circleRadiusPx,
                    startMs = startMs,
                    finishMs = finishMs
                )
            }
        }

        // Apply live rubber-pull + gyroscope parallax offsets so the S-cable bends with stretched nodes
        val bulges = baseBulges.map { b ->
            val pull = dragOffsets[b.event.id] ?: Offset.Zero
            b.copy(
                centerX = b.centerX + gyroOffsetX + pull.x,
                topY = b.topY + gyroOffsetY + pull.y,
                bottomY = b.bottomY + gyroOffsetY + pull.y
            )
        }

        val waists = remember(baseBulges, nowMillis, showBreaks) {
            if (!showBreaks || baseBulges.size < 2) emptyList()
            else {
                (0 until baseBulges.lastIndex).mapNotNull { idx ->
                    val curr = baseBulges[idx]
                    val next = baseBulges[idx + 1]
                    val brk = computeBreakInfo(curr.finishMs, next.startMs, nowMillis) ?: return@mapNotNull null
                    HoseWaist(
                        centerX = (curr.centerX + next.centerX) * 0.5f,
                        topY = curr.bottomY,
                        bottomY = next.topY,
                        halfWidth = cableHalfPx,
                        breakInfo = brk
                    )
                }
            }
        }

        val isAnythingLive = remember(bulges, waists, nowMillis) {
            bulges.any { nowMillis in it.startMs..it.finishMs } ||
                waists.any { it.breakInfo.isActive }
        }

        val inf = rememberInfiniteTransition(label = "cable_meniscus_wave")
        val animatedWavePhase by inf.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
            label = "wave"
        )
        val wavePhase = if (isAnythingLive && isResumed) animatedWavePhase else 0.5f

        val waterY = computeHoseWaterPositionY(bulges, waists, nowMillis) ?: 0f
        val cableCorePath = remember { Path() }
        val circlesPath = remember { Path() }
        val unifiedFillPath = remember { Path() }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (bulges.isEmpty()) return@Canvas

            // 1. Build thin S-curve cable backbone connecting circle centers seamlessly
            cableCorePath.reset()
            for (i in 0 until bulges.lastIndex) {
                val a = bulges[i]
                val b = bulges[i + 1]
                val acy = (a.topY + a.bottomY) * 0.5f
                val bcy = (b.topY + b.bottomY) * 0.5f
                val midY = (acy + bcy) * 0.5f
                if (i == 0) cableCorePath.moveTo(a.centerX, acy)
                else cableCorePath.moveTo(a.centerX, acy)
                cableCorePath.cubicTo(
                    a.centerX, midY,
                    b.centerX, midY,
                    b.centerX, bcy
                )
            }

            // 2. Build circular lesson bulges path
            circlesPath.reset()
            bulges.forEach { b ->
                val cy = (b.topY + b.bottomY) * 0.5f
                circlesPath.addOval(
                    Rect(
                        left = b.centerX - b.halfWidth,
                        top = cy - b.halfWidth,
                        right = b.centerX + b.halfWidth,
                        bottom = cy + b.halfWidth
                    )
                )
            }

            // Outer white border of the thin cable (10dp outer stroke - 8dp black core = 1dp crisp white walls!)
            if (bulges.size > 1) {
                drawPath(
                    path = cableCorePath,
                    color = Color.White.copy(alpha = 0.28f),
                    style = Stroke(width = cableHalfPx * 2f + 2.2f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = cableCorePath,
                    color = Color.Black,
                    style = Stroke(width = cableHalfPx * 2f, cap = StrokeCap.Round)
                )
            }

            // Base obsidian black circles
            drawPath(path = circlesPath, color = Color(0xFF040404))

            // 3. Continuous progress fill inside cable & circles above waterY
            val firstTop = bulges.first().topY
            if (waterY > firstTop + 1f) {
                val clampedY = waterY.coerceIn(firstTop, bulges.last().bottomY.coerceAtLeast(firstTop))
                // Progress inside cable backbone
                if (bulges.size > 1) {
                    drawContext.canvas.save()
                    drawContext.canvas.clipRect(0f, 0f, w, clampedY)
                    drawPath(
                        path = cableCorePath,
                        color = Color.White.copy(alpha = 0.30f),
                        style = Stroke(width = cableHalfPx * 1.4f, cap = StrokeCap.Round)
                    )
                    drawContext.canvas.restore()
                }

                // Progress inside circular lesson bulges with live meniscus wave
                clipPath(circlesPath) {
                    unifiedFillPath.reset()
                    unifiedFillPath.moveTo(0f, 0f)
                    unifiedFillPath.lineTo(w, 0f)
                    val amp = if (isAnythingLive) 3.0f else 0f
                    val steps = 16
                    for (s in steps downTo 0) {
                        val t = s / steps.toFloat()
                        val x = w * t
                        val yWave = clampedY + sin(wavePhase + t * 2.5f * PI.toFloat()) * amp
                        unifiedFillPath.lineTo(x, yWave)
                    }
                    unifiedFillPath.close()

                    drawPath(
                        path = unifiedFillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.14f),
                                Color.White.copy(alpha = 0.22f)
                            ),
                            startY = firstTop,
                            endY = clampedY.coerceAtLeast(firstTop + 1f)
                        )
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.78f),
                        start = Offset(0f, clampedY),
                        end = Offset(w, clampedY),
                        strokeWidth = 2.0f
                    )
                }
            }

            // 4. Crisp white circular outlines on all lesson bulges (brighter on active lesson)
            bulges.forEach { b ->
                val cy = (b.topY + b.bottomY) * 0.5f
                val isLive = nowMillis in b.startMs..b.finishMs
                drawCircle(
                    color = Color.White.copy(alpha = if (isLive) 0.88f else 0.30f),
                    radius = b.halfWidth,
                    center = Offset(b.centerX, cy),
                    style = Stroke(width = if (isLive) 2.2f else 1.3f)
                )
            }
        }

        // Interactive circular lesson content with rubber-band stretch + tap
        bulges.forEachIndexed { bIdx, bulge ->
            key(bulge.event.id, bIdx) {
                val ev = bulge.event
                val isLive = nowMillis in bulge.startMs..bulge.finishMs
                val boxSizeDp = with(density) { (bulge.halfWidth * 2f).toDp() }
                val wavePush = if (effects.waveRepulsionEnabled) {
                    rippleController.computeDisplacementFor(
                        targetCenter = Offset(bulge.centerX, (bulge.topY + bulge.bottomY) * 0.5f),
                        maxRadiusPx = rippleMaxRadiusPx,
                        maxPushPx = 18f
                    )
                } else Offset.Zero
                val leftPx = (bulge.centerX - bulge.halfWidth + wavePush.x).roundToInt()
                val topPx = (bulge.topY + wavePush.y).roundToInt()

                var rawDrag by remember(ev.id) { mutableStateOf(Offset.Zero) }
                var isDraggingNode by remember(ev.id) { mutableStateOf(false) }
                val maxStretchPx = with(density) { RubberMass.CableNode.maxStretchDp.dp.toPx() }
                val targetPull = if (effects.rubberPhysicsEnabled && isDraggingNode) {
                    Offset(
                        computeRubberPull(rawDrag.x, maxStretchPx, RubberMass.CableNode.resistance),
                        computeRubberPull(rawDrag.y, maxStretchPx, RubberMass.CableNode.resistance)
                    )
                } else Offset.Zero

                val animPullX by animateFloatAsState(
                    targetValue = targetPull.x,
                    animationSpec = spring(
                        dampingRatio = RubberMass.CableNode.damping,
                        stiffness = RubberMass.CableNode.stiffness
                    ),
                    label = "node_rubber_x"
                )
                val animPullY by animateFloatAsState(
                    targetValue = targetPull.y,
                    animationSpec = spring(
                        dampingRatio = RubberMass.CableNode.damping,
                        stiffness = RubberMass.CableNode.stiffness
                    ),
                    label = "node_rubber_y"
                )
                LaunchedEffect(animPullX, animPullY) {
                    val cur = Offset(animPullX, animPullY)
                    if (cur == Offset.Zero) dragOffsets.remove(ev.id) else dragOffsets[ev.id] = cur
                }

                val scale by animateFloatAsState(
                    targetValue = if (isDraggingNode) 1.07f else 1f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
                    label = "circle_lesson_press"
                )

                val startStr = ev.startAt.parseLongDateOrNull()?.formatToTime() ?: ""
                val room = ev.roomNumber?.takeIf { it.isNotBlank() } ?: ev.place?.takeIf { it.isNotBlank() }
                val metaText = if (!room.isNullOrBlank() && startStr.isNotBlank()) "$startStr · $room" else startStr.ifBlank { room ?: "" }
                val firstMark = ev.marks?.firstOrNull()?.value
                val compact = circleRadiusPx < with(density) { 36.dp.toPx() }
                val touchSlopPx = with(density) { 8.dp.toPx() }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(leftPx, topPx) }
                        .size(boxSizeDp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .pointerInput(ev.id, effects.rubberPhysicsEnabled) {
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
                                                isDraggingNode = true
                                            }
                                        }
                                        if (moved && effects.rubberPhysicsEnabled) {
                                            rawDrag = totalDrag
                                            change.consume()
                                        }
                                    }
                                    isDraggingNode = false
                                    rawDrag = Offset.Zero
                                    if (!moved) {
                                        soundPlayer.play(CosmicSound.WaterSpread)
                                        selectedEvent = ev
                                    }
                                }
                            }
                            .padding(horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (bulge.lessonIndex != null && !compact) {
                            Text(
                                text = "${bulge.lessonIndex}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color.White.copy(alpha = 0.48f)
                            )
                        }
                        Text(
                            text = ev.subjectName ?: ev.title ?: stringResource(R.string.event),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = if (compact) 10.sp else 11.sp,
                                lineHeight = if (compact) 11.sp else 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        if (metaText.isNotBlank()) {
                            Text(
                                text = metaText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (isLive) Color.White else Color.White.copy(alpha = 0.56f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Crisp circular grade badge on top-right rim of the lesson circle
                    if (!firstMark.isNullOrBlank()) {
                        val trimmedMark = firstMark.trim()
                        val markColor = when (trimmedMark) {
                            "5" -> Color.White
                            "4" -> Color(0xFFD4D4D4)
                            "3" -> Color(0xFFA3A3A3)
                            "2", "1" -> Color(0xFFE55353)
                            else -> Color(0xFFA3A3A3)
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.Black)
                                .border(1.dp, markColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = firstMark,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = markColor
                            )
                        }
                    }
                }
            }
        }

        // Rigid break pills anchored cleanly at midpoint (non-draggable anchor contrast, zero continue!)
        val breakBadges = remember(bulges, nowMillis, showBreaks) {
            if (!showBreaks || bulges.size < 2) emptyList()
            else (0 until bulges.lastIndex).mapNotNull { idx ->
                val a = bulges[idx]
                val b = bulges[idx + 1]
                val brk = computeBreakInfo(a.finishMs, b.startMs, nowMillis) ?: return@mapNotNull null
                val midX = (a.centerX + b.centerX) * 0.5f
                val midY = ((a.topY + a.bottomY) * 0.5f + (b.topY + b.bottomY) * 0.5f) * 0.5f
                val label = if (brk.isActive) formatRemainingBreakShort(brk.remainingSeconds) else "${brk.durationMinutes}м"
                Triple(idx, Offset(midX, midY), label to brk.isActive)
            }
        }
        val pillW = with(density) { 46.dp.toPx() }
        val pillH = with(density) { 18.dp.toPx() }
        breakBadges.forEach { (idx, mid, info) ->
            key(idx) {
                val (label, isActive) = info
                Box(
                    modifier = Modifier
                        .offset { IntOffset((mid.x - pillW * 0.5f).roundToInt(), (mid.y - pillH * 0.5f).roundToInt()) }
                        .size(46.dp, 18.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.Black)
                        .border(
                            0.75.dp,
                            Color.White.copy(alpha = if (isActive) 0.85f else 0.28f),
                            RoundedCornerShape(9.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isActive) Color.White else Color.White.copy(alpha = 0.65f),
                        maxLines = 1
                    )
                }
            }
        }

        WaterRippleOverlay(
            controller = rippleController,
            enabled = effects.waveRepulsionEnabled
        )
    }

    val activeEvent = selectedEvent
    if (activeEvent != null) {
        DropletSpreadOverlay(
            event = activeEvent,
            nowMillis = nowMillis,
            onDismiss = {
                soundPlayer.play(CosmicSound.SoftTap)
                selectedEvent = null
            }
        )
    }
}
