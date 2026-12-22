package org.bxkr.octodiary.ui.cosmic

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.audio.OrganicSoundEngine
import org.bxkr.octodiary.computeBarSlotIndex
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive iOS 26-style Liquid Glass segmented bar:
 * Users can tap any slot OR press, hold, and drag the refracting glass lens smoothly across slots
 * with elastic stretch, Fresnel edge shimmer, item magnification, and tactile haptic snaps.
 */
@Composable
fun DraggableLiquidGlassBar(
    itemCount: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    barHeight: Dp = 54.dp,
    cornerRadius: Dp = 27.dp,
    itemContent: @Composable BoxScope.(index: Int, isSelected: Boolean, lensProximity: Float) -> Unit,
) {
    if (itemCount <= 0) return

    val custom = org.bxkr.octodiary.LocalAppCustomization.current
    val glassEnabled = custom.effects.liquidGlassEnabled && custom.buttons.style != org.bxkr.octodiary.ButtonVisualStyle.NOTHING_DOTS
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val hapticsEnabled = runCatching { OrganicSoundEngine.isHapticsEnabled(ctx) }.getOrDefault(true)

    var barWidthPx by remember { mutableIntStateOf(0) }
    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var rawDragCenterX by remember { mutableFloatStateOf(0f) }
    var dragVelocityX by remember { mutableFloatStateOf(0f) }

    val latestSelected by rememberUpdatedState(selectedIndex.coerceIn(0, itemCount - 1))
    val latestOnSelect by rememberUpdatedState(onSelect)
    val animEnabled = custom.effects.animationsEnabled

    val innerPadPx = with(density) { 3.dp.toPx() }
    val usableWidthPx = (barWidthPx - innerPadPx * 2f).coerceAtLeast(0f)
    val slotWidthPx = if (usableWidthPx > 0f) usableWidthPx / itemCount else 0f
    val restLeftPx = latestSelected * slotWidthPx

    val targetLeftPx = if (isDragging && slotWidthPx > 0f) {
        val maxLeft = (usableWidthPx - slotWidthPx).coerceAtLeast(0f)
        val desired = (rawDragCenterX - innerPadPx) - slotWidthPx * 0.5f
        when {
            desired < 0f -> desired * 0.25f
            desired > maxLeft -> maxLeft + (desired - maxLeft) * 0.25f
            else -> desired
        }
    } else {
        restLeftPx
    }

    val animatedLeftPx by animateFloatAsState(
        targetValue = targetLeftPx,
        animationSpec = if (!animEnabled) {
            spring(stiffness = Spring.StiffnessHigh)
        } else if (isDragging) {
            spring(dampingRatio = 0.88f, stiffness = 900f)
        } else {
            spring(dampingRatio = 0.78f, stiffness = 520f)
        },
        label = "liquid_lens_x"
    )

    val stretchFactor by animateFloatAsState(
        targetValue = if (animEnabled && isDragging) {
            (1.06f + (abs(dragVelocityX) / 65f).coerceAtMost(0.10f))
        } else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "liquid_lens_stretch_x"
    )

    val liftScaleY by animateFloatAsState(
        targetValue = if (animEnabled && (isDragging || isPressed)) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "liquid_lens_lift_y"
    )

    val activeRimAlpha by animateFloatAsState(
        targetValue = if (isDragging || isPressed) 0.78f else 0.42f,
        animationSpec = spring(stiffness = 500f),
        label = "liquid_lens_rim"
    )

    val outerShape = RoundedCornerShape(cornerRadius)
    val lensShape = RoundedCornerShape((cornerRadius - 3.dp).coerceAtLeast(10.dp))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .clip(outerShape)
            .background(Color(0xEB050505))
            .border(0.85.dp, Color.White.copy(alpha = 0.20f), outerShape)
            .onSizeChanged { barWidthPx = it.width }
            .pointerInput(itemCount, barHeight) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                    val wPx = size.width.toFloat().coerceAtLeast(1f)
                    val padPx = 3.dp.toPx()
                    val downX = down.position.x
                    val downIdx = computeBarSlotIndex(downX, wPx, padPx, itemCount)
                    val touchSlop = viewConfiguration.touchSlop

                    isPressed = true
                    isDragging = false
                    rawDragCenterX = downX
                    dragVelocityX = 0f

                    var hasDragged = false
                    var hoveredIdx = downIdx
                    var lastX = downX
                    var cancelled = false

                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            if (change == null) cancelled = true
                            break
                        }

                        val curX = change.position.x
                        if (!hasDragged && abs(curX - downX) > touchSlop) {
                            hasDragged = true
                            isDragging = true
                        }
                        if (hasDragged) {
                            dragVelocityX = curX - lastX
                            rawDragCenterX = curX
                            val nextIdx = computeBarSlotIndex(curX, wPx, padPx, itemCount)
                            if (nextIdx != hoveredIdx) {
                                hoveredIdx = nextIdx
                                if (hapticsEnabled) {
                                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                }
                            }
                            change.consume()
                        }
                        lastX = curX
                    }

                    isPressed = false
                    isDragging = false
                    dragVelocityX = 0f

                    if (!cancelled) {
                        val finalIdx = if (hasDragged) hoveredIdx else downIdx
                        if (finalIdx != latestSelected) {
                            if (hapticsEnabled && !hasDragged) {
                                runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            }
                            latestOnSelect(finalIdx)
                        }
                    }
                }
            }
            .padding(3.dp)
    ) {
        // Sliding refracting Liquid Glass Lens
        if (slotWidthPx > 0f) {
            val lensWidthDp = with(density) { slotWidthPx.toDp() }
            val lensCornerPx = with(density) { (cornerRadius - 3.dp).coerceAtLeast(10.dp).toPx() }
            Box(
                modifier = Modifier
                    .offset { IntOffset(animatedLeftPx.roundToInt(), 0) }
                    .width(lensWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = stretchFactor
                        scaleY = liftScaleY
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cr = CornerRadius(lensCornerPx, lensCornerPx)
                    if (glassEnabled) {
                        val pad = if (isDragging) 4.dp.toPx() else 2.dp.toPx()
                        drawRoundRect(
                            color = Color.White.copy(alpha = if (isDragging) 0.10f else 0.05f),
                            topLeft = Offset(-pad, -pad),
                            size = androidx.compose.ui.geometry.Size(size.width + pad * 2f, size.height + pad * 2f),
                            cornerRadius = CornerRadius(lensCornerPx + pad, lensCornerPx + pad),
                            style = Stroke(width = if (isDragging) 3.5f else 2.0f)
                        )
                    }
                    // Translucent liquid-glass body
                    drawRoundRect(
                        color = Color.White.copy(alpha = if (isDragging) 0.16f else 0.12f),
                        cornerRadius = cr
                    )
                    // Subtle inner optical refraction glint along top meniscus
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDragging) 0.24f else 0.13f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = (size.height * 0.45f).coerceAtLeast(1f)
                        ),
                        cornerRadius = cr
                    )
                    // Crisp Fresnel glass rim
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = activeRimAlpha),
                                Color.White.copy(alpha = activeRimAlpha * 0.45f),
                                Color.White.copy(alpha = activeRimAlpha * 0.28f)
                            )
                        ),
                        cornerRadius = cr,
                        style = Stroke(width = if (isDragging) 2.2f else 1.4f)
                    )
                }
            }
        }

        // Foreground items with optical magnification directly under the lens
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (idx in 0 until itemCount) {
                val itemCenterX = (idx + 0.5f) * slotWidthPx
                val lensCenterX = animatedLeftPx + slotWidthPx * 0.5f
                val distNorm = if (slotWidthPx > 0f) {
                    (abs(itemCenterX - lensCenterX) / slotWidthPx).coerceIn(0f, 1f)
                } else if (idx == latestSelected) 0f else 1f
                val proximity = 1f - distNorm

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(lensShape)
                        .graphicsLayer {
                            val s = 1f + (if (isDragging) 0.14f else 0.04f) * proximity
                            scaleX = s
                            scaleY = s
                        },
                    contentAlignment = Alignment.Center
                ) {
                    itemContent(idx, idx == latestSelected, proximity)
                }
            }
        }
    }
}
