package org.bxkr.octodiary.screens.navsections.daybook

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import org.bxkr.octodiary.watch.watchRotaryLazyScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.R
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.audio.rememberSoundPlayer
import org.bxkr.octodiary.formatToTime
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.parseLongDateOrNull
import org.bxkr.octodiary.resolveCustomShape
import org.bxkr.octodiary.toFontFamily
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LocalGyroTilt
import org.bxkr.octodiary.ui.cosmic.RubberMass
import org.bxkr.octodiary.ui.cosmic.WaterRippleOverlay
import org.bxkr.octodiary.ui.cosmic.chaosDetachable
import org.bxkr.octodiary.ui.cosmic.computeRubberPull
import org.bxkr.octodiary.ui.cosmic.rememberWaterRippleController
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

internal data class BubbleLessonNode(
    val event: Event,
    val orderNumber: Int,
    val center: Offset,
    val radiusPx: Float,
    val startMs: Long,
    val finishMs: Long,
    val isFocus: Boolean,
)

fun safeCoerce(value: Float, minVal: Float, maxVal: Float): Float {
    if (maxVal <= minVal) return (minVal + maxVal) * 0.5f
    return value.coerceIn(minVal, maxVal)
}

@Composable
fun BubbleSchedule(
    dayEvents: List<Event>,
    dayKey: String,
    showLessonNumbers: Boolean,
    showBreaks: Boolean,
    customMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val customization = LocalAppCustomization.current
    val effects = customization.effects
    val lessonLayout = customization.lessonCustomLayout
    val fontFamily = customization.fontPreset.toFontFamily()
    val soundPlayer = rememberSoundPlayer()
    val gyroTilt = LocalGyroTilt.current
    val waterController = rememberWaterRippleController()
    val density = LocalDensity.current

    var selectedEvent by remember { mutableStateOf<Event?>(null) }
    var selectedOriginNorm by remember { mutableStateOf<Offset?>(null) }
    var nowMillis by remember(dayKey, context.isDemo) {
        mutableStateOf(
            if (context.isDemo) {
                dayEvents.firstOrNull()?.startAt?.parseLongDateOrNull()?.let { it.time + 20 * 60_000L }
                    ?: System.currentTimeMillis()
            } else {
                System.currentTimeMillis()
            }
        )
    }

    LaunchedEffect(dayKey, context.isDemo) {
        if (!context.isDemo) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(30_000L)
            }
        }
    }

    val sortedEvents = remember(dayEvents) {
        dayEvents.sortedBy { it.startAt.parseLongDateOrNull()?.time ?: Long.MAX_VALUE }
    }

    val activeIndex = remember(sortedEvents, nowMillis) {
        val liveIdx = sortedEvents.indexOfFirst { ev ->
            val s = ev.startAt.parseLongDateOrNull()?.time ?: 0L
            val f = ev.finishAt.parseLongDateOrNull()?.time ?: 0L
            nowMillis in s..f
        }
        if (liveIdx >= 0) liveIdx else {
            val nextIdx = sortedEvents.indexOfFirst { ev ->
                (ev.startAt.parseLongDateOrNull()?.time ?: 0L) > nowMillis
            }
            if (nextIdx >= 0) nextIdx else 0
        }
    }

    val dayProgress = remember(sortedEvents, nowMillis) {
        if (sortedEvents.isEmpty()) 0f else {
            val firstStart = sortedEvents.first().startAt.parseLongDateOrNull()?.time ?: 0L
            val lastFinish = sortedEvents.last().finishAt.parseLongDateOrNull()?.time ?: firstStart + 1L
            ((nowMillis - firstStart).toFloat() / (lastFinish - firstStart).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        }
    }

    val dragOffsets = remember(dayKey) { mutableStateMapOf<Long, Offset>() }

    val watchMetrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = if (watchMetrics.isWatch) watchMetrics.roundBottomPadding else 86.dp)
    ) {
        val activeEvent = sortedEvents.getOrNull(activeIndex)
        val isCurrentlyInLesson = activeEvent?.let { ev ->
            val s = ev.startAt.parseLongDateOrNull()?.time ?: 0L
            val f = ev.finishAt.parseLongDateOrNull()?.time ?: 0L
            nowMillis in s..f
        } ?: false

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black)
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isCurrentlyInLesson) "Сейчас" else "Уроки",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White
                    )
                }
                Text(
                    text = if (isCurrentlyInLesson && activeEvent != null) {
                        activeEvent.subjectName ?: activeEvent.title ?: ""
                    } else {
                        "${sortedEvents.size} ур. · порядок 01–${sortedEvents.size.toString().padStart(2, '0')}"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = fontFamily),
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!customMode || lessonLayout.showDayProgress) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 3.dp)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(dayProgress.coerceAtLeast(0.03f))
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }

        val rippleMaxRadiusPx = with(density) { 175.dp.toPx() }
        val gyroShiftPx = with(density) { if (effects.gyroscopeEnabled) 7.dp.toPx() else 0f }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(dayKey, effects.waveRepulsionEnabled) {
                    if (!effects.waveRepulsionEnabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        waterController.spawn(down.position)
                    }
                }
        ) {
            val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val metrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current
            val compactFactor = when {
                metrics.isWatch -> 0.56f
                metrics.tier == org.bxkr.octodiary.ui.adaptive.ScreenSizeTier.COMPACT_SMALL -> 0.84f
                else -> 1.0f
            }

            val nodes = remember(sortedEvents, dayKey, widthPx, heightPx, activeIndex, compactFactor) {
                computeConnectedBubbleNodes(
                    events = sortedEvents,
                    dayKey = dayKey,
                    widthPx = widthPx,
                    heightPx = heightPx,
                    focusIndex = activeIndex,
                    densityScale = density.density * compactFactor
                )
            }

            // Smooth continuous sequential bezier connectors + directional dots (no abrupt merge popping)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val gx = gyroTilt.x * gyroShiftPx
                val gy = gyroTilt.y * gyroShiftPx

                fun effectiveCenter(node: BubbleLessonNode): Offset {
                    val drag = dragOffsets[node.event.id] ?: Offset.Zero
                    val wavePush = if (effects.waveRepulsionEnabled) {
                        waterController.computeDisplacementFor(
                            targetCenter = node.center,
                            maxRadiusPx = rippleMaxRadiusPx,
                            maxPushPx = 22f
                        )
                    } else Offset.Zero
                    return Offset(
                        x = node.center.x + gx + drag.x + wavePush.x,
                        y = node.center.y + gy + drag.y + wavePush.y
                    )
                }

                val centers = nodes.map { effectiveCenter(it) }

                if ((!customMode || lessonLayout.showConnectorLines) && nodes.size > 1) {
                    for (i in 0 until nodes.size - 1) {
                        val b = nodes[i + 1]
                        val ca = centers[i]
                        val cb = centers[i + 1]
                        val dx = cb.x - ca.x
                        val dy = cb.y - ca.y
                        val dist = hypot(dx, dy).coerceAtLeast(1f)
                        val ux = dx / dist
                        val uy = dy / dist
                        val px = -uy
                        val py = ux

                        val curveOffset = (dist * 0.14f).coerceAtMost(26f) * if (i % 2 == 0) 1f else -1f
                        val ctrl = Offset((ca.x + cb.x) * 0.5f + px * curveOffset, (ca.y + cb.y) * 0.5f + py * curveOffset)
                        val linkPath = Path().apply {
                            moveTo(ca.x, ca.y)
                            quadraticBezierTo(ctrl.x, ctrl.y, cb.x, cb.y)
                        }

                        drawPath(
                            path = linkPath,
                            color = Color.White.copy(alpha = 0.42f),
                            style = Stroke(
                                width = 2.2f,
                                cap = StrokeCap.Round,
                                pathEffect = if (showBreaks && (!customMode || lessonLayout.showBreakLine)) {
                                    PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
                                } else null
                            )
                        )

                        val arrowCenter = Offset(
                            x = cb.x - ux * (b.radiusPx + 7f),
                            y = cb.y - uy * (b.radiusPx + 7f)
                        )
                        drawCircle(color = Color.White, radius = 3.2f, center = arrowCenter)
                    }
                }
            }

            WaterRippleOverlay(
                controller = waterController,
                enabled = effects.waveRepulsionEnabled
            )

            val customShape = remember(
                lessonLayout.shapePreset,
                lessonLayout.cornerRadiusDp,
                customization.drawnPolygon
            ) {
                resolveCustomShape(
                    preset = lessonLayout.shapePreset,
                    cornerDp = lessonLayout.cornerRadiusDp,
                    drawnPolygon = customization.drawnPolygon
                )
            }

            nodes.forEach { node ->
                val ev = node.event
                androidx.compose.runtime.key(ev.id) {
                var isDraggingNode by remember(ev.id) { mutableStateOf(false) }
                var rawDrag by remember(ev.id) { mutableStateOf(Offset.Zero) }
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
                    label = "bubble_pull_x"
                )
                val animPullY by animateFloatAsState(
                    targetValue = targetPull.y,
                    animationSpec = spring(
                        dampingRatio = RubberMass.CableNode.damping,
                        stiffness = RubberMass.CableNode.stiffness
                    ),
                    label = "bubble_pull_y"
                )
                LaunchedEffect(animPullX, animPullY) {
                    val cur = Offset(animPullX, animPullY)
                    if (cur == Offset.Zero) dragOffsets.remove(ev.id) else dragOffsets[ev.id] = cur
                }

                val wavePush = if (effects.waveRepulsionEnabled) {
                    waterController.computeDisplacementFor(
                        targetCenter = node.center,
                        maxRadiusPx = rippleMaxRadiusPx,
                        maxPushPx = 22f
                    )
                } else Offset.Zero

                val scale by animateFloatAsState(
                    targetValue = if (isDraggingNode) 1.07f else 1f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
                    label = "bubble_press_scale"
                )

                val cx = node.center.x + gyroTilt.x * gyroShiftPx + animPullX + wavePush.x
                val cy = node.center.y + gyroTilt.y * gyroShiftPx + animPullY + wavePush.y
                val boxSizeDp = with(density) { (node.radiusPx * 2f).toDp() }
                val leftPx = (cx - node.radiusPx).roundToInt()
                val topPx = (cy - node.radiusPx).roundToInt()
                val touchSlopPx = with(density) { 8.dp.toPx() }

                val startStr = ev.startAt.parseLongDateOrNull()?.formatToTime() ?: ""
                val room = ev.roomNumber?.takeIf { it.isNotBlank() } ?: ev.place?.takeIf { it.isNotBlank() } ?: ""
                val titleText = ev.subjectName ?: ev.title ?: stringResource(R.string.event)
                val firstMark = ev.marks?.firstOrNull()?.value
                val shape = if (customMode) customShape else CircleShape

                Box(
                    modifier = Modifier
                        .offset { IntOffset(leftPx, topPx) }
                        .size(boxSizeDp)
                        .chaosDetachable("lesson_${dayKey}_${ev.id}")
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                ) {
                    if (node.isFocus) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer {
                                    scaleX = 1.13f
                                    scaleY = 1.13f
                                }
                                .border(
                                    width = 1.1.dp,
                                    color = Color.White.copy(alpha = 0.45f),
                                    shape = shape
                                )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(shape)
                            .background(if (customMode) Color(0xFF0A0A0A) else Color(0xFFF6F6F6))
                            .border(
                                width = if (customMode) 1.3.dp else 1.dp,
                                color = Color.White,
                                shape = shape
                            )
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
                                            if (effects.rubberPhysicsEnabled) isDraggingNode = true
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
                                        selectedOriginNorm = Offset(
                                            x = (cx / widthPx).coerceIn(0.1f, 0.9f),
                                            y = (cy / heightPx).coerceIn(0.15f, 0.85f)
                                        )
                                        selectedEvent = ev
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val inkColor = if (customMode) Color.White else Color.Black
                        val subInkColor = if (customMode) Color.White.copy(alpha = 0.68f) else Color.Black.copy(alpha = 0.64f)

                        if (customMode) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                if (lessonLayout.numberSlot.visible && showLessonNumbers) {
                                    Text(
                                        text = node.orderNumber.toString().padStart(2, '0'),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = (9f * lessonLayout.numberSlot.scale).sp
                                        ),
                                        color = subInkColor,
                                        modifier = Modifier.graphicsLayer {
                                            translationX = lessonLayout.numberSlot.offsetX * node.radiusPx * 1.4f
                                            translationY = lessonLayout.numberSlot.offsetY * node.radiusPx * 1.4f
                                        }
                                    )
                                }
                                if (lessonLayout.titleSlot.visible) {
                                    Text(
                                        text = titleText,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = fontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = (11f * lessonLayout.titleSlot.scale).sp
                                        ),
                                        color = inkColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.graphicsLayer {
                                            translationX = lessonLayout.titleSlot.offsetX * node.radiusPx * 1.4f
                                            translationY = lessonLayout.titleSlot.offsetY * node.radiusPx * 1.4f
                                        }
                                    )
                                }
                                if (lessonLayout.roomSlot.visible && room.isNotBlank()) {
                                    Text(
                                        text = "каб. $room",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = fontFamily,
                                            fontSize = (9f * lessonLayout.roomSlot.scale).sp
                                        ),
                                        color = subInkColor,
                                        maxLines = 1,
                                        modifier = Modifier.graphicsLayer {
                                            translationX = lessonLayout.roomSlot.offsetX * node.radiusPx * 1.4f
                                            translationY = lessonLayout.roomSlot.offsetY * node.radiusPx * 1.4f
                                        }
                                    )
                                }
                                if (lessonLayout.timeSlot.visible && startStr.isNotBlank()) {
                                    Text(
                                        text = startStr,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = (9f * lessonLayout.timeSlot.scale).sp
                                        ),
                                        color = subInkColor,
                                        maxLines = 1,
                                        modifier = Modifier.graphicsLayer {
                                            translationX = lessonLayout.timeSlot.offsetX * node.radiusPx * 1.4f
                                            translationY = lessonLayout.timeSlot.offsetY * node.radiusPx * 1.4f
                                        }
                                    )
                                }
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                if (showLessonNumbers) {
                                    Text(
                                        text = node.orderNumber.toString().padStart(2, '0'),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = subInkColor
                                    )
                                }
                                Text(
                                    text = titleText,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = fontFamily,
                                        fontSize = when {
                                            metrics.isWatch && node.isFocus -> 9.5.sp
                                            metrics.isWatch -> 8.5.sp
                                            node.isFocus -> 14.sp
                                            else -> 11.5.sp
                                        },
                                        lineHeight = when {
                                            metrics.isWatch -> 10.sp
                                            node.isFocus -> 16.sp
                                            else -> 13.sp
                                        },
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = inkColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                val meta = listOfNotNull(
                                    startStr.takeIf { it.isNotBlank() },
                                    room.takeIf { it.isNotBlank() }?.let { "каб.$it" }
                                ).joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = if (node.isFocus) 10.sp else 8.5.sp
                                        ),
                                        color = subInkColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    if (!firstMark.isNullOrBlank() && (!customMode || lessonLayout.showHomeworkBadge)) {
                        val isLowMark = firstMark.trim() == "2" || firstMark.trim() == "1"
                        val markTint = if (isLowMark) Color(0xFFE55353) else Color.White
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.Black)
                                .border(1.2.dp, markTint, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = firstMark,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = markTint
                            )
                        }
                    }
                }
                }
            }
        }
    }

    selectedEvent?.let { ev ->
        DropletSpreadOverlay(
            event = ev,
            nowMillis = nowMillis,
            originNormalized = selectedOriginNorm,
            onDismiss = { selectedEvent = null }
        )
    }
}

