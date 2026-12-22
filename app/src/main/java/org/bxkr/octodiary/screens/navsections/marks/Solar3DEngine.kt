package org.bxkr.octodiary.screens.navsections.marks

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class ProjectedPoint(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val visible: Boolean = true,
)

data class Star3D(
    val x: Float,
    val y: Float,
    val z: Float,
    val radiusPx: Float,
    val alpha: Float,
)

data class SolarDepthItem<T>(
    val id: String,
    val z: Float,
    val isSun: Boolean,
    val payload: T,
)

data class SolarHitCircle(
    val id: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val radiusPx: Float,
)

/**
 * Sorts Sun and all planets ascending by camera-space [z] (farthest first -> Sun -> closest last)
 * so the Sun's opaque photosphere properly occludes planets behind it.
 */
fun <T> sortSolarRenderOrder(items: List<SolarDepthItem<T>>): List<SolarDepthItem<T>> =
    items.sortedWith(compareBy<SolarDepthItem<T>> { it.z }.thenBy { if (it.isSun) 0 else 1 })

/**
 * Hit-tests circular solar bodies from front to back (highest [z] first) so foreground
 * planets always win taps over occluded background bodies.
 */
fun hitTestSolarBodiesFrontToBack(
    tapX: Float,
    tapY: Float,
    bodies: List<SolarHitCircle>,
    minHitRadiusPx: Float = 26f,
): SolarHitCircle? {
    val ordered = bodies.sortedByDescending { it.z }
    for (b in ordered) {
        val r = maxOf(b.radiusPx, minHitRadiusPx)
        if (hypot(tapX - b.x, tapY - b.y) <= r) return b
    }
    return null
}

fun generateStarSphere3D(
    count: Int = 260,
    seed: Long = 20265001L,
): List<Star3D> {
    val rng = Random(seed)
    return List(count) {
        val theta = rng.nextFloat() * 2f * PI.toFloat()
        val u = rng.nextFloat() * 2f - 1f
        val sinPhi = sqrt((1f - u * u).coerceAtLeast(0f))
        Star3D(
            x = sinPhi * cos(theta),
            y = u,
            z = sinPhi * sin(theta),
            radiusPx = 0.7f + rng.nextFloat() * 1.6f,
            alpha = 0.22f + rng.nextFloat() * 0.68f
        )
    }
}

/**
 * Projects a 3D world point (x, y, z) through orbital camera [yawDeg] (Y-axis) and [pitchDeg] (X-axis)
 * with true perspective depth. Positive [z] is closer to the camera.
 */
fun projectPoint3D(
    x: Float,
    y: Float,
    z: Float,
    yawDeg: Float,
    pitchDeg: Float,
    cx: Float,
    cy: Float,
    baseScale: Float = 1f,
): ProjectedPoint {
    val yaw = Math.toRadians(yawDeg.toDouble())
    val pitch = Math.toRadians(pitchDeg.toDouble())
    val cosY = cos(yaw).toFloat()
    val sinY = sin(yaw).toFloat()
    val cosP = cos(pitch).toFloat()
    val sinP = sin(pitch).toFloat()

    val rx = x * cosY - z * sinY
    val rz0 = x * sinY + z * cosY
    val ry = y * cosP - rz0 * sinP
    val rz = y * sinP + rz0 * cosP

    val camDist = (baseScale * 3.8f).coerceAtLeast(300f)
    if (rz >= camDist * 0.86f) {
        return ProjectedPoint(x = cx, y = cy, z = rz, scale = 0f, visible = false)
    }
    val persp = (camDist / (camDist - rz).coerceAtLeast(camDist * 0.14f)).coerceIn(0.35f, 3.2f)
    return ProjectedPoint(
        x = cx + rx * persp,
        y = cy + ry * persp,
        z = rz,
        scale = persp,
        visible = true
    )
}

