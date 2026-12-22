package org.bxkr.octodiary.screens.navsections.marks

import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.rememberUpdatedState

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LocalActivity
import org.bxkr.octodiary.R
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.audio.rememberSoundPlayer
import org.bxkr.octodiary.components.MarkComp
import org.bxkr.octodiary.contentDependentActionLive
import org.bxkr.octodiary.formatToHumanDay
import org.bxkr.octodiary.getMarkConfig
import org.bxkr.octodiary.models.events.Mark.MarkCompanion.fromMarkListDate
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.parseSimpleLongDateOrNull
import org.bxkr.octodiary.PerformanceProfile
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassDivider
import org.bxkr.octodiary.ui.cosmic.LiquidGlassIconButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.ui.cosmic.OrganicAppear
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import org.bxkr.octodiary.watch.WatchFullScreenModal
import org.bxkr.octodiary.watch.WatchGradeSimulatorModal
import org.bxkr.octodiary.watch.watchRotaryScroll
import java.util.Locale
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import org.bxkr.octodiary.FeaturePrefs
import org.bxkr.octodiary.ui.cosmic.LocalGyroTilt
import org.bxkr.octodiary.ui.cosmic.RubberMass
import org.bxkr.octodiary.ui.cosmic.computeBlackHoleDisplacedPoint
import org.bxkr.octodiary.ui.cosmic.computeRubberPull
import kotlin.math.hypot
import org.bxkr.octodiary.demoScheduleDate
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.parseFromDay
import java.util.Date
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val REALTIME_TICK_MS = 60_000L