@Composable
fun ListSchedule(
    dayEvents: List<Event>,
    dayKey: String,
    showLessonNumbers: Boolean,
    showBreaks: Boolean,
    modifier: Modifier = Modifier,
) {
    val customization = LocalAppCustomization.current
    val fontFamily = customization.fontPreset.toFontFamily()
    val soundPlayer = rememberSoundPlayer()
    var selectedEvent by remember { mutableStateOf<Event?>(null) }

    val sortedEvents = remember(dayEvents) {
        dayEvents.sortedBy { it.startAt.parseLongDateOrNull()?.time ?: Long.MAX_VALUE }
    }

    val listMetrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .then(if (listMetrics.isWatch) Modifier.watchRotaryLazyScroll(listState) else Modifier),
        contentPadding = PaddingValues(
            top = 6.dp,
            bottom = if (listMetrics.isWatch) listMetrics.roundBottomPadding + 6.dp else 108.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (listMetrics.isWatch) 6.dp else 8.dp)
    ) {
        itemsIndexed(sortedEvents, key = { idx, ev -> "${dayKey}_${ev.id}_$idx" }) { idx, ev ->
            val startStr = ev.startAt.parseLongDateOrNull()?.formatToTime() ?: ""
            val finishStr = ev.finishAt.parseLongDateOrNull()?.formatToTime() ?: ""
            val room = ev.roomNumber?.takeIf { it.isNotBlank() } ?: ev.place?.takeIf { it.isNotBlank() }
            val firstMark = ev.marks?.firstOrNull()?.value
            val isControl = isControlPresent(ev.control)
            val isMissed = ev.isMissedLesson == true || ev.nonattendanceReasonId != null || ev.absenceReasonId != null
            val isCancelled = ev.cancelled == true
            val isReplaced = ev.replaced == true

            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .chaosDetachable("list_${dayKey}_${ev.id}"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                onClick = {
                    soundPlayer.play(CosmicSound.WaterSpread)
                    selectedEvent = ev
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (showLessonNumbers) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (isCancelled) Color(0xFF2B1010) else Color.White)
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = (idx + 1).toString().padStart(2, '0'),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isCancelled) Color(0xFFE55353) else Color.Black
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = ev.subjectName ?: ev.title ?: stringResource(R.string.event),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (isCancelled) Color.White.copy(alpha = 0.55f) else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = listOfNotNull(
                                "$startStr–$finishStr".takeIf { startStr.isNotBlank() && finishStr.isNotBlank() },
                                room?.let { "каб. $it" }
                            ).joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = Color.White.copy(alpha = 0.62f)
                                )
                            }
                            if (isControl || isMissed || isCancelled || isReplaced) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    if (isControl) {
                                        ListScheduleBadge(text = "КР", danger = true)
                                    }
                                    if (isMissed) {
                                        ListScheduleBadge(text = "Н", danger = true)
                                    }
                                    if (isCancelled) {
                                        ListScheduleBadge(text = "Отменён", danger = true)
                                    }
                                    if (isReplaced) {
                                        ListScheduleBadge(text = "Замена", danger = false)
                                    }
                                }
                            }
                        }
                    }

                    if (!firstMark.isNullOrBlank()) {
                        val isLowMark = firstMark.trim() == "2" || firstMark.trim() == "1"
                        val markTint = if (isLowMark) Color(0xFFE55353) else Color.White
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .border(1.dp, markTint, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = firstMark,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = markTint
                            )
                        }
                    }
                }
            }

            if (showBreaks && idx < sortedEvents.size - 1) {
                val curFinish = ev.finishAt.parseLongDateOrNull()?.time
                val nextStart = sortedEvents[idx + 1].startAt.parseLongDateOrNull()?.time
                if (curFinish != null && nextStart != null && nextStart > curFinish) {
                    val mins = ((nextStart - curFinish) / 60_000L).toInt()
                    if (mins in 1..120) {
                        Text(
                            text = "перемена $mins мин",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = Color.White.copy(alpha = 0.36f),
                            modifier = Modifier.padding(start = 16.dp, top = 2.dp)
                        )
                    }
                }
            }
        }
    }

    selectedEvent?.let { ev ->
        DropletSpreadOverlay(
            event = ev,
            nowMillis = System.currentTimeMillis(),
            originNormalized = null,
            onDismiss = { selectedEvent = null }
        )
    }
}