fun projectStarSphere3D(
    starX: Float,
    starY: Float,
    starZ: Float,
    yawDeg: Float,
    pitchDeg: Float,
    width: Float,
    height: Float,
): ProjectedPoint? {
    val yaw = Math.toRadians(yawDeg.toDouble())
    val pitch = Math.toRadians(pitchDeg.toDouble())
    val cosY = cos(yaw).toFloat()
    val sinY = sin(yaw).toFloat()
    val cosP = cos(pitch).toFloat()
    val sinP = sin(pitch).toFloat()

    val rx = starX * cosY - starZ * sinY
    val rz0 = starX * sinY + starZ * cosY
    val ry = starY * cosP - rz0 * sinP
    val rz = starY * sinP + rz0 * cosP

    if (rz < -0.15f) return null
    val fov = maxOf(width, height) * 0.62f
    val denom = (1.15f + rz).coerceAtLeast(0.35f)
    val sx = width * 0.5f + (rx / denom) * fov
    val sy = height * 0.5f + (ry / denom) * fov
    if (sx < -24f || sx > width + 24f || sy < -24f || sy > height + 24f) return null
    return ProjectedPoint(x = sx, y = sy, z = rz, scale = (1f / denom).coerceIn(0.45f, 1.5f), visible = true)
}

/**
 * Draws a rich, opaque photosphere Sun with soft multi-stop corona, limb darkening,
 * convection granulation cells, and delicate solar prominence loops.
 */
fun DrawScope.drawHighDetailSun3D(
    center: Offset,
    radiusPx: Float,
    spinDeg: Float,
) {
    if (radiusPx <= 1.2f) return
    val r = radiusPx

    // Soft outer corona
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF7DC).copy(alpha = 0.55f),
                Color(0xFFFFCF70).copy(alpha = 0.24f),
                Color(0xFFFF9632).copy(alpha = 0.08f),
                Color.Transparent
            ),
            center = center,
            radius = r * 2.4f
        ),
        radius = r * 2.4f,
        center = center
    )

    // Delicate solar prominence loops along limb
    val promAngles = floatArrayOf(28f, 145f, 265f)
    promAngles.forEachIndexed { idx, baseAng ->
        val aRad = Math.toRadians((baseAng + spinDeg * (0.25f + idx * 0.08f)).toDouble())
        val px = center.x + cos(aRad).toFloat() * r * 0.96f
        val py = center.y + sin(aRad).toFloat() * r * 0.96f
        drawCircle(
            color = Color(0xFFFFB45A).copy(alpha = 0.36f),
            radius = (r * 0.17f).coerceAtLeast(2f),
            center = Offset(px, py),
            style = Stroke(width = (r * 0.045f).coerceIn(0.9f, 2.2f))
        )
    }

    // Opaque photosphere sphere with limb darkening (occludes any planet behind it)
    val spherePath = Path().apply {
        addOval(Rect(center.x - r, center.y - r, center.x + r, center.y + r))
    }
    clipPath(spherePath) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFFFFF0B8),
                    Color(0xFFFFBF59),
                    Color(0xFFD67322)
                ),
                center = Offset(center.x - r * 0.14f, center.y - r * 0.14f),
                radius = r * 1.15f
            ),
            radius = r,
            center = center
        )
        // Subtle granulation cells on photosphere when zoomed
        if (r >= 18f) {
            val phase = Math.toRadians(spinDeg.toDouble()).toFloat()
            val cells = listOf(
                Triple(-0.34f, -0.22f, 0.18f),
                Triple(0.28f, -0.32f, 0.15f),
                Triple(0.18f, 0.26f, 0.21f),
                Triple(-0.22f, 0.34f, 0.14f),
            )
            cells.forEachIndexed { i, (fx, fy, fr) ->
                val sx = center.x + fx * r + sin(phase + i) * r * 0.08f
                val sy = center.y + fy * r + cos(phase + i) * r * 0.05f
                drawCircle(
                    color = Color(0xFFFFFCE8).copy(alpha = 0.24f),
                    radius = r * fr,
                    center = Offset(sx, sy)
                )
            }
        }
    }
}

/**
 * High-detail procedural 3D planet renderer with curved spherical latitude bands,
 * true 3D light-vector terminator, Earth continents/ocean glint/clouds/Moon,
 * Jupiter Great Red Spot, craters, and split 3D rings with anti-solar cast shadow.
 */
