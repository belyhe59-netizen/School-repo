package org.bxkr.octodiary.ui.cosmic

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.ButtonVisualStyle
import org.bxkr.octodiary.CustomShapePreset
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.audio.rememberSoundPlayer
import org.bxkr.octodiary.resolveCustomShape
import org.bxkr.octodiary.toFontFamily

/**
 * Draws a translucent Liquid Glass refraction halo extending slightly OUTSIDE the component's
 * bounds so buttons and pills look richer and unmistakably glassy without muddy gradients.
 */
fun Modifier.liquidGlassOverflowRim(
    shape: Shape,
    overflowStrength: Float,
    pressed: Boolean = false,
): Modifier {
    val strength = overflowStrength.coerceIn(0f, 1.5f)
    if (strength <= 0.02f) return this
    return this.drawBehind {
        val expandPx = (4.5f * strength).dp.toPx()
        val outerExpandPx = (8.5f * strength).dp.toPx()
        val alphaBoost = if (pressed) 1.35f else 1.0f

        when (val outline = shape.createOutline(size, layoutDirection, this)) {
            is Outline.Rounded -> {
                val r = outline.roundRect
                val cr = r.topLeftCornerRadius
                drawRoundRect(
                    color = Color.White.copy(alpha = (0.045f * strength * alphaBoost).coerceAtMost(0.16f)),
                    topLeft = Offset(-outerExpandPx, -outerExpandPx),
                    size = Size(size.width + outerExpandPx * 2f, size.height + outerExpandPx * 2f),
                    cornerRadius = CornerRadius(cr.x + outerExpandPx, cr.y + outerExpandPx),
                    style = Stroke(width = (3.5f * strength).dp.toPx())
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = (0.12f * strength * alphaBoost).coerceAtMost(0.32f)),
                    topLeft = Offset(-expandPx, -expandPx),
                    size = Size(size.width + expandPx * 2f, size.height + expandPx * 2f),
                    cornerRadius = CornerRadius(cr.x + expandPx, cr.y + expandPx),
                    style = Stroke(width = 1.1.dp.toPx())
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = (0.04f * strength).coerceAtMost(0.10f)),
                    topLeft = Offset(-expandPx * 0.65f, -expandPx * 0.65f),
                    size = Size(size.width + expandPx * 1.3f, size.height + expandPx * 1.3f),
                    cornerRadius = CornerRadius(cr.x + expandPx * 0.65f, cr.y + expandPx * 0.65f)
                )
            }
            else -> {
                val path = Path().apply {
                    when (outline) {
                        is Outline.Rectangle -> addRect(outline.rect)
                        is Outline.Generic -> addPath(outline.path)
                        else -> Unit
                    }
                }
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = (0.10f * strength * alphaBoost).coerceAtMost(0.26f)),
                    style = Stroke(width = outerExpandPx)
                )
                drawOutline(
                    outline = outline,
                    color = Color.White.copy(alpha = (0.20f * strength * alphaBoost).coerceAtMost(0.45f)),
                    style = Stroke(width = 2.4.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun resolveButtonShape(defaultShape: Shape): Shape {
    val custom = LocalAppCustomization.current
    return when (custom.buttons.style) {
        ButtonVisualStyle.CUSTOM -> resolveCustomShape(
            preset = CustomShapePreset.ROUNDED_RECT,
            cornerDp = custom.buttons.cornerRadiusDp,
            drawnPolygon = custom.drawnPolygon
        )
        else -> defaultShape
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    @Suppress("UNUSED_PARAMETER") accentGlow: Color? = null,
    sound: CosmicSound = CosmicSound.SoftTap,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val custom = LocalAppCustomization.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bw_card_scale"
    )
    val feedback = rememberSoundPlayer()
    val effectiveShape = resolveButtonShape(shape)
    val isNothing = custom.buttons.style == ButtonVisualStyle.NOTHING_DOTS || !custom.effects.liquidGlassEnabled
    val animEnabled = custom.effects.animationsEnabled
    val borderColor = Color.White.copy(
        alpha = when {
            pressed && onClick != null -> 0.52f
            isNothing -> 0.28f
            else -> 0.18f
        }
    )

    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null
        ) {
            feedback.play(sound)
            onClick()
        }
    } else Modifier

    val glassRimMod = if (isNothing) Modifier else Modifier.liquidGlassOverflowRim(
        shape = effectiveShape,
        overflowStrength = custom.buttons.liquidGlassOverflow * 0.55f,
        pressed = pressed && onClick != null
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                val s = if (animEnabled) scale else 1f
                scaleX = s
                scaleY = s
            }
            .then(glassRimMod)
            .clip(effectiveShape)
            .background(if (isNothing) Color.Black else Color(0xE8050505))
            .border(width = if (isNothing) 1.dp else 0.9.dp, color = borderColor, shape = effectiveShape)
            .then(clickableMod)
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    @Suppress("UNUSED_PARAMETER") accentGlow: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val custom = LocalAppCustomization.current
    val effectiveShape = resolveButtonShape(shape)
    val rimMod = if (custom.effects.liquidGlassEnabled) {
        Modifier.liquidGlassOverflowRim(effectiveShape, custom.buttons.liquidGlassOverflow * 0.5f, pressed = false)
    } else Modifier
    Box(
        modifier = modifier
            .then(rimMod)
            .clip(effectiveShape)
            .background(Color(0xF5050505))
            .border(0.9.dp, Color.White.copy(alpha = 0.22f), effectiveShape)
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            content()
        }
    }
}

