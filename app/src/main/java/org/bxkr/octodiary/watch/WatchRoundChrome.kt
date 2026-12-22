package org.bxkr.octodiary.watch

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.NavSection
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.DraggableLiquidGlassBar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

const val WATCH_TOP_CAPSULE_MAX_WIDTH_DP = 100f
const val WATCH_TOP_CAPSULE_HEIGHT_DP = 24f
const val WATCH_TOP_CAPSULE_MARGIN_DP = 9f

const val WATCH_BOTTOM_DOCK_WIDTH_DP = 116f
const val WATCH_BOTTOM_DOCK_HEIGHT_DP = 30f
const val WATCH_BOTTOM_DOCK_MARGIN_DP = 11f

/**
 * Pure chord geometry helper: computes the maximum safe stadium-capsule width (in dp)
 * that fits strictly inside a round watch bezel of diameter [watchDiameterDp]
 * at [verticalMarginDp] from the top or bottom edge, with endcap radius = [capsuleHeightDp] / 2.
 */
fun computeMaxCapsuleWidthInRoundWatch(
    watchDiameterDp: Float,
    capsuleHeightDp: Float,
    verticalMarginDp: Float,
    safetyMarginDp: Float = 1.0f,
): Float {
    if (watchDiameterDp <= 0f || capsuleHeightDp <= 0f || verticalMarginDp < 0f) return 0f
    val outerRadius = (watchDiameterDp / 2f) - safetyMarginDp.coerceAtLeast(0f)
    val endcapRadius = capsuleHeightDp / 2f
    val effectiveRadius = outerRadius - endcapRadius
    if (effectiveRadius <= 0f) return 0f
    val dy = abs((watchDiameterDp / 2f) - verticalMarginDp - endcapRadius)
    if (dy >= effectiveRadius) return 0f
    val maxDx = sqrt((effectiveRadius * effectiveRadius) - (dy * dy))
    return (2f * (maxDx + endcapRadius)).coerceAtLeast(capsuleHeightDp)
}

/**
 * Pure chord geometry helper: computes minimum left/right horizontal inset (in dp)
 * required so a rectangular card starting at [distanceFromEdgeDp] from the top/bottom
 * edge never clips the circular screen perimeter.
 */
fun computeRoundSafeHorizontalInsetDp(
    watchDiameterDp: Float,
    distanceFromEdgeDp: Float,
    safetyMarginDp: Float = 4f,
): Float {
    if (watchDiameterDp <= 0f) return safetyMarginDp.coerceAtLeast(0f)
    val r = watchDiameterDp / 2f
    val y = (r - distanceFromEdgeDp.coerceAtLeast(0f)).coerceIn(0f, r)
    val halfChord = sqrt(((r * r) - (y * y)).coerceAtLeast(0f))
    return ((r - halfChord) + safetyMarginDp.coerceAtLeast(0f)).coerceIn(0f, r)
}

/**
 * 60 monochrome dial ticks around the round Xiaomi Watch 2 perimeter.
 * Pure visual bezel accent; never intercepts touch events.
 */