fun DrawScope.drawDetailedPlanet3D(
    planet: SolarPlanet,
    center: Offset,
    radiusPx: Float,
    sunScreenPos: Offset,
    yawDeg: Float,
    pitchDeg: Float,
    spinDeg: Float,
    lightZDir: Float = 0.35f,
) {
    if (radiusPx <= 1.1f) return
    val r = radiusPx
    val primary = Color(planet.primaryHex)
    val secondary = Color(planet.secondaryHex)
    val rim = Color(planet.rimHex)

    val ldx = sunScreenPos.x - center.x
    val ldy = sunScreenPos.y - center.y
    val lLen = hypot(ldx, ldy).coerceAtLeast(1f)
    val ux = ldx / lLen
    val uy = ldy / lLen
    val lightShift = (0.48f - lightZDir.coerceIn(-0.6f, 0.6f) * 0.22f).coerceIn(0.24f, 0.64f)
    val lightSpot = Offset(center.x + ux * r * lightShift, center.y + uy * r * lightShift)

    // Back half of 3D Saturn / Uranus rings (drawn behind opaque sphere)
    if (planet.hasRings) {
        drawRingArc3D(center, r, pitchDeg, frontHalf = false, rim = rim, isSaturn = planet == SolarPlanet.Saturn, sunUx = ux, sunUy = uy)
    }
    if (planet == SolarPlanet.Earth && r >= 5f) {
        drawEarthMoon3D(center, r, pitchDeg, spinDeg, frontHalf = false)
    }

    // Subtle atmospheric outer halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(rim.copy(alpha = 0.22f), Color.Transparent),
            center = center,
            radius = r * 1.32f
        ),
        radius = r * 1.32f,
        center = center
    )

    val spherePath = Path().apply {
        addOval(Rect(center.x - r, center.y - r, center.x + r, center.y + r))
    }

    clipPath(spherePath) {
        // Base 3D lit sphere
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(rim, primary, secondary, Color(0xFF050608)),
                center = lightSpot,
                radius = r * 1.62f
            ),
            radius = r,
            center = center
        )

        val phase = ((yawDeg + spinDeg) % 360f) / 360f
        val pitchCurve = sin(Math.toRadians(pitchDeg.toDouble())).toFloat() * r * 0.34f
        val bandPath = Path()

        // Curved spherical latitude bands (Jupiter, Saturn, Venus, Neptune)
        if (planet.hasBands && r >= 4f) {
            val bandCount = if (planet == SolarPlanet.Jupiter) 8 else 5
            for (b in 0 until bandCount) {
                val frac = -0.72f + (b.toFloat() / (bandCount - 1).coerceAtLeast(1)) * 1.44f
                val edgeY = center.y + frac * r * 0.82f
                val ctrlY = edgeY + pitchCurve * (1f - abs(frac) * 0.45f)
                bandPath.reset()
                bandPath.moveTo(center.x - r * 1.05f, edgeY)
                bandPath.quadraticBezierTo(center.x, ctrlY, center.x + r * 1.05f, edgeY)
                val bandAlpha = if (b % 2 == 0) 0.24f else 0.14f
                drawPath(
                    path = bandPath,
                    color = if (b % 2 == 0) secondary.copy(alpha = bandAlpha) else rim.copy(alpha = bandAlpha),
                    style = Stroke(width = (r * 0.13f).coerceAtLeast(1.0f), cap = StrokeCap.Round)
                )
            }
        }

        // Great Red Spot for Jupiter (foreshortened near limb)
        if (planet.hasStormSpot && r >= 6f) {
            val theta = (phase * 2f * PI).toFloat()
            val cosT = cos(theta)
            if (cosT > -0.15f) {
                val spotX = center.x + sin(theta) * r * 0.62f
                val spotY = center.y + r * 0.26f + pitchCurve * 0.35f
                val foreshorten = cosT.coerceIn(0.25f, 1f)
                drawOval(
                    color = Color(0xFFD66A4A).copy(alpha = 0.84f * foreshorten),
                    topLeft = Offset(spotX - r * 0.22f * foreshorten, spotY - r * 0.12f),
                    size = Size(r * 0.44f * foreshorten, r * 0.24f)
                )
                drawOval(
                    color = Color(0xFFF0946E).copy(alpha = 0.45f * foreshorten),
                    topLeft = Offset(spotX - r * 0.11f * foreshorten, spotY - r * 0.06f),
                    size = Size(r * 0.22f * foreshorten, r * 0.12f)
                )
            }
        }

        // Earth continents, specular ocean glint, cloud wisps & polar ice caps
        if (planet == SolarPlanet.Earth && r >= 4.5f) {
            val theta = (phase * 2f * PI).toFloat()
            val shift = sin(theta) * r * 0.56f
            // Ocean specular glint facing the Sun
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = r * 0.24f,
                center = Offset(center.x + ux * r * 0.36f, center.y + uy * r * 0.36f)
            )
            drawOval(
                color = Color(0xFF3DA668).copy(alpha = 0.78f),
                topLeft = Offset(center.x - r * 0.44f + shift, center.y - r * 0.30f),
                size = Size(r * 0.52f, r * 0.40f)
            )
            drawOval(
                color = Color(0xFF4FB874).copy(alpha = 0.68f),
                topLeft = Offset(center.x + r * 0.06f - shift * 0.72f, center.y + r * 0.06f),
                size = Size(r * 0.42f, r * 0.34f)
            )
            // Cloud wisps
            drawOval(
                color = Color.White.copy(alpha = 0.32f),
                topLeft = Offset(center.x - r * 0.55f - shift * 0.4f, center.y - r * 0.12f),
                size = Size(r * 0.70f, r * 0.14f)
            )
            // Polar ice cap
            drawOval(
                color = Color.White.copy(alpha = 0.90f),
                topLeft = Offset(center.x - r * 0.44f, center.y - r * 0.96f),
                size = Size(r * 0.88f, r * 0.22f)
            )
        }

        // Craters for Mercury / Mars / Pluto
        if (planet.hasCraters && r >= 6f) {
            val craters = listOf(
                Triple(-0.32f, -0.22f, 0.16f),
                Triple(0.24f, 0.18f, 0.20f),
                Triple(-0.14f, 0.36f, 0.12f),
                Triple(0.36f, -0.28f, 0.11f),
            )
            val rotShift = sin((phase * 2f * PI).toFloat()) * r * 0.28f
            craters.forEach { (cxF, cyF, crF) ->
                val cr = r * crF
                val cPos = Offset(center.x + cxF * r + rotShift, center.y + cyF * r)
                drawCircle(color = Color.Black.copy(alpha = 0.36f), radius = cr, center = cPos)
                drawCircle(
                    color = rim.copy(alpha = 0.42f),
                    radius = cr,
                    center = cPos,
                    style = Stroke(width = (r * 0.036f).coerceAtLeast(0.7f))
                )
            }
            if (planet == SolarPlanet.Mars) {
                drawOval(
                    color = Color.White.copy(alpha = 0.84f),
                    topLeft = Offset(center.x - r * 0.34f, center.y - r * 0.96f),
                    size = Size(r * 0.68f, r * 0.19f)
                )
                drawOval(
                    color = Color.White.copy(alpha = 0.56f),
                    topLeft = Offset(center.x - r * 0.24f, center.y + r * 0.82f),
                    size = Size(r * 0.48f, r * 0.14f)
                )
            }
        }

        // True 3D terminator night-side shadow with sharper anti-solar crescent
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.34f),
                    Color.Black.copy(alpha = 0.93f)
                ),
                center = lightSpot,
                radius = r * 1.28f
            ),
            radius = r,
            center = center
        )
    }

    // Crisp Fresnel atmospheric rim crescent
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, rim.copy(alpha = 0.56f)),
            center = Offset(center.x - ux * r * 0.2f, center.y - uy * r * 0.2f),
            radius = r * 1.05f
        ),
        radius = r,
        center = center,
        style = Stroke(width = (r * 0.048f).coerceIn(0.8f, 2.0f))
    )

    // Front half of 3D rings (drawn in front of sphere)
    if (planet.hasRings) {
        drawRingArc3D(center, r, pitchDeg, frontHalf = true, rim = rim, isSaturn = planet == SolarPlanet.Saturn, sunUx = ux, sunUy = uy)
    }
    if (planet == SolarPlanet.Earth && r >= 5f) {
        drawEarthMoon3D(center, r, pitchDeg, spinDeg, frontHalf = true)
    }
}