@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    @Suppress("UNUSED_PARAMETER") accentGlow: Color? = null,
    sound: CosmicSound = CosmicSound.WaterDrop,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val custom = LocalAppCustomization.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val baseScale = custom.buttons.scale.coerceIn(0.75f, 1.35f)
    val scale by animateFloatAsState(
        targetValue = (if (pressed && onClick != null) 0.94f else 1f) * baseScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bw_pill_scale"
    )
    val feedback = rememberSoundPlayer()
    val shape = resolveButtonShape(CircleShape)
    val isNothing = custom.buttons.style == ButtonVisualStyle.NOTHING_DOTS || !custom.effects.liquidGlassEnabled

    val clickMod = if (onClick != null) {
        Modifier.clickable(interactionSource = interactionSource, indication = null) {
            feedback.play(sound)
            onClick()
        }
    } else Modifier

    val rimMod = if (isNothing) Modifier else Modifier.liquidGlassOverflowRim(
        shape = shape,
        overflowStrength = custom.buttons.liquidGlassOverflow * (if (selected) 1.05f else 0.72f),
        pressed = pressed && onClick != null
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(rimMod)
            .clip(shape)
            .background(if (selected) Color.White else Color(0xEB040404))
            .border(
                width = 1.dp,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.26f),
                shape = shape
            )
            .then(clickMod)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = {
            CompositionLocalProvider(
                LocalContentColor provides if (selected) Color.Black else Color.White.copy(alpha = 0.90f)
            ) {
                content()
            }
        }
    )
}

@Composable
fun LiquidGlassPrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val custom = LocalAppCustomization.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val baseScale = custom.buttons.scale.coerceIn(0.75f, 1.35f)
    val scale by animateFloatAsState(
        targetValue = (if (pressed && enabled) 0.95f else 1f) * baseScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bw_primary_btn"
    )
    val feedback = rememberSoundPlayer()
    val shape = resolveButtonShape(RoundedCornerShape(custom.buttons.cornerRadiusDp.coerceIn(4f, 32f).dp))
    val isNothing = custom.buttons.style == ButtonVisualStyle.NOTHING_DOTS || !custom.effects.liquidGlassEnabled
    val rimMod = if (isNothing) Modifier else Modifier.liquidGlassOverflowRim(
        shape = shape,
        overflowStrength = custom.buttons.liquidGlassOverflow,
        pressed = pressed && enabled
    )

    Row(
        modifier = modifier
            .height(50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .then(rimMod)
            .clip(shape)
            .background(if (pressed) Color(0xFFE2E2E2) else Color.White)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null
            ) {
                feedback.play(CosmicSound.SoftTap)
                onClick()
            }
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides Color.Black) {
                leadingIcon()
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = custom.fontPreset.toFontFamily()),
            fontWeight = FontWeight.SemiBold,
            color = Color.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LiquidGlassButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") accentGlow: Color? = null,
    sound: CosmicSound = CosmicSound.SoftTap,
    onClick: () -> Unit,
) {
    val custom = LocalAppCustomization.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val baseScale = custom.buttons.scale.coerceIn(0.75f, 1.35f)
    val scale by animateFloatAsState(
        targetValue = (if (pressed && enabled) 0.95f else 1f) * baseScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bw_secondary_btn"
    )
    val feedback = rememberSoundPlayer()
    val shape = resolveButtonShape(RoundedCornerShape(custom.buttons.cornerRadiusDp.coerceIn(4f, 32f).dp))
    val isNothing = custom.buttons.style == ButtonVisualStyle.NOTHING_DOTS || !custom.effects.liquidGlassEnabled
    val rimMod = if (isNothing) Modifier else Modifier.liquidGlassOverflowRim(
        shape = shape,
        overflowStrength = custom.buttons.liquidGlassOverflow,
        pressed = pressed && enabled
    )

    Box(
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .then(rimMod)
            .clip(shape)
            .background(if (isNothing) Color.Black else Color(0xEB050505))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (pressed) 0.85f else 0.30f),
                shape = shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null
            ) {
                feedback.play(sound)
                onClick()
            }
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = custom.fontPreset.toFontFamily()),
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LiquidGlassIconButton(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    @Suppress("UNUSED_PARAMETER") accentGlow: Color? = null,
    sound: CosmicSound = CosmicSound.SoftTap,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val custom = LocalAppCustomization.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val baseScale = custom.buttons.scale.coerceIn(0.75f, 1.35f)
    val scale by animateFloatAsState(
        targetValue = (if (pressed) 0.90f else 1f) * baseScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bw_icon_btn"
    )
    val feedback = rememberSoundPlayer()
    val isNothing = custom.buttons.style == ButtonVisualStyle.NOTHING_DOTS || !custom.effects.liquidGlassEnabled
    val rimMod = if (isNothing) Modifier else Modifier.liquidGlassOverflowRim(
        shape = CircleShape,
        overflowStrength = custom.buttons.liquidGlassOverflow,
        pressed = pressed
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(rimMod)
            .clip(CircleShape)
            .background(if (isNothing) Color.Black else Color(0xEB050505))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (pressed) 0.85f else 0.28f),
                shape = CircleShape
            )
            .clickable(interactionSource = interactionSource, indication = null) {
                feedback.play(sound)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            icon()
        }
    }
}

@Composable
fun LiquidGlassDivider(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") accentGlow: Color? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.75.dp)
            .background(Color.White.copy(alpha = 0.14f))
    )
}