@Composable
fun WatchBezelTicksOverlay(
    modifier: Modifier = Modifier,
    ambientDim: Boolean = false,
    activeTickIndex: Int? = null,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = min(cx, cy) - 2.dp.toPx()
        val minorLen = 2.dp.toPx()
        val majorLen = 4.2.dp.toPx()
        val activeLen = 5.6.dp.toPx()
        val minorStroke = 0.8.dp.toPx()
        val majorStroke = 1.25.dp.toPx()
        val majorAlpha = if (ambientDim) 0.14f else 0.24f
        val minorAlpha = if (ambientDim) 0.05f else 0.10f

        for (i in 0 until 60) {
            val isActive = activeTickIndex != null && ((activeTickIndex % 60 + 60) % 60 == i)
            val isMajor = i % 5 == 0
            val angleRad = ((i * 6.0) - 90.0) * (PI / 180.0)
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()
            val len = when {
                isActive -> activeLen
                isMajor -> majorLen
                else -> minorLen
            }
            val innerR = outerR - len
            val tickColor = when {
                isActive -> Color.White.copy(alpha = if (ambientDim) 0.55f else 0.92f)
                isMajor -> Color.White.copy(alpha = majorAlpha)
                else -> Color.White.copy(alpha = minorAlpha)
            }
            drawLine(
                color = tickColor,
                start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                strokeWidth = if (isActive || isMajor) majorStroke else minorStroke,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Compact top header capsule designed to stay completely inside the upper circular chord
 * of a 466x466px (225dp-233dp) round AMOLED watch screen.
 * Optionally supports tapping the title area via [onTitleClick] (e.g., to launch [WatchQuickToolsModal]).
 */
@Composable
fun WatchTopArcHeader(
    title: String,
    focusTimeText: String?,
    onFocusClick: () -> Unit,
    actionIcon: ImageVector?,
    actionContentDescription: String?,
    onActionClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onTitleClick: (() -> Unit)? = null,
) {
    val metrics = LocalAdaptiveMetrics.current
    val diameterDp = min(metrics.widthDp, metrics.heightDp).toFloat().coerceAtLeast(180f)
    val safeMaxWidthDp = remember(diameterDp, metrics.isRound) {
        if (!metrics.isRound) {
            WATCH_TOP_CAPSULE_MAX_WIDTH_DP
        } else {
            val chordLimit = computeMaxCapsuleWidthInRoundWatch(
                watchDiameterDp = diameterDp,
                capsuleHeightDp = WATCH_TOP_CAPSULE_HEIGHT_DP,
                verticalMarginDp = WATCH_TOP_CAPSULE_MARGIN_DP,
                safetyMarginDp = 1.0f
            )
            min(WATCH_TOP_CAPSULE_MAX_WIDTH_DP, chordLimit).coerceAtLeast(68f)
        }
    }

    Row(
        modifier = modifier
            .padding(top = WATCH_TOP_CAPSULE_MARGIN_DP.dp)
            .widthIn(max = safeMaxWidthDp.dp)
            .height(WATCH_TOP_CAPSULE_HEIGHT_DP.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xE6080808))
            .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (!focusTimeText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .clickable(onClick = onFocusClick)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = focusTimeText,
                    color = Color.Black,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(50))
                    .then(
                        if (onTitleClick != null) Modifier.clickable(onClick = onTitleClick) else Modifier
                    )
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (onTitleClick != null) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.78f))
                    )
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (actionIcon != null && onActionClick != null) {
            Spacer(Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onActionClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = actionContentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

/**
 * Compact bottom stadium dock sized strictly inside the 225dp-233dp round watch chord
 * (`116dp x 30dp`, corner radius `15dp`, `11dp` from bottom edge, auto-clamped for smaller watches).
 */
@Composable
fun WatchBottomArcDock(
    sections: List<NavSection>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (sections.isEmpty()) return
    val metrics = LocalAdaptiveMetrics.current
    val diameterDp = min(metrics.widthDp, metrics.heightDp).toFloat().coerceAtLeast(180f)
    val safeDockWidthDp = remember(diameterDp, metrics.isRound) {
        if (!metrics.isRound) {
            WATCH_BOTTOM_DOCK_WIDTH_DP
        } else {
            val chordLimit = computeMaxCapsuleWidthInRoundWatch(
                watchDiameterDp = diameterDp,
                capsuleHeightDp = WATCH_BOTTOM_DOCK_HEIGHT_DP,
                verticalMarginDp = WATCH_BOTTOM_DOCK_MARGIN_DP,
                safetyMarginDp = 0.5f
            )
            min(WATCH_BOTTOM_DOCK_WIDTH_DP, chordLimit).coerceAtLeast(88f)
        }
    }

    Box(
        modifier = modifier
            .padding(bottom = WATCH_BOTTOM_DOCK_MARGIN_DP.dp),
        contentAlignment = Alignment.Center
    ) {
        DraggableLiquidGlassBar(
            itemCount = sections.size,
            selectedIndex = selectedIndex.coerceIn(0, (sections.size - 1).coerceAtLeast(0)),
            onSelect = onSelect,
            modifier = Modifier.width(safeDockWidthDp.dp),
            barHeight = WATCH_BOTTOM_DOCK_HEIGHT_DP.dp,
            cornerRadius = (WATCH_BOTTOM_DOCK_HEIGHT_DP / 2f).dp
        ) { idx, _, lensProximity ->
            val section = sections[idx]
            val itemScale = 0.90f + 0.14f * lensProximity
            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = itemScale
                    scaleY = itemScale
                },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = section.icon,
                    contentDescription = stringResource(id = section.title),
                    tint = Color.White.copy(alpha = 0.50f + 0.50f * lensProximity),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Round-safe full-screen modal container for watch dialogs and bottom sheets,
 * replacing awkward rectangular Android Dialogs and ModalBottomSheets on a circular screen.
 * Absorbs pointer clicks on the true-black backdrop so underlying views are never tapped accidentally.
 */
@Composable
fun WatchFullScreenModal(
    title: String? = null,
    onDismiss: () -> Unit,
    showBezelTicks: Boolean = false,
    ambientDim: Boolean = false,
    content: @Composable () -> Unit,
) {
    val metrics = LocalAdaptiveMetrics.current
    val diameterDp = min(metrics.widthDp, metrics.heightDp).toFloat().coerceAtLeast(180f)
    val safeMaxWidthDp = remember(diameterDp, metrics.isRound) {
        if (!metrics.isRound) {
            WATCH_TOP_CAPSULE_MAX_WIDTH_DP
        } else {
            val chordLimit = computeMaxCapsuleWidthInRoundWatch(
                watchDiameterDp = diameterDp,
                capsuleHeightDp = WATCH_TOP_CAPSULE_HEIGHT_DP,
                verticalMarginDp = WATCH_TOP_CAPSULE_MARGIN_DP,
                safetyMarginDp = 1.0f
            )
            min(WATCH_TOP_CAPSULE_MAX_WIDTH_DP, chordLimit).coerceAtLeast(68f)
        }
    }
    val backdropInteraction = remember { MutableInteractionSource() }

    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = {}
            )
    ) {
        content()

        if (showBezelTicks && metrics.isRound) {
            WatchBezelTicksOverlay(ambientDim = ambientDim)
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = WATCH_TOP_CAPSULE_MARGIN_DP.dp)
                .widthIn(max = safeMaxWidthDp.dp)
                .height(WATCH_TOP_CAPSULE_HEIGHT_DP.dp)
                .clip(RoundedCornerShape(50))
                .background(if (ambientDim) Color(0xCC060606) else Color(0xF0121212))
                .border(
                    0.75.dp,
                    Color.White.copy(alpha = if (ambientDim) 0.14f else 0.28f),
                    RoundedCornerShape(50)
                )
                .clickable(onClick = onDismiss)
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Закрыть",
                tint = Color.White.copy(alpha = if (ambientDim) 0.55f else 1f),
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = title ?: "Закрыть",
                color = Color.White.copy(alpha = if (ambientDim) 0.55f else 1f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}

/**
 * Convenience object for applying rotary scroll from files that prefer qualified calls.
 */
object WatchScrollExt {
    fun Modifier.rotaryVertical(scrollState: ScrollState): Modifier = this.watchRotaryScroll(scrollState)
}

/**
 * Connects Wear OS rotary crown / bezel scroll events to a standard Compose [ScrollState]
 * with subtle throttled detent haptics on Xiaomi Watch 2.
 */
fun Modifier.watchRotaryScroll(
    scrollState: ScrollState,
    enabled: Boolean = true,
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current
    val hapticsEnabled = LocalAppCustomization.current.wristBellHapticsEnabled
    val hapticAccum = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(enabled) {
        if (enabled) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    this
        .onRotaryScrollEvent { event ->
            if (!enabled) return@onRotaryScrollEvent false
            val delta = if (event.verticalScrollPixels != 0f) {
                event.verticalScrollPixels
            } else {
                event.horizontalScrollPixels
            }
            if (delta == 0f) return@onRotaryScrollEvent false
            scope.launch {
                val consumed = scrollState.scrollBy(delta)
                if (hapticsEnabled && abs(consumed) > 0.5f) {
                    hapticAccum.floatValue += abs(consumed)
                    if (hapticAccum.floatValue >= 38f) {
                        hapticAccum.floatValue = 0f
                        runCatching {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                    }
                }
            }
            true
        }
        .focusRequester(focusRequester)
        .focusable(enabled)
}

/**
 * Connects Wear OS rotary crown / bezel scroll events to a Compose [LazyListState]
 * with subtle throttled detent haptics on Xiaomi Watch 2.
 */
fun Modifier.watchRotaryLazyScroll(
    listState: LazyListState,
    enabled: Boolean = true,
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current
    val hapticsEnabled = LocalAppCustomization.current.wristBellHapticsEnabled
    val hapticAccum = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(enabled) {
        if (enabled) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    this
        .onRotaryScrollEvent { event ->
            if (!enabled) return@onRotaryScrollEvent false
            val delta = if (event.verticalScrollPixels != 0f) {
                event.verticalScrollPixels
            } else {
                event.horizontalScrollPixels
            }
            if (delta == 0f) return@onRotaryScrollEvent false
            scope.launch {
                val consumed = listState.scrollBy(delta)
                if (hapticsEnabled && abs(consumed) > 0.5f) {
                    hapticAccum.floatValue += abs(consumed)
                    if (hapticAccum.floatValue >= 38f) {
                        hapticAccum.floatValue = 0f
                        runCatching {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                    }
                }
            }
            true
        }
        .focusRequester(focusRequester)
        .focusable(enabled)
}

/**
 * Discrete rotary crown detent helper for radial pickers and stepped controls on Wear OS.
 * Emits `+1` (clockwise/down) or `-1` (counter-clockwise/up) each time cumulative rotation
 * crosses [thresholdPx].
 */
fun Modifier.watchRotaryStepped(
    enabled: Boolean = true,
    thresholdPx: Float = 40f,
    onStep: (Int) -> Unit,
): Modifier = composed {
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current
    val hapticsEnabled = LocalAppCustomization.current.wristBellHapticsEnabled
    val accum = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(enabled) {
        if (enabled) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    this
        .onRotaryScrollEvent { event ->
            if (!enabled) return@onRotaryScrollEvent false
            val delta = if (event.verticalScrollPixels != 0f) {
                event.verticalScrollPixels
            } else {
                event.horizontalScrollPixels
            }
            if (delta == 0f) return@onRotaryScrollEvent false
            accum.floatValue += delta
            val stepPx = thresholdPx.coerceAtLeast(16f)
            while (abs(accum.floatValue) >= stepPx) {
                val dir = if (accum.floatValue > 0f) 1 else -1
                accum.floatValue -= dir * stepPx
                onStep(dir)
                if (hapticsEnabled) {
                    runCatching {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                }
            }
            true
        }
        .focusRequester(focusRequester)
        .focusable(enabled)
}
