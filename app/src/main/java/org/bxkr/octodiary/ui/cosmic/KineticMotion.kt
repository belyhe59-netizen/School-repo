package org.bxkr.octodiary.ui.cosmic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

/**
 * Renders crisp native typography (preserving Cyrillic kerning and line wrapping) while playing
 * a lightweight GPU-accelerated entrance glide when [triggerKey] changes.
 */
@Composable
fun KineticLetterText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    triggerKey: Any? = text,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    @Suppress("UNUSED_PARAMETER") perLetterMaxLength: Int = 34,
) {
    if (text.isEmpty()) return

    val anim = remember(triggerKey) { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
        )
    }

    Text(
        text = text,
        style = style,
        color = color,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier.graphicsLayer {
            val p = anim.value
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * 10f
            val s = 0.975f + 0.025f * p
            scaleX = s
            scaleY = s
        }
    )
}

/**
 * Lightweight asymmetric spring entrance for cards and controls without sluggish multi-second delays.
 */
@Composable
fun OrganicAppear(
    visible: Boolean,
    index: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val cappedDelay = (index * 18).coerceAtMost(90)
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(durationMillis = 200, delayMillis = cappedDelay)) +
            scaleIn(
                initialScale = 0.96f,
                transformOrigin = TransformOrigin(0.5f, 0.35f),
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) +
            slideInVertically(
                initialOffsetY = { 14 },
                animationSpec = tween(durationMillis = 220, delayMillis = cappedDelay)
            ),
        exit = fadeOut(tween(140)) +
            scaleOut(targetScale = 0.96f, animationSpec = tween(140))
    ) {
        content()
    }
}
