package org.bxkr.octodiary.ui.cosmic

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

const val SHAKE_CHAOS_DURATION_SECONDS = 5.0f

/**
 * Pure accumulation step for 5-second shake detection.
 * [accelMagnitudeG] is total acceleration in G-units (rest ~1.0G, shake >1.72G).
 */
fun updateShakeAccumulation(
    currentSeconds: Float,
    accelMagnitudeG: Float,
    dtSeconds: Float,
    thresholdG: Float = 0.72f,
    decayRate: Float = 0.55f,
): Float {
    val dt = dtSeconds.coerceIn(0f, 0.25f)
    val excess = abs(accelMagnitudeG - 1.0f)
    val next = if (excess >= thresholdG) {
        currentSeconds + dt
    } else {
        currentSeconds - dt * decayRate
    }
    return next.coerceIn(0f, SHAKE_CHAOS_DURATION_SECONDS)
}

data class ChaosBody(
    val x: Float = 0f,
    val y: Float = 0f,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val rotDeg: Float = 0f,
    val vRot: Float = 0f,
    val mass: Float = 1f,
)

class GravityChaosState {
    var isChaosActive by mutableStateOf(false)
        internal set
    var shakeProgress by mutableFloatStateOf(0f)
        internal set
    var gravityX by mutableFloatStateOf(0f)
        internal set
    var gravityY by mutableFloatStateOf(1.0f)
        internal set

    internal val bodies = mutableStateMapOf<String, ChaosBody>()

    fun ensureBody(key: String): ChaosBody {
        return bodies[key] ?: ChaosBody(
            vx = (Random(key.hashCode()).nextFloat() - 0.5f) * 260f,
            vy = -80f - Random(key.hashCode() + 7).nextFloat() * 160f,
            vRot = (Random(key.hashCode() + 13).nextFloat() - 0.5f) * 140f,
            mass = 0.85f + Random(key.hashCode() + 19).nextFloat() * 0.45f,
        ).also { bodies[key] = it }
    }

    fun triggerChaos() {
        bodies.keys.toList().forEach { k ->
            val rng = Random(k.hashCode() + System.nanoTime().toInt())
            bodies[k] = ChaosBody(
                x = 0f,
                y = 0f,
                vx = (rng.nextFloat() - 0.5f) * 380f,
                vy = -120f - rng.nextFloat() * 220f,
                rotDeg = 0f,
                vRot = (rng.nextFloat() - 0.5f) * 180f,
                mass = 0.85f + rng.nextFloat() * 0.45f
            )
        }
        shakeProgress = 1f
        isChaosActive = true
    }

    fun restoreAll() {
        isChaosActive = false
        shakeProgress = 0f
        bodies.clear()
    }
}

val LocalGravityChaos = compositionLocalOf { GravityChaosState() }

