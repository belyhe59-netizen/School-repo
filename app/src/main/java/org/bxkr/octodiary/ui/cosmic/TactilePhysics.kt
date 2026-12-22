package org.bxkr.octodiary.ui.cosmic

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import org.bxkr.octodiary.PerformanceProfile
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.tanh

data class GyroTilt(
    val x: Float = 0f,
    val y: Float = 0f,
)

val LocalGyroTilt = compositionLocalOf { GyroTilt() }

enum class RubberMass(
    val maxStretchDp: Float,
    val resistance: Float,
    val damping: Float,
    val stiffness: Float,
) {
    Sun(maxStretchDp = 16f, resistance = 3.8f, damping = 0.85f, stiffness = 180f),
    Planet(maxStretchDp = 36f, resistance = 1.45f, damping = 0.56f, stiffness = 320f),
    CableNode(maxStretchDp = 28f, resistance = 1.65f, damping = 0.62f, stiffness = 360f),
    Star(maxStretchDp = 44f, resistance = 0.85f, damping = 0.50f, stiffness = 280f),
}

/**
 * Computes saturating rubber-band displacement in pixels:
 * small pulls track smoothly, larger pulls meet increasing resistance up to [maxStretchPx].
 */
fun computeRubberPull(
    rawDeltaPx: Float,
    maxStretchPx: Float,
    resistance: Float,
): Float {
    if (maxStretchPx <= 0f) return 0f
    val denom = (maxStretchPx * resistance).coerceAtLeast(1f)
    return maxStretchPx * tanh((rawDeltaPx / denom).toDouble()).toFloat()
}

/**
 * Computes a star's displaced screen coordinates under a black-hole gravitational well at
 * ([wellX], [wellY]) with influence [radiusPx] and normalized [strength] in [0, 1].
 */
fun computeBlackHoleDisplacedPoint(
    homeX: Float,
    homeY: Float,
    wellX: Float,
    wellY: Float,
    radiusPx: Float,
    strength: Float,
): Pair<Float, Float> {
    if (strength <= 0.001f || radiusPx <= 1f) return homeX to homeY
    val dx = wellX - homeX
    val dy = wellY - homeY
    val dist = hypot(dx, dy)
    if (dist >= radiusPx || dist <= 0.5f) return homeX to homeY

    val falloff = 1f - (dist / radiusPx)
    val pullFrac = (falloff * falloff * strength * 0.72f).coerceIn(0f, 0.88f)
    val swirlFrac = falloff * strength * 0.14f
    val nx = dx * pullFrac - dy * swirlFrac
    val ny = dy * pullFrac + dx * swirlFrac
    return (homeX + nx) to (homeY + ny)
}

@Composable
fun ProvideGyroscopeTilt(
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = context as? LifecycleOwner
    val metrics = LocalAdaptiveMetrics.current
    val effectiveEnabled = enabled && metrics.effectiveTier != PerformanceProfile.ECO
    var tilt by remember { mutableStateOf(GyroTilt()) }

    DisposableEffect(effectiveEnabled, lifecycleOwner, context) {
        if (!effectiveEnabled) {
            tilt = GyroTilt()
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            val accelSensor = if (rotationSensor == null) {
                sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            } else null
            val activeSensor = rotationSensor ?: accelSensor

            if (sensorManager == null || activeSensor == null) {
                tilt = GyroTilt()
                onDispose { }
            } else {
                var baseX: Float? = null
                var baseY: Float? = null
                var smoothX = 0f
                var smoothY = 0f
                var lastEmitMs = 0L
                val rotMatrix = FloatArray(9)
                val orientation = FloatArray(3)

                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val nowMs = android.os.SystemClock.elapsedRealtime()
                        if (nowMs - lastEmitMs < 33L) return
                        val rawX: Float
                        val rawY: Float
                        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                            SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                            SensorManager.getOrientation(rotMatrix, orientation)
                            rawX = orientation[2] // roll
                            rawY = orientation[1] // pitch
                        } else {
                            rawX = -(event.values.getOrNull(0) ?: 0f) / 9.81f
                            rawY = (event.values.getOrNull(1) ?: 0f) / 9.81f
                        }

                        if (baseX == null || baseY == null) {
                            baseX = rawX
                            baseY = rawY
                        }
                        val normX = (((rawX - (baseX ?: 0f)) * 2.2f)).coerceIn(-1f, 1f)
                        val normY = (((rawY - (baseY ?: 0f)) * 2.2f)).coerceIn(-1f, 1f)
                        val alpha = 0.14f
                        val nextX = smoothX + (normX - smoothX) * alpha
                        val nextY = smoothY + (normY - smoothY) * alpha
                        if (abs(nextX - smoothX) > 0.008f || abs(nextY - smoothY) > 0.008f) {
                            smoothX = nextX
                            smoothY = nextY
                            lastEmitMs = nowMs
                            tilt = GyroTilt(smoothX, smoothY)
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }

                fun register() {
                    baseX = null
                    baseY = null
                    runCatching {
                        sensorManager.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_UI)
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
                    onDispose {
                        unregister()
                    }
                }
            }
        }
    }

    CompositionLocalProvider(LocalGyroTilt provides tilt) {
        content()
    }
}