private fun DrawScope.drawEarthMoon3D(
    earthCenter: Offset,
    earthRadius: Float,
    pitchDeg: Float,
    spinDeg: Float,
    frontHalf: Boolean,
) {
    val orbitAngle = Math.toRadians((spinDeg * 5.0).toDouble())
    val sinA = sin(orbitAngle).toFloat()
    val isFront = sinA >= 0f
    if (isFront != frontHalf) return
    val tiltAspect = sin(Math.toRadians(pitchDeg.toDouble())).toFloat().let {
        if (abs(it) < 0.22f) 0.22f else abs(it)
    }.coerceIn(0.22f, 0.72f)
    val orbitRx = earthRadius * 1.85f
    val orbitRy = orbitRx * tiltAspect
    val mx = earthCenter.x + cos(orbitAngle).toFloat() * orbitRx
    val my = earthCenter.y + sinA * orbitRy
    val moonR = (earthRadius * 0.22f * (0.88f + 0.24f * ((sinA + 1f) * 0.5f))).coerceAtLeast(1.6f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF0F3F8), Color(0xFFB5BDC9), Color(0xFF3E444E)),
            center = Offset(mx - moonR * 0.3f, my - moonR * 0.3f),
            radius = moonR * 1.4f
        ),
        radius = moonR,
        center = Offset(mx, my)
    )
}