@Composable
fun ProvideGravityChaos(
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    val state = remember { GravityChaosState() }
    val context = LocalContext.current
    val lifecycleOwner = context as? LifecycleOwner

    DisposableEffect(enabled, lifecycleOwner, context) {
        if (!enabled) {
            state.restoreAll()
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (sensorManager == null || accel == null) {
                onDispose { }
            } else {
                var accumSec = 0f
                var lastNanos = 0L

                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val ax = event.values.getOrNull(0) ?: 0f
                        val ay = event.values.getOrNull(1) ?: 9.81f
                        val az = event.values.getOrNull(2) ?: 0f

                        if (state.isChaosActive) {
                            state.gravityX = (-ax / 9.81f).coerceIn(-1.4f, 1.4f)
                            state.gravityY = (ay / 9.81f).coerceIn(-1.4f, 1.4f)
                            return
                        }

                        val now = System.nanoTime()
                        val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f)
                        lastNanos = now

                        val magG = sqrt(ax * ax + ay * ay + az * az) / 9.81f
                        accumSec = updateShakeAccumulation(accumSec, magG, dt)
                        val targetProgress = if (accumSec > 0.35f) {
                            (accumSec / SHAKE_CHAOS_DURATION_SECONDS).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        if (abs(targetProgress - state.shakeProgress) > 0.02f || (targetProgress == 0f && state.shakeProgress != 0f)) {
                            state.shakeProgress = targetProgress
                        }
                        if (accumSec >= SHAKE_CHAOS_DURATION_SECONDS) {
                            accumSec = 0f
                            state.triggerChaos()
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }

                fun register() {
                    lastNanos = 0L
                    runCatching {
                        sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
                    }
                }

                fun unregister() {
                    runCatching { sensorManager.unregisterListener(listener) }
                }

                if (lifecycleOwner != null) {
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        register()
                    }
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> register()
                            Lifecycle.Event.ON_PAUSE -> unregister()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        unregister()
                    }
                } else {
                    register()
                    onDispose { unregister() }
                }
            }
        }
    }

    // 60fps rigid-body integration only while chaos is active
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(state.isChaosActive) {
        if (!state.isChaosActive) return@LaunchedEffect
        var prevNanos = 0L
        val maxX = with(density) { 110.dp.toPx() }
        val maxY = with(density) { 200.dp.toPx() }
        val minY = -with(density) { 85.dp.toPx() }
        while (state.isChaosActive) {
            withFrameNanos { now ->
                val dt = if (prevNanos == 0L) 0.016f else ((now - prevNanos) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                prevNanos = now

                val gx = state.gravityX * 1450f
                val gy = state.gravityY * 1450f

                state.bodies.keys.toList().forEach { key ->
                    val b = state.bodies[key] ?: return@forEach
                    var vx = (b.vx + gx * b.mass * dt) * 0.992f
                    var vy = (b.vy + gy * b.mass * dt) * 0.992f
                    var nx = b.x + vx * dt
                    var ny = b.y + vy * dt
                    var rot = b.rotDeg + b.vRot * dt
                    var vRot = b.vRot * 0.992f + (vx * 0.04f) * dt

                    if (nx < -maxX) {
                        nx = -maxX
                        vx = abs(vx) * 0.68f
                        vRot = -vRot * 0.7f
                    } else if (nx > maxX) {
                        nx = maxX
                        vx = -abs(vx) * 0.68f
                        vRot = -vRot * 0.7f
                    }
                    if (ny > maxY) {
                        ny = maxY
                        vy = -abs(vy) * 0.62f
                        vx *= 0.92f
                    } else if (ny < minY) {
                        ny = minY
                        vy = abs(vy) * 0.62f
                    }
                    state.bodies[key] = b.copy(x = nx, y = ny, vx = vx, vy = vy, rotDeg = rot % 360f, vRot = vRot)
                }
            }
        }
    }

    CompositionLocalProvider(LocalGravityChaos provides state) {
        Box(Modifier.fillMaxSize()) {
            content()

            // Subtle shake-charge indicator bar (visible after 1.5s of shaking)
            if (enabled && !state.isChaosActive && state.shakeProgress > 0.30f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 6.dp)
                        .fillMaxWidth(0.45f)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(state.shakeProgress)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }
            }

            AnimatedVisibility(
                visible = state.isChaosActive,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.dp, Color.White, CircleShape)
                        .clickable { state.restoreAll() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Собрать кнопки обратно",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }
        }
    }
}

fun Modifier.chaosDetachable(key: String): Modifier = composed {
    val chaos = LocalGravityChaos.current
    val active = chaos.isChaosActive
    androidx.compose.runtime.SideEffect {
        if (active) chaos.ensureBody(key)
    }
    val body = if (active) chaos.bodies[key] else null

    val tx by animateFloatAsState(
        targetValue = body?.x ?: 0f,
        animationSpec = if (active) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = 0.72f, stiffness = 340f),
        label = "chaos_tx_$key"
    )
    val ty by animateFloatAsState(
        targetValue = body?.y ?: 0f,
        animationSpec = if (active) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = 0.72f, stiffness = 340f),
        label = "chaos_ty_$key"
    )
    val rot by animateFloatAsState(
        targetValue = body?.rotDeg ?: 0f,
        animationSpec = if (active) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = 0.72f, stiffness = 340f),
        label = "chaos_rot_$key"
    )

    if (tx == 0f && ty == 0f && rot == 0f) {
        this
    } else {
        this.graphicsLayer {
            translationX = tx
            translationY = ty
            rotationZ = rot
        }
    }
}
