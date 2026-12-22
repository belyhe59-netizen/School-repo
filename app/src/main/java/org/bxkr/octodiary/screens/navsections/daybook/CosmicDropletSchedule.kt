package org.bxkr.octodiary.screens.navsections.daybook

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.delay
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.audio.rememberSoundPlayer
import org.bxkr.octodiary.components.MarkComp
import org.bxkr.octodiary.components.WebViewDialog
import org.bxkr.octodiary.formatToTime
import org.bxkr.octodiary.fullName
import org.bxkr.octodiary.getDemoProperty
import org.bxkr.octodiary.getMarkConfig
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.models.lesson2.LessonResponse
import org.bxkr.octodiary.models.localevents.LocalEventsStore
import org.bxkr.octodiary.openUri
import org.bxkr.octodiary.parseLongDate
import org.bxkr.octodiary.parseLongDateOrNull
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassDivider
import org.bxkr.octodiary.ui.cosmic.LiquidGlassIconButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.ui.cosmic.OrganicAppear
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import org.bxkr.octodiary.webViewDialogLive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CosmicDropletDayCanvas(
    dayEvents: List<Event>,
    dayKey: String,
    showLessonNumbers: Boolean,
    showBreaks: Boolean,
) {
    val context = LocalContext.current
    val isDemo = context.isDemo
    val soundPlayer = rememberSoundPlayer()
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(dayKey, isDemo) {
        if (isDemo) {
            // Position clock around mid-day demo lessons so progress wave is clearly visible
            val firstStart = dayEvents.firstOrNull()?.startAt?.parseLongDateOrNull()?.time
            val secondEnd = dayEvents.getOrNull(1)?.finishAt?.parseLongDateOrNull()?.time
            nowMillis = if (firstStart != null && secondEnd != null) {
                (firstStart + secondEnd) / 2L
            } else {
                System.currentTimeMillis()
            }
        } else {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    val nodes = remember(dayKey, dayEvents.size) {
        val seed = dayKey.hashCode().toLong() * 31L + dayEvents.size.toLong() * 7919L
        computeDropletLayout(dayEvents.size, seed)
    }

    var spreadEvent by remember(dayKey) { mutableStateOf<Event?>(null) }

    val planEvents = remember(dayEvents) { dayEvents.filter { it.source == "PLAN" } }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val dropletSizeDp = 166.dp
        val dropletSizePx = with(density) { dropletSizeDp.toPx() }

        val hasLiveLesson = remember(dayEvents, nowMillis) {
            dayEvents.any { ev ->
                val s = ev.startAt.parseLongDateOrNull()?.time ?: return@any false
                val f = ev.finishAt.parseLongDateOrNull()?.time ?: return@any false
                nowMillis in s until f
            }
        }
        val wavePhase = if (hasLiveLesson) {
            val infiniteTransition = rememberInfiniteTransition(label = "droplet_ocean_wave")
            val animatedWave by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = (2.0 * PI).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3600, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "water_wave"
            )
            animatedWave
        } else {
            0.55f
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            dayEvents.forEachIndexed { idx, event ->
                val node = nodes.getOrNull(idx) ?: DropletNode(idx, 0.5f, 0f, 0f, 0f)
                val centerX = (node.normalizedX * maxWidthPx)
                    .coerceIn(dropletSizePx * 0.52f, (maxWidthPx - dropletSizePx * 0.52f).coerceAtLeast(dropletSizePx * 0.52f))
                val leftPx = (centerX - dropletSizePx * 0.5f).coerceAtLeast(0f)

                val entryAnim = remember(dayKey, event.id, idx) { Animatable(0f) }
                LaunchedEffect(dayKey, event.id, idx) {
                    entryAnim.snapTo(0f)
                    delay(idx * 65L)
                    entryAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.68f,
                            stiffness = Spring.StiffnessLow
                        )
                    )
                }

                val startMs = event.startAt.parseLongDateOrNull()?.time ?: 0L
                val finishMs = event.finishAt.parseLongDateOrNull()?.time ?: 0L
                val progress = computeLessonProgress(startMs, finishMs, nowMillis)
                val lessonNumber = planEvents.indexOf(event) + 1

                val appearProgress = entryAnim.value
                val scatterX = (1f - appearProgress) * node.entryOffsetX * (maxWidthPx * 0.55f)
                val scatterY = (1f - appearProgress) * node.entryOffsetY * 260f
                val floatY = if (hasLiveLesson) sin(wavePhase + node.wobblePhase) * 3.5f else 0f

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(dropletSizeDp),
                ) {
                    WaterDropletLessonNode(
                        event = event,
                        lessonNumber = if (showLessonNumbers && lessonNumber > 0) lessonNumber else null,
                        progress = progress,
                        wavePhase = wavePhase + node.wobblePhase,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (leftPx + scatterX).roundToInt(),
                                    (scatterY + floatY).roundToInt()
                                )
                            }
                            .size(dropletSizeDp)
                            .graphicsLayer {
                                alpha = appearProgress.coerceIn(0f, 1f)
                                val s = 0.45f + 0.55f * appearProgress
                                scaleX = s
                                scaleY = s
                            },
                        onClick = {
                            soundPlayer.play(CosmicSound.WaterSpread)
                            spreadEvent = event
                        }
                    )
                }

                if (idx < dayEvents.lastIndex) {
                    val nextNode = nodes[idx + 1]
                    val nextCenterX = (nextNode.normalizedX * maxWidthPx)
                        .coerceIn(dropletSizePx * 0.52f, (maxWidthPx - dropletSizePx * 0.52f).coerceAtLeast(dropletSizePx * 0.52f))
                    val nextStartMs = dayEvents[idx + 1].startAt.parseLongDateOrNull()?.time ?: 0L
                    val breakInfo = computeBreakInfo(finishMs, nextStartMs, nowMillis)
                    if (showBreaks || breakInfo != null) {
                        BreakThreadConnector(
                            startX = centerX,
                            endX = nextCenterX,
                            breakInfo = breakInfo,
                            wavePhase = wavePhase,
                            widthPx = maxWidthPx
                        )
                    } else {
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }

            Spacer(Modifier.height(110.dp))
        }
    }

    val activeSpread = spreadEvent
    if (activeSpread != null) {
        DropletSpreadOverlay(
            event = activeSpread,
            nowMillis = nowMillis,
            onDismiss = {
                soundPlayer.play(CosmicSound.WaterDrop)
                spreadEvent = null
            }
        )
    }
}