@Composable
fun CosmicSolarMarks(
    onOpenSubjectTab: (Long) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isDemo = context.isDemo
    val soundPlayer = rememberSoundPlayer()
    val filterState = remember { mutableStateOf(DateMarkFilterType.ByUpdated) }
    var selectedCluster by remember { mutableStateOf<SubjectPlanetCluster?>(null) }
    var inspectedEmptyPlanet by remember { mutableStateOf<Pair<SolarPlanet, Double>?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var dayOffset by remember { mutableIntStateOf(0) }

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
    LaunchedEffect(Unit) {
        contentDependentActionLive.postValue { DateMarkFilter(state = filterState) }
    }
    LaunchedEffect(isResumed) {
        if (isResumed) {
            nowMillis = System.currentTimeMillis()
            while (true) {
                delay(REALTIME_TICK_MS)
                nowMillis = System.currentTimeMillis()
            }
        }
    }

    // Strictly TODAY'S marks (in demo mode fallback to latest demo mark date if today has none)
    val rawMarksPayload = if (DataService.hasMarksDate) DataService.marksDate.payload else emptyList()
    val todayMarks = remember(rawMarksPayload, filterState.value, isDemo) {
        val all = rawMarksPayload
        val strictToday = filterTodayMarks(all, if (isDemo) demoScheduleDate else Date())
        val resolved = if (strictToday.isEmpty() && isDemo && all.isNotEmpty()) {
            val latestDay = all.maxOfOrNull { it.lessonDate.take(10) } ?: ""
            all.filter { it.lessonDate.startsWith(latestDay) }
        } else strictToday
        resolved.sortedByDescending {
            when (filterState.value) {
                DateMarkFilterType.ByUpdated -> it.updatedAt.parseSimpleLongDateOrNull()?.time ?: 0L
                DateMarkFilterType.ByLessonDate -> it.lessonDate.parseFromDayOrNull()?.time ?: 0L
            }
        }
    }

    val clusters = remember(todayMarks) {
        buildSolarSystemClusters(todayMarks, seed = 202607L)
    }
    val clusterByPlanet = remember(clusters) {
        clusters.groupBy { it.planet }.mapValues { (_, list) ->
            if (list.size == 1) list.first()
            else list.first().copy(
                subjectName = list.joinToString(" / ") { it.subjectName },
                marks = list.flatMap { it.marks }.sortedByDescending { it.updatedAt }
            )
        }
    }
    val realTimeAngles = remember(nowMillis, dayOffset) {
        computeRealTimePlanetAngles(nowMillis + dayOffset * 86_400_000L)
    }

    // Interactive 3D orbital camera (1-finger orbit yaw/pitch, 2-finger pinch up to 10x + pan, double-tap reset)
    val customization = org.bxkr.octodiary.LocalAppCustomization.current
    val metrics = LocalAdaptiveMetrics.current
    val effects = customization.effects
    val gyroTilt = LocalGyroTilt.current
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var yawDeg by remember { mutableFloatStateOf(24f) }
    var pitchDeg by remember { mutableFloatStateOf(38f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var focusedPlanet by remember { mutableStateOf<SolarPlanet?>(null) }
    var blackHolePos by remember { mutableStateOf<Offset?>(null) }
    var blackHoleActive by remember { mutableStateOf(false) }

    val starCount = when (metrics.effectiveTier) {
        PerformanceProfile.ECO -> 70
        PerformanceProfile.BALANCED -> 140
        else -> 260
    }
    val starSphere = remember(starCount) { generateStarSphere3D(starCount) }
    val spinTransition = rememberInfiniteTransition(label = "planet_3d_spin")
    val planetSpinDeg by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 48_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin_deg"
    )

    val planetDrags = remember { mutableStateMapOf<SolarPlanet, Offset>() }

    val eightPlanets = remember {
        listOf(
            SolarPlanet.Mercury,
            SolarPlanet.Venus,
            SolarPlanet.Earth,
            SolarPlanet.Mars,
            SolarPlanet.Jupiter,
            SolarPlanet.Saturn,
            SolarPlanet.Uranus,
            SolarPlanet.Neptune,
        )
    }
    val asteroidParticles = remember {
        val rng = Random(4209)
        List(72) {
            Triple(
                rng.nextFloat() * 2f * kotlin.math.PI.toFloat(),
                0.44f + rng.nextFloat() * 0.055f,
                0.8f + rng.nextFloat() * 1.1f
            )
        }
    }

    val solarCrownFocus = remember { FocusRequester() }
    LaunchedEffect(metrics.isWatch) {
        if (metrics.isWatch) {
            runCatching { solarCrownFocus.requestFocus() }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (metrics.isWatch) {
                    Modifier
                        .onRotaryScrollEvent { ev ->
                            val factor = if (ev.verticalScrollPixels > 0f) 1.12f else 0.89f
                            zoomScale = (zoomScale * factor).coerceIn(0.65f, 14f)
                            true
                        }
                        .focusRequester(solarCrownFocus)
                        .focusable()
                } else Modifier
            )
            .padding(bottom = when {
                metrics.isWatch -> 0.dp
                metrics.useNavRail -> 12.dp
                else -> 86.dp
            })
    ) {
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val maxHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val sunGyroX = gyroTilt.x * with(density) { 5.dp.toPx() }
        val sunGyroY = gyroTilt.y * with(density) { 5.dp.toPx() }

        val systemRadius = (minOf(maxWidthPx, maxHeightPx) * 0.44f * zoomScale)
            .coerceAtLeast(with(density) { 96.dp.toPx() })
        val orbitFractions = floatArrayOf(0.19f, 0.27f, 0.35f, 0.43f, 0.57f, 0.71f, 0.84f, 0.96f)

        val focusIdx = focusedPlanet?.let { eightPlanets.indexOf(it) } ?: -1
        val (focusWorldX, focusWorldZ) = if (focusIdx >= 0) {
            val fDeg = realTimeAngles[eightPlanets[focusIdx]] ?: (focusIdx * 45.0)
            val fRad = Math.toRadians(fDeg - 90.0)
            val fOrbitR = systemRadius * orbitFractions[focusIdx]
            (kotlin.math.cos(fRad) * fOrbitR).toFloat() to (kotlin.math.sin(fRad) * fOrbitR).toFloat()
        } else 0f to 0f

        val cx = maxWidthPx * 0.5f + panOffset.x + sunGyroX
        val cy = maxHeightPx * 0.5f + panOffset.y + sunGyroY
        val sunProj = projectPoint3D(
            x = -focusWorldX,
            y = 0f,
            z = -focusWorldZ,
            yawDeg = yawDeg,
            pitchDeg = pitchDeg,
            cx = cx,
            cy = cy,
            baseScale = systemRadius
        )
        val sunCenterX = sunProj.x
        val sunCenterY = sunProj.y
        val baseSunScale = (systemRadius * 0.088f).coerceIn(14f, 120f)
        val sunRadiusPx = (baseSunScale * sunProj.scale).coerceIn(14f, 120f)

        // Project all 8 planets with proportional world-scale radii (never larger than Sun!)
        val projectedPlanets = eightPlanets.mapIndexed { idx, planet ->
            val deg = realTimeAngles[planet] ?: (idx * 45.0)
            val rad = Math.toRadians(deg - 90.0)
            val orbitR = systemRadius * orbitFractions[idx]
            val wx = (kotlin.math.cos(rad) * orbitR).toFloat() - focusWorldX
            val wz = (kotlin.math.sin(rad) * orbitR).toFloat() - focusWorldZ
            val proj = projectPoint3D(wx, 0f, wz, yawDeg, pitchDeg, cx, cy, systemRadius)
            val depthPx = with(density) { (6f + idx * 1.3f).dp.toPx() }
            val drag = planetDrags[planet] ?: Offset.Zero
            val px = proj.x + gyroTilt.x * depthPx + drag.x
            val py = proj.y + gyroTilt.y * depthPx + drag.y
            val baseWeight = when (planet) {
                SolarPlanet.Jupiter -> 0.58f
                SolarPlanet.Saturn -> 0.50f
                SolarPlanet.Uranus, SolarPlanet.Neptune -> 0.36f
                SolarPlanet.Earth, SolarPlanet.Venus -> 0.33f
                else -> 0.24f
            }
            val rPx = (baseSunScale * baseWeight * proj.scale).coerceIn(5.5f, baseSunScale * 0.68f)
            Triple(planet, proj.copy(x = px, y = py), rPx)
        }

        val hitBodies = remember(projectedPlanets, sunProj, sunRadiusPx) {
            buildList {
                projectedPlanets.filter { it.second.visible }.forEach { (planet, proj, rPx) ->
                    add(SolarHitCircle(planet.name, proj.x, proj.y, proj.z, rPx))
                }
                if (sunProj.visible) {
                    add(SolarHitCircle("SUN", sunCenterX, sunCenterY, sunProj.z, sunRadiusPx))
                }
            }
        }

        val wellStrength by animateFloatAsState(
            targetValue = if (effects.blackHoleStarsEnabled && blackHoleActive && blackHolePos != null) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
            label = "bh_strength_3d"
        )
        val wellRadiusPx = with(density) { 210.dp.toPx() }

        val currentSystemRadius by rememberUpdatedState(systemRadius)

        // Unified 3D Deep-Space Canvas: Stars + Black Hole + Orbits + Unified Z-sorted Sun & Planets
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(effects.blackHoleStarsEnabled) {
                    if (!effects.blackHoleStarsEnabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        blackHolePos = down.position
                        blackHoleActive = true
                        while (true) {
                            val ev = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                            if (ch == null || !ch.pressed) break
                            blackHolePos = ch.position
                        }
                        blackHoleActive = false
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (kotlin.math.abs(zoom - 1f) > 0.01f) {
                            zoomScale = (zoomScale * zoom).coerceIn(0.55f, 10.0f)
                            val panLimit = (currentSystemRadius * 1.35f).coerceIn(320f, 3600f)
                            panOffset = Offset(
                                x = (panOffset.x + pan.x).coerceIn(-panLimit, panLimit),
                                y = (panOffset.y + pan.y).coerceIn(-panLimit, panLimit)
                            )
                        } else {
                            yawDeg = (yawDeg + pan.x * 0.35f) % 360f
                            pitchDeg = (pitchDeg + pan.y * 0.28f).coerceIn(-84f, 84f)
                        }
                    }
                }
                .pointerInput(hitBodies, realTimeAngles, clusterByPlanet) {
                    detectTapGestures(
                        onTap = { tap ->
                            val hit = hitTestSolarBodiesFrontToBack(
                                tapX = tap.x,
                                tapY = tap.y,
                                bodies = hitBodies,
                                minHitRadiusPx = with(density) { 24.dp.toPx() }
                            )
                            if (hit != null && hit.id != "SUN") {
                                val planet = SolarPlanet.values().firstOrNull { it.name == hit.id }
                                if (planet != null) {
                                    soundPlayer.play(CosmicSound.PlanetWhoosh)
                                    val cluster = clusterByPlanet[planet]
                                    if (cluster != null) {
                                        selectedCluster = cluster
                                    } else {
                                        inspectedEmptyPlanet = planet to (realTimeAngles[planet] ?: 0.0)
                                    }
                                }
                            }
                        },
                        onDoubleTap = {
                            focusedPlanet = null
                            zoomScale = 1f
                            yawDeg = 24f
                            pitchDeg = 38f
                            panOffset = Offset.Zero
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 1f || h <= 1f) return@Canvas

                // 1. 3D Spherical Starfield
                val bhPos = blackHolePos
                starSphere.forEach { star ->
                    val proj = projectStarSphere3D(
                        starX = star.x,
                        starY = star.y,
                        starZ = star.z,
                        yawDeg = yawDeg + gyroTilt.x * 6f,
                        pitchDeg = pitchDeg + gyroTilt.y * 6f,
                        width = w,
                        height = h
                    ) ?: return@forEach
                    val (sx, sy) = if (bhPos != null && wellStrength > 0.005f) {
                        computeBlackHoleDisplacedPoint(
                            homeX = proj.x,
                            homeY = proj.y,
                            wellX = bhPos.x,
                            wellY = bhPos.y,
                            radiusPx = wellRadiusPx,
                            strength = wellStrength
                        )
                    } else {
                        proj.x to proj.y
                    }
                    drawCircle(
                        color = Color.White.copy(alpha = (star.alpha * proj.scale).coerceIn(0.08f, 0.92f)),
                        radius = (star.radiusPx * proj.scale).coerceIn(0.6f, 3.2f),
                        center = Offset(sx, sy)
                    )
                }

                if (bhPos != null && wellStrength > 0.04f) {
                    val horizonR = with(density) { 22.dp.toPx() } * (0.75f + 0.35f * wellStrength)
                    drawCircle(color = Color.Black.copy(alpha = 0.78f * wellStrength), radius = horizonR * 0.75f, center = bhPos)
                    drawCircle(color = Color.White.copy(alpha = 0.42f * wellStrength), radius = horizonR, center = bhPos, style = Stroke(width = 1.1f))
                }

                // 2. 3D Projected Planetary Orbits
                orbitFractions.forEachIndexed { idx, frac ->
                    val orbitR = systemRadius * frac
                    val hasMarks = clusterByPlanet.containsKey(eightPlanets[idx])
                    val orbitPath = Path()
                    val steps = 56
                    var pathStarted = false
                    for (s in 0..steps) {
                        val ang = (s.toFloat() / steps) * 2f * kotlin.math.PI.toFloat()
                        val wx = kotlin.math.cos(ang) * orbitR - focusWorldX
                        val wz = kotlin.math.sin(ang) * orbitR - focusWorldZ
                        val pt = projectPoint3D(wx, 0f, wz, yawDeg, pitchDeg, cx, cy, systemRadius)
                        if (pt.visible) {
                            if (!pathStarted) {
                                orbitPath.moveTo(pt.x, pt.y)
                                pathStarted = true
                            } else {
                                orbitPath.lineTo(pt.x, pt.y)
                            }
                        } else {
                            pathStarted = false
                        }
                    }
                    drawPath(
                        path = orbitPath,
                        color = Color.White.copy(alpha = if (hasMarks) 0.30f else 0.11f),
                        style = Stroke(width = if (hasMarks) 1.25f else 0.75f)
                    )
                }

                // 3. Asteroid belt
                asteroidParticles.forEach { (angle, frac, rPx) ->
                    val ar = systemRadius * (frac + 0.045f)
                    val wx = kotlin.math.cos(angle) * ar - focusWorldX
                    val wz = kotlin.math.sin(angle) * ar - focusWorldZ
                    val pt = projectPoint3D(wx, 0f, wz, yawDeg, pitchDeg, cx, cy, systemRadius)
                    if (pt.visible) {
                        drawCircle(
                            color = Color.White.copy(alpha = (0.24f * pt.scale).coerceIn(0.06f, 0.45f)),
                            radius = (rPx * pt.scale).coerceAtLeast(0.6f),
                            center = Offset(pt.x, pt.y)
                        )
                    }
                }

                // 4. Unified Z-sorted Sun & Planets (back-to-front painter's order so Sun occludes rear planets!)
                val renderQueue = buildList<SolarDepthItem<Triple<SolarPlanet, ProjectedPoint, Float>?>> {
                    if (sunProj.visible) {
                        add(SolarDepthItem("SUN", sunProj.z, isSun = true, payload = null))
                    }
                    projectedPlanets.filter { it.second.visible }.forEach { entry ->
                        add(SolarDepthItem(entry.first.name, entry.second.z, isSun = false, payload = entry))
                    }
                }
                val orderedBodies = sortSolarRenderOrder(renderQueue)

                orderedBodies.forEach { item ->
                    if (item.isSun) {
                        drawHighDetailSun3D(
                            center = Offset(sunCenterX, sunCenterY),
                            radiusPx = sunRadiusPx,
                            spinDeg = planetSpinDeg
                        )
                    } else {
                        val (planet, proj, rPx) = item.payload ?: return@forEach
                        val hasToday = clusterByPlanet.containsKey(planet)
                        if (hasToday) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.72f),
                                radius = rPx * 1.44f,
                                center = Offset(proj.x, proj.y),
                                style = Stroke(width = 1.2f)
                            )
                        }
                        val lightZDir = ((sunProj.z - proj.z) / systemRadius.coerceAtLeast(1f)).coerceIn(-0.8f, 0.8f)
                        drawDetailedPlanet3D(
                            planet = planet,
                            center = Offset(proj.x, proj.y),
                            radiusPx = rPx,
                            sunScreenPos = Offset(sunCenterX, sunCenterY),
                            yawDeg = yawDeg,
                            pitchDeg = pitchDeg,
                            spinDeg = planetSpinDeg,
                            lightZDir = lightZDir
                        )
                    }
                }
            }

            // Smart callout labels only for planets NOT occluded directly behind the Sun disc
            projectedPlanets.forEach { (planet, proj, rPx) ->
                val cluster = clusterByPlanet[planet]
                val occludedBySun = sunProj.visible && proj.z < sunProj.z &&
                    hypot(proj.x - sunCenterX, proj.y - sunCenterY) < (sunRadiusPx * 0.92f)
                if (cluster != null && proj.visible && !occludedBySun) {
                    val marksStr = cluster.marks.joinToString(", ") { it.value }
                    val labelLeft = (proj.x + rPx + 6f).coerceIn(
                        4f,
                        (maxWidthPx - with(density) { 126.dp.toPx() }).coerceAtLeast(4f)
                    )
                    val labelTop = (proj.y - rPx - 14f).coerceIn(4f, (maxHeightPx - 40f).coerceAtLeast(4f))
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(labelLeft.roundToInt(), labelTop.roundToInt()) }
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xEB050505))
                            .border(0.85.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                            .clickable {
                                soundPlayer.play(CosmicSound.PlanetWhoosh)
                                selectedCluster = cluster
                            }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${cluster.subjectName.take(10)} · $marksStr",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        val watchMetrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current

        // One-finger +/- zoom controls on Xiaomi Watch 2 right inner chord
        if (watchMetrics.isWatch) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xEB080808))
                        .border(0.75.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                        .clickable {
                            soundPlayer.play(CosmicSound.SoftTap)
                            zoomScale = (zoomScale * 1.45f).coerceIn(0.65f, 14f)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xEB080808))
                        .border(0.75.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                        .clickable {
                            soundPlayer.play(CosmicSound.SoftTap)
                            zoomScale = (zoomScale / 1.45f).coerceIn(0.65f, 14f)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("-", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Floating camera reset / zoom telemetry pill when zoomed, orbited, or focused
        AnimatedVisibility(
            visible = zoomScale != 1f || panOffset != Offset.Zero || focusedPlanet != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (watchMetrics.isWatch) Alignment.TopCenter else Alignment.TopEnd)
                .padding(
                    top = if (watchMetrics.isWatch) 4.dp else 10.dp,
                    end = if (watchMetrics.isWatch) 0.dp else 12.dp
                )
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xEB050505))
                    .border(0.75.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    .clickable {
                        soundPlayer.play(CosmicSound.SoftTap)
                        focusedPlanet = null
                        zoomScale = 1f
                        yawDeg = 24f
                        pitchDeg = 38f
                        panOffset = Offset.Zero
                    }
                    .padding(horizontal = if (watchMetrics.isWatch) 9.dp else 12.dp, vertical = if (watchMetrics.isWatch) 3.dp else 6.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "%.1f× · сброс", zoomScale),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (watchMetrics.isWatch) 9.sp else 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White
                )
            }
        }

        // Orbital Time Machine + Quiet telemetry stack at bottom
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (watchMetrics.isWatch) watchMetrics.roundBottomPadding + 2.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (watchMetrics.isWatch) 3.dp else 6.dp)
        ) {
            val timeOffsets = remember(watchMetrics.isWatch) {
                if (watchMetrics.isWatch) {
                    listOf(-7 to "-7д", 0 to "Сег.", 7 to "+7д")
                } else {
                    listOf(-30 to "-30д", -7 to "-7д", 0 to "Сегодня", 7 to "+7д", 30 to "+30д")
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (watchMetrics.isWatch) 4.dp else 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                timeOffsets.forEach { (offsetDays, label) ->
                    val selected = dayOffset == offsetDays
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) Color.White else Color(0xEB050505))
                            .border(
                                0.75.dp,
                                if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                CircleShape
                            )
                            .clickable {
                                soundPlayer.play(CosmicSound.SoftTap)
                                dayOffset = offsetDays
                            }
                            .padding(
                                horizontal = if (watchMetrics.isWatch) 7.dp else 9.dp,
                                vertical = if (watchMetrics.isWatch) 2.dp else 4.dp
                            )
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (watchMetrics.isWatch) 9.sp else 10.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (selected) Color.Black else Color.White.copy(alpha = 0.82f)
                        )
                    }
                }
            }
            if (!watchMetrics.isWatch) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xEB050505))
                        .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    val epochSuffix = when {
                        dayOffset > 0 -> " · +${dayOffset}д"
                        dayOffset < 0 -> " · ${dayOffset}д"
                        else -> ""
                    }
                    val statusText = String.format(
                        Locale.US,
                        "Оценок сегодня: %d%s · Азимут %.0f° · Наклон %.0f° · %.1f×",
                        todayMarks.size,
                        epochSuffix,
                        ((yawDeg % 360f) + 360f) % 360f,
                        pitchDeg,
                        zoomScale
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }

    val activeCluster = selectedCluster
    if (activeCluster != null) {
        PlanetMarksDetailDialog(
            cluster = activeCluster,
            orbitPhase = 0.8f,
            onInspect3D = {
                focusedPlanet = activeCluster.planet
                zoomScale = 10.0f
                panOffset = Offset.Zero
                selectedCluster = null
            },
            onOpenSubject = {
                selectedCluster = null
                onOpenSubjectTab(activeCluster.subjectId)
            },
            onDismiss = {
                soundPlayer.play(CosmicSound.SoftTap)
                selectedCluster = null
            }
        )
    }

    val emptyPlanetInfo = inspectedEmptyPlanet
    if (emptyPlanetInfo != null) {
        val (planet, lonDeg) = emptyPlanetInfo
        val isWatchModal = metrics.isWatch
        Dialog(
            onDismissRequest = { inspectedEmptyPlanet = null },
            properties = DialogProperties(usePlatformDefaultWidth = !isWatchModal)
        ) {
            if (isWatchModal) {
                WatchFullScreenModal(
                    title = planet.nameRu,
                    onDismiss = { inspectedEmptyPlanet = null }
                ) {
                    val emptyScroll = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .watchRotaryScroll(emptyScroll)
                            .verticalScroll(emptyScroll)
                            .padding(
                                top = metrics.roundTopPadding + 4.dp,
                                bottom = metrics.roundBottomPadding,
                                start = 14.dp,
                                end = 14.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SatellitePlanetSphere(
                            planet = planet,
                            lightAngleRad = -0.7f,
                            hasTodayMarks = false,
                            size = 44.dp
                        )
                        Text(
                            text = planet.nameRu,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = String.format(Locale.US, "Долгота: %.1f°", lonDeg),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = Color.White.copy(alpha = 0.65f)
                        )
                        Text(
                            text = "Оценок за сегодня нет",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.55f)
                        )
                        LiquidGlassPill(
                            selected = true,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            onClick = {
                                focusedPlanet = planet
                                zoomScale = 10.0f
                                panOffset = Offset.Zero
                                inspectedEmptyPlanet = null
                            }
                        ) {
                            Text("3D Обзор 10×", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SatellitePlanetSphere(
                        planet = planet,
                        lightAngleRad = -0.7f,
                        hasTodayMarks = false,
                        size = 46.dp
                    )
                    Column {
                        Text(
                            text = planet.nameRu,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = String.format(Locale.US, "Гелиоцентр. долгота: %.1f°", lonDeg),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = Color.White.copy(alpha = 0.65f)
                        )
                        Text(
                            text = "Оценок за сегодня нет",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.50f)
                        )
                        Spacer(Modifier.height(8.dp))
                        LiquidGlassPill(
                            selected = true,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                            onClick = {
                                focusedPlanet = planet
                                zoomScale = 10.0f
                                panOffset = Offset.Zero
                                inspectedEmptyPlanet = null
                            }
                        ) {
                            Text(
                                text = "3D Обзор 10×",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun SatellitePlanetSphere(
    planet: SolarPlanet,
    lightAngleRad: Float,
    sunScreenPos: Offset = Offset.Zero,
    yawDeg: Float = 24f,
    pitchDeg: Float = 38f,
    spinDeg: Float = 0f,
    hasTodayMarks: Boolean,
    size: Dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (w <= 1f || h <= 1f) return@Canvas
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = (minOf(w, h) * 0.36f).coerceAtLeast(2f)

        if (hasTodayMarks) {
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = r * 1.48f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.4f)
            )
        }

        val effectiveSun = if (sunScreenPos == Offset.Zero) {
            Offset(cx + kotlin.math.cos(lightAngleRad) * r * 4f, cy + kotlin.math.sin(lightAngleRad) * r * 4f)
        } else {
            Offset(
                cx + (sunScreenPos.x - cx) * 0.05f,
                cy + (sunScreenPos.y - cy) * 0.05f
            )
        }

        drawDetailedPlanet3D(
            planet = planet,
            center = Offset(cx, cy),
            radiusPx = r,
            sunScreenPos = effectiveSun,
            yawDeg = yawDeg,
            pitchDeg = pitchDeg,
            spinDeg = spinDeg
        )

        if (planet == SolarPlanet.Earth) {
            drawCircle(
                color = Color(0xFFD6DCE5),
                radius = (r * 0.20f).coerceAtLeast(1.5f),
                center = Offset(cx + r * 1.42f, cy - r * 0.90f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectPlanetClusterNode(
    cluster: SubjectPlanetCluster,
    orbitPhase: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "planet_press"
    )

    val planet = cluster.planet
    val planetSize = (92f * planet.sizeMultiplier).dp

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            ProceduralPlanetCanvas(
                planet = planet,
                phase = orbitPhase + cluster.orbitIndex,
                size = planetSize
            )

            // Orbiting mark pearls right across/around the planet rim
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                cluster.marks.take(6).forEach { m ->
                    PlanetMarkPearl(
                        value = m.value,
                        weight = m.weight,
                        accent = Color(planet.rimHex)
                    )
                }
                if (cluster.marks.size > 6) {
                    PlanetMarkPearl(
                        value = "+${cluster.marks.size - 6}",
                        weight = 1,
                        accent = Color.White
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        LiquidGlassPill(
            selected = false,
            accentGlow = Color(planet.primaryHex),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
            onClick = null
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = cluster.subjectName,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${planet.nameRu} • ${cluster.marks.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color(planet.rimHex).copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun PlanetMarkPearl(
    value: String,
    weight: Int,
    accent: Color,
) {
    val gradeColor = when (value.trim()) {
        "5" -> Color(0xFF69F0AE)
        "4" -> Color(0xFF7AD7FF)
        "3" -> Color(0xFFFFCB6B)
        "2", "1" -> Color(0xFFFF6B81)
        else -> accent
    }
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xE805080E))
            .border(1.2.dp, gradeColor.copy(alpha = 0.85f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                ),
                color = gradeColor
            )
            if (weight > 1) {
                Text(
                    text = weight.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = Color.White.copy(alpha = 0.82f),
                    modifier = Modifier.padding(start = 1.dp)
                )
            }
        }
    }
}

@Composable
fun ProceduralPlanetCanvas(
    planet: SolarPlanet,
    phase: Float,
    size: Dp,
) {
    val primary = Color(planet.primaryHex)
    val secondary = Color(planet.secondaryHex)
    val rim = Color(planet.rimHex)
    val sphereClip = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (w <= 1f || h <= 1f) return@Canvas
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = (minOf(w, h) * 0.38f).coerceAtLeast(1f)

        // Atmospheric corona glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    rim.copy(alpha = 0.30f),
                    primary.copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r * 1.48f
            ),
            radius = r * 1.48f,
            center = Offset(cx, cy)
        )

        // Back half of planetary rings (behind sphere)
        if (planet.hasRings) {
            rotate(degrees = -18f, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            rim.copy(alpha = 0.45f),
                            primary.copy(alpha = 0.32f),
                            Color.Transparent
                        )
                    ),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 1.55f, cy - r * 0.34f),
                    size = Size(r * 3.10f, r * 0.68f),
                    style = Stroke(width = r * 0.22f)
                )
            }
        }

        // Planetary body with clipped surface features
        sphereClip.reset()
        sphereClip.addOval(Rect(cx - r, cy - r, cx + r, cy + r))
        clipPath(sphereClip) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(rim, primary, secondary, Color(0xFF04060A)),
                    center = Offset(cx - r * 0.34f, cy - r * 0.34f),
                    radius = r * 1.45f
                ),
                radius = r,
                center = Offset(cx, cy)
            )

            if (planet.hasBands) {
                for (band in -2..2) {
                    val by = cy + band * (r * 0.26f) + sin(phase + band) * 2.5f
                    drawLine(
                        color = secondary.copy(alpha = 0.32f),
                        start = Offset(cx - r, by),
                        end = Offset(cx + r, by + r * 0.08f),
                        strokeWidth = r * 0.14f
                    )
                }
            }

            if (planet.hasCraters) {
                drawCircle(
                    color = secondary.copy(alpha = 0.42f),
                    radius = r * 0.17f,
                    center = Offset(cx - r * 0.22f, cy + r * 0.12f)
                )
                drawCircle(
                    color = secondary.copy(alpha = 0.34f),
                    radius = r * 0.11f,
                    center = Offset(cx + r * 0.28f, cy - r * 0.24f)
                )
                drawCircle(
                    color = rim.copy(alpha = 0.22f),
                    radius = r * 0.09f,
                    center = Offset(cx + r * 0.12f, cy + r * 0.34f)
                )
            }

            if (planet.hasStormSpot) {
                drawOval(
                    color = Color(0xFFD95B38).copy(alpha = 0.72f),
                    topLeft = Offset(cx - r * 0.15f, cy + r * 0.12f),
                    size = Size(r * 0.36f, r * 0.20f)
                )
            }

            // Earth cloud swirl wisps
            if (planet == SolarPlanet.Earth) {
                drawOval(
                    color = Color.White.copy(alpha = 0.36f),
                    topLeft = Offset(cx - r * 0.55f, cy - r * 0.28f),
                    size = Size(r * 0.78f, r * 0.18f)
                )
                drawOval(
                    color = Color(0xFF56E39F).copy(alpha = 0.35f),
                    topLeft = Offset(cx - r * 0.10f, cy - r * 0.06f),
                    size = Size(r * 0.55f, r * 0.44f)
                )
            }
        }

        // Specular atmosphere rim highlight
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.55f),
                    rim.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r)
            ),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.6f)
        )

        // Front half of planetary rings (passing across the planet equator!)
        if (planet.hasRings) {
            rotate(degrees = -18f, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            rim.copy(alpha = 0.85f),
                            Color.White.copy(alpha = 0.65f),
                            rim.copy(alpha = 0.85f),
                            Color.Transparent
                        )
                    ),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 1.55f, cy - r * 0.34f),
                    size = Size(r * 3.10f, r * 0.68f),
                    style = Stroke(width = r * 0.18f, cap = StrokeCap.Round)
                )
            }
        }
    }
}