@Composable
private fun ListScheduleBadge(text: String, danger: Boolean) {
    val accent = if (danger) Color(0xFFE55353) else Color.White.copy(alpha = 0.80f)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (danger) Color(0xFF2B1010) else Color(0xFF141414))
            .border(0.75.dp, accent.copy(alpha = if (danger) 0.9f else 0.35f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.sp
            ),
            color = accent
        )
    }
}

/**
 * Deterministic organic scattered bubble layout (seeded by [dayKey]) with pairwise
 * repulsion relaxation so bubbles are organically distributed (never a rigid ring) and
 * never crash even when widthPx/heightPx is tiny during pager transition frames.
 */
internal fun computeConnectedBubbleNodes(
    events: List<Event>,
    dayKey: String,
    widthPx: Float,
    heightPx: Float,
    focusIndex: Int,
    densityScale: Float,
): List<BubbleLessonNode> {
    if (events.isEmpty() || widthPx < 40f || heightPx < 40f) return emptyList()
    val count = events.size
    val cx = widthPx * 0.5f
    val cy = heightPx * 0.48f

    val maxPossibleR = minOf(widthPx, heightPx) * 0.38f
    val rawBaseR = minOf(widthPx, heightPx) * when {
        count <= 4 -> 0.145f
        count <= 6 -> 0.125f
        else -> 0.105f
    }
    val baseR = safeCoerce(rawBaseR, (24f * densityScale).coerceAtMost(maxPossibleR), maxOf(24f * densityScale, 48f * densityScale).coerceAtMost(maxPossibleR))

    val safeFocus = focusIndex.coerceIn(0, count - 1)
    val rng = Random(dayKey.hashCode().toLong() * 31L + count)

    val radii = FloatArray(count) { idx ->
        if (idx == safeFocus) baseR * 1.18f else baseR * (0.86f + rng.nextFloat() * 0.14f)
    }

    // Initial organic scatter along top-to-bottom progression with random horizontal jitter
    val xs = FloatArray(count)
    val ys = FloatArray(count)
    for (idx in 0 until count) {
        val t = if (count == 1) 0.5f else idx.toFloat() / (count - 1).toFloat()
        val r = radii[idx]
        if (idx == safeFocus) {
            xs[idx] = safeCoerce(cx + (rng.nextFloat() - 0.5f) * widthPx * 0.16f, r + 10f, widthPx - r - 10f)
            ys[idx] = safeCoerce(cy + (rng.nextFloat() - 0.5f) * heightPx * 0.16f, r + 10f, heightPx - r - 10f)
        } else {
            val laneJitter = (if (idx % 2 == 0) -1f else 1f) * (0.14f + rng.nextFloat() * 0.24f) * widthPx
            val rawX = cx + laneJitter
            val rawY = heightPx * (0.12f + t * 0.76f) + (rng.nextFloat() - 0.5f) * heightPx * 0.08f
            xs[idx] = safeCoerce(rawX, r + 10f, widthPx - r - 10f)
            ys[idx] = safeCoerce(rawY, r + 10f, heightPx - r - 10f)
        }
    }

    // 18 relaxation passes to push overlapping bubbles cleanly apart
    val paddingGap = 14f * densityScale
    repeat(18) {
        for (i in 0 until count) {
            for (j in i + 1 until count) {
                val dx = xs[j] - xs[i]
                val dy = ys[j] - ys[i]
                val dist = hypot(dx, dy).coerceAtLeast(0.5f)
                val minDist = radii[i] + radii[j] + paddingGap
                if (dist < minDist) {
                    val push = (minDist - dist) * 0.5f
                    val ux = dx / dist
                    val uy = dy / dist
                    xs[i] -= ux * push
                    ys[i] -= uy * push
                    xs[j] += ux * push
                    ys[j] += uy * push
                }
            }
            val r = radii[i]
            xs[i] = safeCoerce(xs[i], r + 10f, widthPx - r - 10f)
            ys[i] = safeCoerce(ys[i], r + 10f, heightPx - r - 10f)
        }
    }

    return events.mapIndexed { idx, ev ->
        val s = ev.startAt.parseLongDateOrNull()?.time ?: 0L
        val f = ev.finishAt.parseLongDateOrNull()?.time ?: 0L
        BubbleLessonNode(
            event = ev,
            orderNumber = idx + 1,
            center = Offset(xs[idx], ys[idx]),
            radiusPx = radii[idx],
            startMs = s,
            finishMs = f,
            isFocus = idx == safeFocus
        )
    }
}