@Composable
private fun WaterDropletLessonNode(
    event: Event,
    lessonNumber: Int?,
    progress: Float,
    wavePhase: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val glow = LocalAmoledGlow.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleAnim by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "droplet_tap_squeeze"
    )

    val isLive = progress > 0f && progress < 1f
    val isDone = progress >= 1f
    val isPersonal = event.authorId == "local"
    val accent = when {
        isPersonal -> glow.tertiaryGlow
        isLive -> glow.waterSurface
        isDone -> glow.secondaryGlow.copy(alpha = 0.85f)
        else -> glow.primaryGlow
    }

    val dropletPath = remember { Path() }
    val fillWavePath = remember { Path() }

    val startTime = remember(event.startAt) { event.startAt.parseLongDateOrNull()?.formatToTime() ?: "--:--" }
    val finishTime = remember(event.finishAt) { event.finishAt.parseLongDateOrNull()?.formatToTime() ?: "--:--" }
    val title = event.subjectName ?: event.title ?: stringResource(R.string.event)
    val cabinet = event.roomNumber ?: event.place ?: event.roomName
    val markValue = event.marks?.firstOrNull()?.value

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scaleAnim
                scaleY = scaleAnim
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            // Sculpted Apple-liquid water droplet path (teardrop crown + spherical meniscus belly)
            dropletPath.reset()
            dropletPath.moveTo(w * 0.50f, h * 0.04f)
            dropletPath.cubicTo(
                w * 0.72f, h * 0.24f,
                w * 0.95f, h * 0.45f,
                w * 0.93f, h * 0.66f
            )
            dropletPath.cubicTo(
                w * 0.91f, h * 0.88f,
                w * 0.73f, h * 0.96f,
                w * 0.50f, h * 0.96f
            )
            dropletPath.cubicTo(
                w * 0.27f, h * 0.96f,
                w * 0.09f, h * 0.88f,
                w * 0.07f, h * 0.66f
            )
            dropletPath.cubicTo(
                w * 0.05f, h * 0.45f,
                w * 0.28f, h * 0.24f,
                w * 0.50f, h * 0.04f
            )
            dropletPath.close()

            // Outer soft bioluminescent aura
            val auraRadius = (w * 0.54f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (isLive) 0.26f else 0.11f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.60f),
                    radius = auraRadius
                ),
                radius = auraRadius,
                center = Offset(w * 0.5f, h * 0.60f)
            )

            // Interior obsidian water-glass fill + live animated water progress wave
            clipPath(dropletPath) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xE80A111C),
                            Color(0xF503060B)
                        )
                    )
                )

                if (progress > 0f) {
                    val fillTopY = h * (0.96f - progress.coerceIn(0f, 1f) * 0.88f)
                    fillWavePath.reset()
                    fillWavePath.moveTo(0f, h)
                    fillWavePath.lineTo(0f, fillTopY)
                    val segments = 16
                    for (s in 1..segments) {
                        val tNorm = s / segments.toFloat()
                        val x = w * tNorm
                        val amp = if (isLive) 6.5f else 2.0f
                        val y = fillTopY + sin(wavePhase + tNorm * 2.4f * PI.toFloat()) * amp +
                            cos(wavePhase * 1.4f - tNorm * 3.1f) * (amp * 0.45f)
                        fillWavePath.lineTo(x, y)
                    }
                    fillWavePath.lineTo(w, h)
                    fillWavePath.close()

                    drawPath(
                        path = fillWavePath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accent.copy(alpha = if (isLive) 0.52f else 0.34f),
                                glow.waterDeep.copy(alpha = if (isLive) 0.78f else 0.55f)
                            ),
                            startY = fillTopY - 8f,
                            endY = h
                        )
                    )

                    // Bright meniscus water line
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (isLive) 0.72f else 0.35f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(w * 0.14f, fillTopY),
                        end = Offset(w * 0.86f, fillTopY),
                        strokeWidth = if (isLive) 2.2f else 1.3f,
                        cap = StrokeCap.Round
                    )
                }

                // Specular glass crescent at upper left of droplet
                drawOval(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f),
                            Color.Transparent
                        )
                    ),
                    topLeft = Offset(w * 0.22f, h * 0.30f),
                    size = androidx.compose.ui.geometry.Size(w * 0.20f, h * 0.14f)
                )
            }

            // Liquid glass specular edge stroke
            drawPath(
                path = dropletPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isLive) 0.72f else 0.44f),
                        accent.copy(alpha = if (isLive) 0.65f else 0.30f),
                        Color.White.copy(alpha = 0.12f)
                    ),
                    start = Offset(w * 0.2f, 0f),
                    end = Offset(w * 0.85f, h)
                ),
                style = Stroke(width = if (isLive) 2.4f else 1.5f)
            )
        }

        // Content centered comfortably inside the droplet belly
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 34.dp, bottom = 14.dp, start = 18.dp, end = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (lessonNumber != null) {
                    Text(
                        text = "#$lessonNumber",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (isLive) {
                    Text(
                        text = "${(progress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!markValue.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = markValue,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(3.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 13.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (event.isAllDay == true) stringResource(R.string.all_day) else "$startTime–$finishTime",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1
            )
            if (!cabinet.isNullOrBlank()) {
                Text(
                    text = cabinet,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = accent.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BreakThreadConnector(
    startX: Float,
    endX: Float,
    breakInfo: BreakInfo?,
    wavePhase: Float,
    widthPx: Float,
) {
    val glow = LocalAmoledGlow.current
    val isActive = breakInfo?.isActive == true
    val threadColor = if (isActive) glow.waterSurface else glow.primaryGlow.copy(alpha = 0.42f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val h = size.height
            val sx = startX.coerceIn(24f, (size.width - 24f).coerceAtLeast(24f))
            val ex = endX.coerceIn(24f, (size.width - 24f).coerceAtLeast(24f))
            val path = Path().apply {
                moveTo(sx, 0f)
                cubicTo(
                    sx, h * 0.48f,
                    ex, h * 0.52f,
                    ex, h
                )
            }
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        threadColor.copy(alpha = if (isActive) 0.95f else 0.55f),
                        glow.secondaryGlow.copy(alpha = if (isActive) 0.85f else 0.35f)
                    )
                ),
                style = Stroke(
                    width = if (isActive) 3.0f else 1.8f,
                    cap = StrokeCap.Round,
                    pathEffect = if (isActive) null else PathEffect.dashPathEffect(floatArrayOf(10f, 8f), wavePhase * 6f)
                )
            )
            // Flowing liquid bead traveling down the thread
            val u = (wavePhase / (2f * PI.toFloat())).coerceIn(0f, 1f)
            val bx = sx + (ex - sx) * u
            val by = h * u
            drawCircle(
                color = if (isActive) Color.White else glow.primaryGlow.copy(alpha = 0.7f),
                radius = if (isActive) 4.2f else 2.6f,
                center = Offset(bx, by)
            )
        }

        if (breakInfo != null) {
            val label = if (breakInfo.isActive) {
                stringResource(
                    R.string.break_active_countdown_t,
                    breakInfo.durationMinutes,
                    formatRemainingBreakShort(breakInfo.remainingSeconds)
                )
            } else {
                stringResource(R.string.break_duration_t, breakInfo.durationMinutes)
            }
            LiquidGlassPill(
                selected = breakInfo.isActive,
                accentGlow = if (breakInfo.isActive) glow.waterSurface else glow.primaryGlow,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                onClick = null
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = if (breakInfo.isActive) Color.White else Color.White.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DropletSpreadOverlay(
    event: Event,
    nowMillis: Long,
    originNormalized: Offset? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val glow = LocalAmoledGlow.current
    val soundPlayer = rememberSoundPlayer()
    val markConfig = getMarkConfig()
    val effects = org.bxkr.octodiary.LocalAppCustomization.current.effects

    val expandAnim = remember(event.id) { Animatable(if (effects.windowAnimationsEnabled) 0f else 1f) }
    LaunchedEffect(event.id, effects.windowAnimationsEnabled) {
        if (effects.windowAnimationsEnabled) {
            expandAnim.snapTo(0f)
            expandAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        } else {
            expandAnim.snapTo(1f)
        }
    }

    var lessonInfo by remember(event.id) { mutableStateOf<LessonResponse?>(null) }
    var isLoading by remember(event.id) { mutableStateOf(event.source == "PLAN") }
    var loadError by remember(event.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(event.id) {
        if (event.source == "PLAN") {
            isLoading = true
            loadError = null
            if (context.isDemo) {
                lessonInfo = context.getDemoProperty(R.raw.demo_lesson_info)
                isLoading = false
            } else {
                DataService.getLessonInfo(
                    lessonId = event.id,
                    errorListener = { err ->
                        loadError = err
                        isLoading = false
                    }
                ) {
                    lessonInfo = it
                    isLoading = false
                }
            }
        } else {
            isLoading = false
        }
    }

    val ripplePhase = 0.65f

    val puddlePath = remember { Path() }
    val subjectTitle = lessonInfo?.subjectName ?: event.subjectName ?: event.title ?: stringResource(R.string.event)
    val startMs = event.startAt.parseLongDateOrNull()?.time ?: 0L
    val finishMs = event.finishAt.parseLongDateOrNull()?.time ?: 0L
    val progress = computeLessonProgress(startMs, finishMs, nowMillis)
    val startTime = event.startAt.parseLongDateOrNull()?.formatToTime() ?: ""
    val finishTime = event.finishAt.parseLongDateOrNull()?.formatToTime() ?: ""

    val fallbackTeacher = remember(event.subjectName) {
        if (DataService.hasSchoolInfo) {
            DataService.schoolInfo.teachers.firstOrNull { t ->
                t.subjectNames.any { it.equals(event.subjectName, ignoreCase = true) }
            }?.let { fullName(it.lastName, it.firstName, it.middleName) }
        } else null
    }
    val teacherName = lessonInfo?.teacher?.let { fullName(it.lastName, it.firstName, it.middleName) }
        ?: fallbackTeacher
    val cabinet = lessonInfo?.roomNumber ?: event.roomNumber ?: event.place ?: event.roomName
    val building = lessonInfo?.buildingName ?: event.buildingName
    val watchMetrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        if (watchMetrics.isWatch) {
            org.bxkr.octodiary.watch.WatchFullScreenModal(
                title = subjectTitle,
                onDismiss = onDismiss
            ) {
                val watchScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            with(org.bxkr.octodiary.watch.WatchScrollExt) {
                                Modifier.rotaryVertical(watchScroll)
                            }
                        )
                        .verticalScroll(watchScroll)
                        .padding(
                            top = watchMetrics.roundTopPadding + 4.dp,
                            bottom = watchMetrics.roundBottomPadding,
                            start = 12.dp,
                            end = 12.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "$startTime – $finishTime",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Text(
                        text = subjectTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    val watchMissed = event.isMissedLesson == true || event.nonattendanceReasonId != null || event.absenceReasonId != null
                    val watchControl = isControlPresent(event.control)
                    if (watchMissed || watchControl || event.cancelled == true || event.replaced == true) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (watchMissed) {
                                Text("Пропуск урока", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE55353), fontWeight = FontWeight.SemiBold)
                            }
                            if (watchControl) {
                                Text("Контрольная", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE55353), fontWeight = FontWeight.SemiBold)
                            }
                            if (event.cancelled == true) {
                                Text("Отменён", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE55353))
                            }
                            if (event.replaced == true) {
                                Text("Замена", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                            }
                        }
                    }
                    val watchTopic = lessonInfo?.details?.lessonTopic?.trim()?.takeIf { it.isNotBlank() }
                        ?: (lessonInfo?.details?.theme?.title as? String)?.trim()?.takeIf { it.isNotBlank() }
                        ?: event.lessonTheme?.trim()?.takeIf { it.isNotBlank() }
                    if (!watchTopic.isNullOrBlank()) {
                        Text(
                            text = "Тема: $watchTopic",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                    if (!cabinet.isNullOrBlank()) {
                        Text(
                            text = "Кабинет: $cabinet${building?.let { " · $it" }.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    if (!teacherName.isNullOrBlank()) {
                        Text(
                            text = teacherName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                    val hwList = lessonInfo?.lessonHomeworks.orEmpty()
                    if (hwList.isNotEmpty()) {
                        LiquidGlassDivider()
                        hwList.forEach { hw ->
                            if (hw.homework.isNotBlank()) {
                                Text(
                                    text = "ДЗ: ${hw.homework}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.90f)
                                )
                            }
                        }
                    }
                    if (event.marks?.isNotEmpty() == true) {
                        Text(
                            text = "Оценки: ${event.marks.joinToString(", ") { it.value }}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                    org.bxkr.octodiary.ui.cosmic.LiquidGlassPill(
                        selected = true,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        onClick = {
                            onDismiss()
                            org.bxkr.octodiary.modalBottomSheetContentLive.value = {
                                org.bxkr.octodiary.components.FocusTimerSheet(linkedTitle = subjectTitle)
                            }
                            org.bxkr.octodiary.modalBottomSheetStateLive.postValue(true)
                        }
                    ) {
                        Text("Фокус на урок", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            return@Dialog
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.82f * expandAnim.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 16.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .imePadding()
                    .graphicsLayer {
                        val p = expandAnim.value
                        val ox = ((originNormalized?.x ?: 0.5f) - 0.5f) * size.width * 0.75f
                        val oy = ((originNormalized?.y ?: 0.5f) - 0.5f) * size.height * 0.75f
                        translationX = ox * (1f - p)
                        translationY = oy * (1f - p)
                        scaleX = 0.16f + 0.84f * p
                        scaleY = 0.12f + 0.88f * p
                        alpha = p.coerceIn(0f, 1f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                // Organic melted liquid glass puddle backdrop + wavering rim
                Canvas(modifier = Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    if (w <= 1f || h <= 1f) return@Canvas

                    puddlePath.reset()
                    val pad = 4f
                    val corner = 56f
                    val waveAmp = 5.5f
                    val topY = pad + sin(ripplePhase) * waveAmp
                    val bottomY = h - pad + cos(ripplePhase * 1.1f) * waveAmp
                    puddlePath.addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            rect = Rect(pad, topY.coerceAtLeast(2f), w - pad, bottomY.coerceAtMost(h - 2f)),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner, corner)
                        )
                    )
                    drawPath(
                        path = puddlePath,
                        color = Color(0xF5070707)
                    )
                    drawPath(
                        path = puddlePath,
                        color = Color.White.copy(alpha = 0.28f),
                        style = Stroke(width = 2.0f)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.WaterDrop,
                                    contentDescription = null,
                                    tint = glow.waterSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$startTime – $finishTime",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glow.waterSurface
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            KineticLetterText(
                                text = subjectTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                triggerKey = event.id
                            )
                        }
                        LiquidGlassIconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
                        }
                    }

                    // Status badges: missed lesson, control work, cancelled, replaced
                    val isMissedLesson = event.isMissedLesson == true || event.nonattendanceReasonId != null || event.absenceReasonId != null
                    val isControlWork = isControlPresent(event.control)
                    val isCancelled = event.cancelled == true
                    val isReplaced = event.replaced == true
                    if (isMissedLesson || isControlWork || isCancelled || isReplaced) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isMissedLesson) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF2B1010))
                                        .border(1.dp, Color(0xFFE55353), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Пропуск урока",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFE55353)
                                    )
                                }
                            }
                            if (isControlWork) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF2B1010))
                                        .border(1.dp, Color(0xFFE55353), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Контрольная работа",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFE55353)
                                    )
                                }
                            }
                            if (isCancelled) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF2B1010))
                                        .border(1.dp, Color(0xFFE55353), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Урок отменён",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFE55353)
                                    )
                                }
                            }
                            if (isReplaced) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF141414))
                                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Замена",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }

                    // Live progress bar inside spread puddle
                    if (event.isAllDay != true) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = glow.waterSurface,
                                trackColor = Color.White.copy(alpha = 0.10f)
                            )
                            val statusText = when {
                                progress <= 0f -> stringResource(R.string.lesson_upcoming_status)
                                progress >= 1f -> stringResource(R.string.lesson_finished_status)
                                else -> {
                                    val minsLeft = ((finishMs - nowMillis) / 60_000L).coerceAtLeast(1L)
                                    stringResource(R.string.lesson_progress_t, (progress * 100).roundToInt(), minsLeft)
                                }
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }

                    LiquidGlassDivider()

                    // Teacher & Cabinet details
                    OrganicAppear(visible = true, index = 1) {
                        LiquidGlassCard(
                            contentPadding = PaddingValues(14.dp),
                            accentGlow = glow.secondaryGlow
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!teacherName.isNullOrBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = glow.primaryGlow,
                                            modifier = Modifier
                                                .padding(end = 10.dp)
                                                .size(18.dp)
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
                                            contentDescription = null,
                                            tint = glow.secondaryGlow,
                                            modifier = Modifier
                                                .padding(end = 10.dp)
                                                .size(18.dp)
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
                                if (isLoading) {
                                    org.bxkr.octodiary.ui.cosmic.InlineLoadingIndicator(
                                        label = "Loading",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp)
                                    )
                                }
                                val lessonTopic = lessonInfo?.details?.lessonTopic?.trim()?.takeIf { it.isNotBlank() }
                                val themeText = (lessonInfo?.details?.theme?.title as? String)?.trim()?.takeIf { it.isNotBlank() }
                                    ?: event.lessonTheme?.trim()?.takeIf { it.isNotBlank() }
                                if (!lessonTopic.isNullOrBlank()) {
                                    Row(verticalAlignment = Alignment.Top) {
                                        Icon(
                                            Icons.Rounded.School,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.78f),
                                            modifier = Modifier
                                                .padding(end = 10.dp, top = 2.dp)
                                                .size(18.dp)
                                        )
                                        Text(
                                            text = "${stringResource(R.string.lesson_topic)}: $lessonTopic",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.90f)
                                        )
                                    }
                                }
                                if (!themeText.isNullOrBlank() && themeText != lessonTopic) {
                                    Row(verticalAlignment = Alignment.Top) {
                                        Icon(
                                            Icons.Rounded.School,
                                            contentDescription = null,
                                            tint = glow.tertiaryGlow,
                                            modifier = Modifier
                                                .padding(end = 10.dp, top = 2.dp)
                                                .size(18.dp)
                                        )
                                        Text(
                                            text = themeText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.78f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Lesson additional materials from lessonInfo.details
                    val lessonAdditionalMaterials = lessonInfo?.details?.additionalMaterials.orEmpty()
                    if (lessonAdditionalMaterials.isNotEmpty()) {
                        OrganicAppear(visible = true, index = 2) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.lesson_materials),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.80f)
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    lessonAdditionalMaterials.forEach { mat ->
                                        val matTitle = (mat.title as? String)?.takeIf { it.isNotBlank() }
                                            ?: mat.typeName.ifBlank { stringResource(R.string.lesson_materials) }
                                        LiquidGlassPill(
                                            selected = false,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                            onClick = {
                                                val directUrl = mat.urls.firstNotNullOfOrNull { raw ->
                                                    when (raw) {
                                                        is String -> raw.takeIf { it.startsWith("http") }
                                                        is Map<*, *> -> raw["url"]?.toString()?.takeIf { it.startsWith("http") }
                                                        else -> null
                                                    }
                                                }
                                                if (!directUrl.isNullOrBlank()) {
                                                    context.openUri(directUrl)
                                                } else {
                                                    Toast.makeText(context, matTitle, Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.MenuBook, null, Modifier.size(14.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = matTitle,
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

                    // Marks section
                    val lessonMarks = lessonInfo?.marks?.takeIf { it.isNotEmpty() } ?: event.marks.orEmpty()
                    if (lessonMarks.isNotEmpty()) {
                        OrganicAppear(visible = true, index = 2) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.marks),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glow.primaryGlow
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    lessonMarks.forEach { mark ->
                                        MarkComp(
                                            mark = mark,
                                            subjectId = lessonInfo?.subjectId ?: event.subjectId ?: 0L,
                                            markConfig = markConfig
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Homework & materials section
                    val hwEntries = lessonInfo?.lessonHomeworks.orEmpty()
                    val fallbackHw = event.homework?.entries.orEmpty()
                    if (hwEntries.isNotEmpty() || fallbackHw.isNotEmpty() || !event.description.isNullOrBlank()) {
                        OrganicAppear(visible = true, index = 3) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.homework),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glow.secondaryGlow
                                )

                                hwEntries.forEach { hw ->
                                    LiquidGlassCard(
                                        accentGlow = glow.primaryGlow,
                                        onClick = {
                                            clipboard.setText(AnnotatedString(hw.homework))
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
                                                text = hw.homework,
                                                style = MaterialTheme.typography.bodyMedium,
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
                                        org.bxkr.octodiary.components.GdzQuickPillsRow(
                                            subjectName = lessonInfo?.subjectName ?: event.subjectName,
                                            homeworkText = hw.homework,
                                            maxInlineTasks = 4,
                                            showCatalogWhenNoNumbers = true
                                        )
                                        if (hw.additionalMaterials.isNotEmpty()) {
                                            Spacer(Modifier.height(10.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                hw.additionalMaterials.forEach { mat ->
                                                    LiquidGlassPill(
                                                        selected = true,
                                                        onClick = {
                                                            if (mat.type == "attachments" || context.isDemo) {
                                                                val link = mat.urls.firstOrNull { it.type == "file_link" }?.url
                                                                    ?: mat.urls.firstOrNull()?.url
                                                                if (!link.isNullOrBlank()) context.openUri(link)
                                                            } else {
                                                                DataService.getLaunchUrl(
                                                                    homeworkId = hw.homeworkEntryId,
                                                                    materialId = mat.uuid ?: "",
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
                                                            mat.icon,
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

                                if (hwEntries.isEmpty() && fallbackHw.isNotEmpty()) {
                                    fallbackHw.forEach { entry ->
                                        LiquidGlassCard(
                                            accentGlow = glow.primaryGlow,
                                            onClick = {
                                                clipboard.setText(AnnotatedString(entry.description))
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.copied_to_clipboard),
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        ) {
                                            Text(
                                                text = entry.description,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White
                                            )
                                            org.bxkr.octodiary.components.GdzQuickPillsRow(
                                                subjectName = lessonInfo?.subjectName ?: event.subjectName,
                                                homeworkText = entry.description,
                                                maxInlineTasks = 4,
                                                showCatalogWhenNoNumbers = true
                                            )
                                        }
                                    }
                                }

                                if (!event.description.isNullOrBlank()) {
                                    LiquidGlassCard {
                                        Text(
                                            text = event.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.9f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!event.conferenceLink.isNullOrBlank()) {
                        LiquidGlassPill(
                            selected = true,
                            onClick = { context.openUri(event.conferenceLink) }
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.connect_to_lesson))
                        }
                    }

                    if (event.authorId == "local" && !event.sourceId.isNullOrBlank()) {
                        LiquidGlassPill(
                            accentGlow = MaterialTheme.colorScheme.error,
                            onClick = {
                                LocalEventsStore.delete(context, event.sourceId)
                                updatedScheduleLive.postValue(updatedScheduleLive.value?.not() ?: true)
                                soundPlayer.play(CosmicSound.WaterDrop)
                                onDismiss()
                            }
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    // Private local note for this lesson
                    run {
                        val noteKey = "lesson:${event.id}"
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
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (!loadError.isNullOrBlank() && lessonInfo == null && teacherName == null) {
                        Text(
                            text = loadError!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}