private fun DrawScope.drawRingArc3D(
    center: Offset,
    planetRadius: Float,
    pitchDeg: Float,
    frontHalf: Boolean,
    rim: Color,
    isSaturn: Boolean,
    sunUx: Float,
    sunUy: Float,
) {
    val tiltAspect = (sin(Math.toRadians(pitchDeg.toDouble())).toFloat()).let {
        if (abs(it) < 0.16f) 0.16f else abs(it)
    }.coerceIn(0.16f, 0.78f)

    val outerRx = planetRadius * if (isSaturn) 2.42f else 1.85f
    val outerRy = outerRx * tiltAspect
    val cassiniRx = planetRadius * 1.98f
    val cassiniRy = cassiniRx * tiltAspect
    val innerRx = planetRadius * if (isSaturn) 1.58f else 1.42f
    val innerRy = innerRx * tiltAspect

    val startAngle = if (frontHalf) 0f else 180f
    rotate(degrees = -14f, pivot = center) {
        // Outer A-ring
        drawArc(
            color = rim.copy(alpha = if (frontHalf) 0.72f else 0.34f),
            startAngle = startAngle,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(center.x - outerRx, center.y - outerRy),
            size = Size(outerRx * 2f, outerRy * 2f),
            style = Stroke(width = (planetRadius * if (isSaturn) 0.22f else 0.12f).coerceAtLeast(1.4f))
        )
        if (isSaturn) {
            // Dark Cassini division gap between A-ring and B-ring
            drawArc(
                color = Color(0xFF020306).copy(alpha = if (frontHalf) 0.85f else 0.60f),
                startAngle = startAngle,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(center.x - cassiniRx, center.y - cassiniRy),
                size = Size(cassiniRx * 2f, cassiniRy * 2f),
                style = Stroke(width = (planetRadius * 0.085f).coerceAtLeast(1.0f))
            )
            // Bright inner B-ring
            drawArc(
                color = Color.White.copy(alpha = if (frontHalf) 0.56f else 0.24f),
                startAngle = startAngle,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(center.x - innerRx, center.y - innerRy),
                size = Size(innerRx * 2f, innerRy * 2f),
                style = Stroke(width = (planetRadius * 0.19f).coerceAtLeast(1.2f))
            )
        }
        // Anti-solar planet shadow cast onto rear ring arc
        if (!frontHalf) {
            val shadowAng = Math.toDegrees(kotlin.math.atan2((-sunUy).toDouble(), (-sunUx).toDouble())).toFloat()
            val normalizedStart = ((shadowAng - 24f + 360f) % 360f).coerceIn(180f, 320f)
            drawArc(
                color = Color.Black.copy(alpha = 0.78f),
                startAngle = normalizedStart,
                sweepAngle = 42f,
                useCenter = false,
                topLeft = Offset(center.x - outerRx, center.y - outerRy),
                size = Size(outerRx * 2f, outerRy * 2f),
                style = Stroke(width = (planetRadius * 0.34f).coerceAtLeast(2.0f))
            )
        }
    }
}