@Composable
private fun SolarCoronaSunEmblem(phase: Float, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        if (this.size.width <= 1f || this.size.height <= 1f) return@Canvas
        val r = (minOf(this.size.width, this.size.height) * 0.45f).coerceAtLeast(1f)
        val c = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFF5CC),
                    Color(0xFFFFC14D),
                    Color(0xFFFF7D29).copy(alpha = 0.25f),
                    Color.Transparent
                ),
                center = c,
                radius = (r * (1.05f + 0.10f * sin(phase * 2f))).coerceAtLeast(1f)
            ),
            radius = r * 1.15f,
            center = c
        )
        drawCircle(
            color = Color(0xFFFFF4D1),
            radius = r * 0.48f,
            center = c
        )
    }
}

@Composable
private fun PlanetMarksDetailDialog(
    cluster: SubjectPlanetCluster,
    orbitPhase: Float,
    onInspect3D: () -> Unit,
    onOpenSubject: () -> Unit,
    onDismiss: () -> Unit,
) {
    val anim = remember(cluster.subjectId) { Animatable(0f) }
    LaunchedEffect(cluster.subjectId) {
        anim.snapTo(0f)
        anim.animateTo(
            1f,
            spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)
        )
    }
    val planet = cluster.planet
    val planetColor = Color(planet.primaryHex)
    val markConfig = getMarkConfig()

    val numericAvg = remember(cluster.marks) {
        val pairs = cluster.marks.mapNotNull { m ->
            val v = m.value.toIntOrNull() ?: return@mapNotNull null
            v to m.weight.coerceAtLeast(1)
        }
        if (pairs.isEmpty()) null
        else {
            val wSum = pairs.sumOf { it.second }
            val total = pairs.sumOf { it.first * it.second }
            String.format(Locale.US, "%.2f", total.toDouble() / wSum.toDouble())
        }
    }

    val watchMetrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current
    var showSimulator by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        if (showSimulator) {
            WatchGradeSimulatorModal(
                initialSubjectId = cluster.subjectId,
                onDismiss = { showSimulator = false }
            )
            return@Dialog
        }
        if (watchMetrics.isWatch) {
            WatchFullScreenModal(
                title = cluster.subjectName,
                onDismiss = onDismiss
            ) {
                val dlgScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .watchRotaryScroll(dlgScroll)
                        .verticalScroll(dlgScroll)
                        .padding(
                            top = watchMetrics.roundTopPadding + 4.dp,
                            bottom = watchMetrics.roundBottomPadding,
                            start = 12.dp,
                            end = 12.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ProceduralPlanetCanvas(planet = planet, phase = orbitPhase, size = 44.dp)
                    Text(
                        text = cluster.subjectName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2
                    )
                    if (numericAvg != null) {
                        Text(
                            text = "${stringResource(R.string.overall_gpa)}: $numericAvg",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                    cluster.marks.forEach { mark ->
                        LiquidGlassCard(
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            accentGlow = planetColor
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MarkComp(
                                    mark = fromMarkListDate(mark),
                                    subjectId = mark.subjectId,
                                    markConfig = markConfig
                                )
                                Column(Modifier.padding(start = 6.dp)) {
                                    Text(
                                        text = mark.controlFormName.ifBlank { stringResource(R.string.marks) },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = mark.lessonDate.parseFromDayOrNull()?.formatToHumanDay() ?: mark.lessonDate,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.60f)
                                    )
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LiquidGlassPill(
                            selected = true,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            onClick = onInspect3D
                        ) {
                            Text("3D 10×", style = MaterialTheme.typography.labelSmall)
                        }
                        LiquidGlassPill(
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            onClick = { showSimulator = true }
                        ) {
                            Text("Балл", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    LiquidGlassPill(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        onClick = onOpenSubject
                    ) {
                        Text(stringResource(R.string.open_subject_marks), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            return@Dialog
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.84f * anim.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 16.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .graphicsLayer {
                        val s = 0.48f + 0.52f * anim.value
                        scaleX = s
                        scaleY = s
                        alpha = anim.value.coerceIn(0f, 1f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                accentGlow = planetColor,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            ProceduralPlanetCanvas(planet = planet, phase = orbitPhase, size = 68.dp)
                            Column {
                                Text(
                                    text = planet.nameRu,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.62f)
                                )
                                KineticLetterText(
                                    text = cluster.subjectName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    triggerKey = cluster.subjectId
                                )
                                if (numericAvg != null) {
                                    Text(
                                        text = "${stringResource(R.string.overall_gpa)}: $numericAvg",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        LiquidGlassIconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
                        }
                    }

                    LiquidGlassDivider(accentGlow = planetColor)

                    cluster.marks.forEachIndexed { idx, mark ->
                        OrganicAppear(visible = true, index = idx + 1) {
                            LiquidGlassCard(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                accentGlow = planetColor
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        MarkComp(
                                            mark = fromMarkListDate(mark),
                                            subjectId = mark.subjectId,
                                            markConfig = markConfig
                                        )
                                        Column(Modifier.padding(start = 6.dp)) {
                                            Text(
                                                text = mark.controlFormName.ifBlank { stringResource(R.string.marks) },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = Color.White
                                            )
                                            val lessonDateStr = mark.lessonDate.parseFromDayOrNull()?.formatToHumanDay() ?: mark.lessonDate
                                            Text(
                                                text = lessonDateStr,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.65f)
                                            )
                                        }
                                    }
                                    if (mark.comment.isNotBlank()) {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.80f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassButton(
                            text = "3D Обзор 10×",
                            modifier = Modifier.weight(1f),
                            onClick = onInspect3D
                        )
                        LiquidGlassButton(
                            text = stringResource(R.string.open_subject_marks),
                            modifier = Modifier.weight(1.3f),
                            accentGlow = planetColor,
                            onClick = onOpenSubject
                        )
                    }
                }
            }
        }
    }
}
