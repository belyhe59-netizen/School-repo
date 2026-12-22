package org.bxkr.octodiary

import android.content.Context
import androidx.annotation.Keep
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Keep
enum class LessonsViewMode(val labelRu: String) {
    BUBBLES("Пузыри"),
    LIST("Список"),
    CABLE("Лента"),
    CUSTOM("Конструктор"),
}

@Keep
enum class MarksViewMode(val labelRu: String) {
    SOLAR_3D("Планеты 3D"),
    LIST("Список"),
    CUSTOM("Конструктор"),
}

@Keep
enum class HomeworksViewMode(val labelRu: String) {
    CONSTELLATION("Звёзды"),
    LIST("Список"),
    CUSTOM("Конструктор"),
}

@Keep
enum class DashboardViewMode(val labelRu: String) {
    NOTHING("Сводка"),
    COMPACT("Компактно"),
    CUSTOM("Конструктор"),
}

@Keep
enum class ButtonVisualStyle(val labelRu: String) {
    LIQUID_GLASS("Стекло"),
    NOTHING_DOTS("Контур"),
    CUSTOM("Свой"),
}

@Keep
enum class FontPreset(val labelRu: String) {
    NOTHING_TECH("Технический"),
    SYSTEM("Системный"),
    MONOSPACE("Моноширинный"),
    SERIF("Классический"),
}

@Keep
enum class LoadingStyle(val labelRu: String) {
    NOTHING_DOTS("Точечная матрица"),
    MINIMAL("Минимализм"),
    COMPACT("Компактный"),
}

@Keep
enum class CustomShapePreset(val labelRu: String) {
    CIRCLE("Круг"),
    PILL("Капсула"),
    ROUNDED_RECT("Прямоуг."),
    HEXAGON("Шестиуг."),
    DIAMOND("Ромб"),
    DRAWN("Своя форма"),
}

@Keep
enum class WeatherType(val labelRu: String) {
    OFF("Выкл"),
    SNOW("Снег"),
    RAIN("Дождь"),
    LEAVES("Листопад"),
    BUTTERFLIES("Бабочки"),
    SAKURA("Сакура"),
}

@Keep
enum class NetworkRouteMode(val labelRu: String) {
    AUTO("Авто"),
    VPN_COMPAT("Совместимость с VPN"),
    CUSTOM_PROXY("Свой прокси"),
}

@Keep
enum class PerformanceProfile(val labelRu: String) {
    AUTO("Авто"),
    HIGH("Максимум"),
    BALANCED("Баланс"),
    ECO("Эко (слабое устройство)"),
}

@Keep
data class NormalizedPoint(
    val x: Float = 0.5f,
    val y: Float = 0.5f,
)

@Keep
data class FieldSlotConfig(
    val visible: Boolean = true,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
)

@Keep
data class ElementOverride(
    val visible: Boolean = true,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1.0f,
)

@Keep
data class EffectsConfig(
    val liquidGlassEnabled: Boolean = true,
    val animationsEnabled: Boolean = true,
    val windowAnimationsEnabled: Boolean = true,
    val waveRepulsionEnabled: Boolean = true,
    val blackHoleStarsEnabled: Boolean = true,
    val constellationThreadsEnabled: Boolean = true,
    val gyroscopeEnabled: Boolean = true,
    val rubberPhysicsEnabled: Boolean = true,
)

@Keep
data class NetworkSyncConfig(
    val routeMode: NetworkRouteMode = NetworkRouteMode.AUTO,
    val proxyHost: String = "",
    val proxyPort: Int = 8080,
    val proxyIsSocks: Boolean = false,
    val bgSyncEnabled: Boolean = true,
    val bgSyncIntervalMinutes: Int = 5,
)

@Keep
data class LessonCustomLayout(
    val shapePreset: CustomShapePreset = CustomShapePreset.ROUNDED_RECT,
    val cornerRadiusDp: Float = 20f,
    val showBreakLine: Boolean = true,
    val showDayProgress: Boolean = true,
    val showConnectorLines: Boolean = true,
    val showHomeworkBadge: Boolean = true,
    val titleSlot: FieldSlotConfig = FieldSlotConfig(visible = true, offsetX = 0f, offsetY = -0.14f, scale = 1.0f),
    val roomSlot: FieldSlotConfig = FieldSlotConfig(visible = true, offsetX = 0f, offsetY = 0.16f, scale = 0.92f),
    val timeSlot: FieldSlotConfig = FieldSlotConfig(visible = true, offsetX = 0f, offsetY = 0.34f, scale = 0.85f),
    val numberSlot: FieldSlotConfig = FieldSlotConfig(visible = true, offsetX = -0.34f, offsetY = -0.28f, scale = 0.9f),
)

@Keep
data class ButtonsCustomConfig(
    val style: ButtonVisualStyle = ButtonVisualStyle.LIQUID_GLASS,
    val scale: Float = 1.0f,
    val cornerRadiusDp: Float = 16f,
    val liquidGlassOverflow: Float = 1.0f,
    val showTopProfileBtn: Boolean = true,
    val showTopCalendarBtn: Boolean = true,
    val showTopAddEventBtn: Boolean = true,
    val showTopFilterBtn: Boolean = true,
    val showTodayBtn: Boolean = true,
    val showWeekArrows: Boolean = true,
    val showBottomNavLabels: Boolean = true,
)

@Keep
data class LoadingScreenConfig(
    val style: LoadingStyle = LoadingStyle.NOTHING_DOTS,
    val showClock: Boolean = true,
    val showFacts: Boolean = true,
    val customTitle: String = "Loading",
    val customFactsRaw: String = "",
)

@Keep
data class WeatherConfig(
    val type: WeatherType = WeatherType.OFF,
    val particleCount: Int = 48,
    val speed: Float = 1.0f,
    val sizeScale: Float = 1.0f,
    val brightness: Float = 0.78f,
    val wind: Float = 0.15f,
    val reactToGyro: Boolean = true,
)

@Keep
data class AppCustomization(
    val lessonsViewMode: LessonsViewMode = LessonsViewMode.BUBBLES,
    val marksViewMode: MarksViewMode = MarksViewMode.SOLAR_3D,
    val homeworksViewMode: HomeworksViewMode = HomeworksViewMode.CONSTELLATION,
    val dashboardViewMode: DashboardViewMode = DashboardViewMode.NOTHING,
    val fontPreset: FontPreset = FontPreset.NOTHING_TECH,
    val lessonCustomLayout: LessonCustomLayout = LessonCustomLayout(),
    val buttons: ButtonsCustomConfig = ButtonsCustomConfig(),
    val loadingScreen: LoadingScreenConfig = LoadingScreenConfig(),
    val weather: WeatherConfig = WeatherConfig(),
    val effects: EffectsConfig = EffectsConfig(),
    val network: NetworkSyncConfig = NetworkSyncConfig(),
    val elementOverrides: Map<String, ElementOverride> = emptyMap(),
    val drawnPolygon: List<NormalizedPoint> = emptyList(),
    val shakeChaosEnabled: Boolean = true,
    val performanceProfile: PerformanceProfile = PerformanceProfile.AUTO,
    val showMascot: Boolean = true,
    val showGradeRadar: Boolean = true,
    val showWatchBezelTicks: Boolean = true,
    val wristBellHapticsEnabled: Boolean = true,
    val gpaFiveThreshold: Double = 4.65,
    val gpaFourThreshold: Double = 3.65,
    val bellPresetId: String = BellPreset.STANDARD_830.name,
    val showUpcomingTestsCard: Boolean = true,
    val showAttendanceCard: Boolean = true,
    val showGdzHelper: Boolean = true,
    val gdzOpenInWebView: Boolean = false,
    val gdzProviderId: String = org.bxkr.octodiary.domain.GdzSearchProvider.GDZ_CATALOG.name,
    val gdzGradeOverride: Int = 0,
)

@Keep
data class NamedConfig(
    val name: String = "",
    val config: AppCustomization = AppCustomization(),
)

val LocalAppCustomization = compositionLocalOf { AppCustomization() }

fun FontPreset.toFontFamily(): FontFamily = when (this) {
    FontPreset.NOTHING_TECH -> FontFamily.Monospace
    FontPreset.SYSTEM -> FontFamily.SansSerif
    FontPreset.MONOSPACE -> FontFamily.Monospace
    FontPreset.SERIF -> FontFamily.Serif
}

/**
 * Normalizes user-drawn strokes into bounding box [0.06f..0.94f] with at most 48 vertices
 * so custom shapes render crisply at any card or button size.
 */
fun normalizeDrawnPolygon(points: List<NormalizedPoint>): List<NormalizedPoint> {
    if (points.size < 3) return emptyList()
    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    points.forEach { p ->
        if (p.x < minX) minX = p.x
        if (p.x > maxX) maxX = p.x
        if (p.y < minY) minY = p.y
        if (p.y > maxY) maxY = p.y
    }
    val spanX = (maxX - minX).coerceAtLeast(1e-4f)
    val spanY = (maxY - minY).coerceAtLeast(1e-4f)
    val maxPoints = 48
    val step = if (points.size > maxPoints) points.size.toFloat() / maxPoints else 1f
    val sampled = buildList {
        var idx = 0f
        while (idx < points.size && size < maxPoints) {
            val p = points[idx.toInt()]
            val nx = 0.06f + ((p.x - minX) / spanX) * 0.88f
            val ny = 0.06f + ((p.y - minY) / spanY) * 0.88f
            add(NormalizedPoint(nx.coerceIn(0.02f, 0.98f), ny.coerceIn(0.02f, 0.98f)))
            idx += step
        }
    }
    return if (sampled.size >= 3) sampled else emptyList()
}

fun resolveCustomShape(
    preset: CustomShapePreset,
    cornerDp: Float,
    drawnPolygon: List<NormalizedPoint>,
): Shape = when (preset) {
    CustomShapePreset.CIRCLE -> CircleShape
    CustomShapePreset.PILL -> CircleShape
    CustomShapePreset.ROUNDED_RECT -> RoundedCornerShape(cornerDp.coerceIn(2f, 36f).dp)
    CustomShapePreset.HEXAGON -> GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val rx = w * 0.48f
        val ry = h * 0.48f
        for (i in 0 until 6) {
            val angle = Math.toRadians((60.0 * i) - 30.0)
            val x = cx + (cos(angle) * rx).toFloat()
            val y = cy + (sin(angle) * ry).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    CustomShapePreset.DIAMOND -> GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        moveTo(w * 0.5f, h * 0.03f)
        lineTo(w * 0.97f, h * 0.5f)
        lineTo(w * 0.5f, h * 0.97f)
        lineTo(w * 0.03f, h * 0.5f)
        close()
    }
    CustomShapePreset.DRAWN -> {
        val poly = if (drawnPolygon.size >= 3) drawnPolygon else defaultFallbackHex()
        GenericShape { size, _ ->
            poly.forEachIndexed { idx, p ->
                val x = p.x * size.width
                val y = p.y * size.height
                if (idx == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
    }
}

private fun defaultFallbackHex(): List<NormalizedPoint> = List(6) { i ->
    val a = (PI / 3.0) * i
    NormalizedPoint(
        x = 0.5f + 0.44f * cos(a).toFloat(),
        y = 0.5f + 0.44f * sin(a).toFloat()
    )
}

object CustomizationPrefs {
    private const val KEY_CUSTOMIZATION_JSON = "app_customization_v6"
    private const val KEY_LEGACY_V5_JSON = "app_customization_v5"
    private const val KEY_SAVED_CONFIGS_JSON = "saved_named_configs_v6"
    private val gson = Gson()

    @Volatile
    private var flow: MutableStateFlow<AppCustomization>? = null

    fun builtInPresets(): List<NamedConfig> = listOf(
        NamedConfig("Стандартный", AppCustomization()),
        NamedConfig(
            "Минимализм",
            AppCustomization(
                lessonsViewMode = LessonsViewMode.LIST,
                marksViewMode = MarksViewMode.LIST,
                homeworksViewMode = HomeworksViewMode.LIST,
                dashboardViewMode = DashboardViewMode.COMPACT,
                buttons = ButtonsCustomConfig(
                    style = ButtonVisualStyle.NOTHING_DOTS,
                    liquidGlassOverflow = 0f,
                    showBottomNavLabels = true
                ),
                effects = EffectsConfig(
                    liquidGlassEnabled = false,
                    animationsEnabled = true,
                    windowAnimationsEnabled = true,
                    waveRepulsionEnabled = false,
                    blackHoleStarsEnabled = false,
                    constellationThreadsEnabled = false,
                    gyroscopeEnabled = false,
                    rubberPhysicsEnabled = false
                ),
                shakeChaosEnabled = false
            )
        ),
        NamedConfig(
            "Компактный",
            AppCustomization(
                buttons = ButtonsCustomConfig(
                    scale = 0.88f,
                    showBottomNavLabels = false,
                    showWeekArrows = false
                ),
                dashboardViewMode = DashboardViewMode.COMPACT
            )
        ),
        NamedConfig(
            "Максимум эффектов",
            AppCustomization(
                buttons = ButtonsCustomConfig(liquidGlassOverflow = 1.35f),
                weather = WeatherConfig(type = WeatherType.SNOW, particleCount = 60, reactToGyro = true)
            )
        )
    )

    fun exportToJson(config: AppCustomization): String = gson.toJson(config)

    fun importFromJson(raw: String): AppCustomization? {
        if (raw.isBlank()) return null
        return runCatching {
            val parsed = gson.fromJson(raw.trim(), AppCustomization::class.java) ?: return null
            sanitizeCustomization(parsed)
        }.getOrNull()
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> coalesce(raw: Any?, fallback: T): T = (raw as? T) ?: fallback

    private fun sanitizeCustomization(p: AppCustomization): AppCustomization {
        val def = AppCustomization()
        val defLayout = LessonCustomLayout()
        val defButtons = ButtonsCustomConfig()
        val defLoading = LoadingScreenConfig()
        val defWeather = WeatherConfig()
        val defEffects = EffectsConfig()
        val defNetwork = NetworkSyncConfig()

        fun fixSlot(raw: Any?, d: FieldSlotConfig): FieldSlotConfig {
            val s = raw as? FieldSlotConfig ?: return d
            return FieldSlotConfig(
                visible = s.visible,
                offsetX = s.offsetX.takeIf { it.isFinite() }?.coerceIn(-0.48f, 0.48f) ?: d.offsetX,
                offsetY = s.offsetY.takeIf { it.isFinite() }?.coerceIn(-0.48f, 0.48f) ?: d.offsetY,
                scale = s.scale.takeIf { it.isFinite() }?.coerceIn(0.6f, 1.8f) ?: d.scale
            )
        }

        val rawLayout = coalesce(p.lessonCustomLayout, defLayout)
        val cleanLayout = LessonCustomLayout(
            shapePreset = coalesce(rawLayout.shapePreset, defLayout.shapePreset),
            cornerRadiusDp = rawLayout.cornerRadiusDp.takeIf { it.isFinite() }?.coerceIn(0f, 36f) ?: defLayout.cornerRadiusDp,
            showBreakLine = rawLayout.showBreakLine,
            showDayProgress = rawLayout.showDayProgress,
            showConnectorLines = rawLayout.showConnectorLines,
            showHomeworkBadge = rawLayout.showHomeworkBadge,
            titleSlot = fixSlot(rawLayout.titleSlot, defLayout.titleSlot),
            roomSlot = fixSlot(rawLayout.roomSlot, defLayout.roomSlot),
            timeSlot = fixSlot(rawLayout.timeSlot, defLayout.timeSlot),
            numberSlot = fixSlot(rawLayout.numberSlot, defLayout.numberSlot)
        )

        val rawButtons = coalesce(p.buttons, defButtons)
        val cleanButtons = ButtonsCustomConfig(
            style = coalesce(rawButtons.style, defButtons.style),
            scale = rawButtons.scale.takeIf { it.isFinite() }?.coerceIn(0.75f, 1.35f) ?: defButtons.scale,
            cornerRadiusDp = rawButtons.cornerRadiusDp.takeIf { it.isFinite() }?.coerceIn(4f, 32f) ?: defButtons.cornerRadiusDp,
            liquidGlassOverflow = rawButtons.liquidGlassOverflow.takeIf { it.isFinite() }?.coerceIn(0f, 1.6f) ?: defButtons.liquidGlassOverflow,
            showTopProfileBtn = rawButtons.showTopProfileBtn,
            showTopCalendarBtn = rawButtons.showTopCalendarBtn,
            showTopAddEventBtn = rawButtons.showTopAddEventBtn,
            showTopFilterBtn = rawButtons.showTopFilterBtn,
            showTodayBtn = rawButtons.showTodayBtn,
            showWeekArrows = rawButtons.showWeekArrows,
            showBottomNavLabels = rawButtons.showBottomNavLabels
        )

        val rawLoading = coalesce(p.loadingScreen, defLoading)
        val cleanLoading = LoadingScreenConfig(
            style = coalesce(rawLoading.style, defLoading.style),
            showClock = rawLoading.showClock,
            showFacts = rawLoading.showFacts,
            customTitle = coalesce(rawLoading.customTitle, defLoading.customTitle).take(40),
            customFactsRaw = coalesce(rawLoading.customFactsRaw, defLoading.customFactsRaw).take(2000)
        )

        val rawWeather = coalesce(p.weather, defWeather)
        val cleanWeather = WeatherConfig(
            type = coalesce(rawWeather.type, defWeather.type),
            particleCount = rawWeather.particleCount.coerceIn(8, 140),
            speed = rawWeather.speed.takeIf { it.isFinite() }?.coerceIn(0.2f, 3.0f) ?: defWeather.speed,
            sizeScale = rawWeather.sizeScale.takeIf { it.isFinite() }?.coerceIn(0.4f, 2.2f) ?: defWeather.sizeScale,
            brightness = rawWeather.brightness.takeIf { it.isFinite() }?.coerceIn(0.15f, 1.0f) ?: defWeather.brightness,
            wind = rawWeather.wind.takeIf { it.isFinite() }?.coerceIn(-1.5f, 1.5f) ?: defWeather.wind,
            reactToGyro = rawWeather.reactToGyro
        )

        val rawEffects = coalesce(p.effects, defEffects)
        val cleanEffects = EffectsConfig(
            liquidGlassEnabled = rawEffects.liquidGlassEnabled,
            animationsEnabled = rawEffects.animationsEnabled,
            windowAnimationsEnabled = rawEffects.windowAnimationsEnabled,
            waveRepulsionEnabled = rawEffects.waveRepulsionEnabled,
            blackHoleStarsEnabled = rawEffects.blackHoleStarsEnabled,
            constellationThreadsEnabled = rawEffects.constellationThreadsEnabled,
            gyroscopeEnabled = rawEffects.gyroscopeEnabled,
            rubberPhysicsEnabled = rawEffects.rubberPhysicsEnabled
        )

        val rawNet = coalesce(p.network, defNetwork)
        val cleanNet = NetworkSyncConfig(
            routeMode = coalesce(rawNet.routeMode, defNetwork.routeMode),
            proxyHost = coalesce(rawNet.proxyHost, defNetwork.proxyHost).trim().take(255),
            proxyPort = rawNet.proxyPort.coerceIn(1, 65535),
            proxyIsSocks = rawNet.proxyIsSocks,
            bgSyncEnabled = rawNet.bgSyncEnabled,
            bgSyncIntervalMinutes = rawNet.bgSyncIntervalMinutes.coerceIn(1, 180)
        )

        val rawOverrides: Map<String, ElementOverride> = coalesce(p.elementOverrides, emptyMap())
        val cleanOverrides = rawOverrides.mapValues { (_, ov) ->
            val safeOv = ov as? ElementOverride
            if (safeOv == null) ElementOverride() else ElementOverride(
                visible = safeOv.visible,
                offsetX = safeOv.offsetX.takeIf { it.isFinite() }?.coerceIn(-400f, 400f) ?: 0f,
                offsetY = safeOv.offsetY.takeIf { it.isFinite() }?.coerceIn(-400f, 400f) ?: 0f,
                scale = safeOv.scale.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f) ?: 1f
            )
        }

        val rawPolygon: List<NormalizedPoint> = coalesce(p.drawnPolygon, emptyList())
        val cleanPolygon = rawPolygon.mapNotNull { pt ->
            val safePt = pt as? NormalizedPoint
            if (safePt == null || !safePt.x.isFinite() || !safePt.y.isFinite()) null
            else NormalizedPoint(safePt.x.coerceIn(0f, 1f), safePt.y.coerceIn(0f, 1f))
        }

        val rawFive = p.gpaFiveThreshold.takeIf { it.isFinite() && it > 0.0 } ?: def.gpaFiveThreshold
        val cleanFive = rawFive.coerceIn(4.50, 4.90)
        val rawFour = p.gpaFourThreshold.takeIf { it.isFinite() && it > 0.0 } ?: (cleanFive - 1.0)
        val cleanFour = rawFour.coerceIn(3.50, 3.90)
        val cleanBellPreset = BellPreset.fromId(coalesce(p.bellPresetId, def.bellPresetId)).name
        val cleanGdzProvider = org.bxkr.octodiary.domain.GdzSearchProvider.fromId(
            coalesce(p.gdzProviderId, def.gdzProviderId)
        ).name
        val cleanGdzGrade = p.gdzGradeOverride.coerceIn(0, 11)

        return AppCustomization(
            lessonsViewMode = coalesce(p.lessonsViewMode, def.lessonsViewMode),
            marksViewMode = coalesce(p.marksViewMode, def.marksViewMode),
            homeworksViewMode = coalesce(p.homeworksViewMode, def.homeworksViewMode),
            dashboardViewMode = coalesce(p.dashboardViewMode, def.dashboardViewMode),
            fontPreset = coalesce(p.fontPreset, def.fontPreset),
            lessonCustomLayout = cleanLayout,
            buttons = cleanButtons,
            loadingScreen = cleanLoading,
            weather = cleanWeather,
            effects = cleanEffects,
            network = cleanNet,
            elementOverrides = cleanOverrides,
            drawnPolygon = cleanPolygon,
            shakeChaosEnabled = p.shakeChaosEnabled,
            performanceProfile = coalesce(p.performanceProfile, def.performanceProfile),
            showMascot = p.showMascot,
            showGradeRadar = p.showGradeRadar,
            showWatchBezelTicks = p.showWatchBezelTicks,
            wristBellHapticsEnabled = p.wristBellHapticsEnabled,
            gpaFiveThreshold = cleanFive,
            gpaFourThreshold = cleanFour,
            bellPresetId = cleanBellPreset,
            showUpcomingTestsCard = p.showUpcomingTestsCard,
            showAttendanceCard = p.showAttendanceCard,
            showGdzHelper = p.showGdzHelper,
            gdzOpenInWebView = p.gdzOpenInWebView,
            gdzProviderId = cleanGdzProvider,
            gdzGradeOverride = cleanGdzGrade,
        )
    }

    private fun getOrCreateFlow(context: Context): MutableStateFlow<AppCustomization> {
        flow?.let { return it }
        return synchronized(this) {
            flow ?: MutableStateFlow(load(context.applicationContext)).also { flow = it }
        }
    }

    fun state(context: Context): StateFlow<AppCustomization> =
        getOrCreateFlow(context).asStateFlow()

    fun update(context: Context, transform: (AppCustomization) -> AppCustomization) {
        val appCtx = context.applicationContext
        val target = getOrCreateFlow(appCtx)
        val updated = sanitizeCustomization(transform(target.value))
        runCatching {
            appCtx.mainPrefs.save(KEY_CUSTOMIZATION_JSON to gson.toJson(updated))
        }
        target.value = updated
    }

    fun applyConfig(context: Context, config: AppCustomization) {
        update(context) { config }
    }

    fun reset(context: Context) {
        update(context) { AppCustomization() }
    }

    fun loadNamedConfigs(context: Context): List<NamedConfig> {
        val raw = context.mainPrefs.get<String>(KEY_SAVED_CONFIGS_JSON) ?: return emptyList()
        return runCatching {
            gson.fromJson(raw, Array<NamedConfig>::class.java)?.toList() ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun saveNamedConfig(context: Context, name: String, config: AppCustomization): List<NamedConfig> {
        val cleanName = name.trim().ifBlank { "Конфиг" }
        val current = loadNamedConfigs(context).filterNot { it.name.equals(cleanName, ignoreCase = true) }
        val updated = (listOf(NamedConfig(cleanName, config)) + current).take(12)
        context.mainPrefs.save(KEY_SAVED_CONFIGS_JSON to gson.toJson(updated))
        return updated
    }

    fun deleteNamedConfig(context: Context, name: String): List<NamedConfig> {
        val updated = loadNamedConfigs(context).filterNot { it.name == name }
        context.mainPrefs.save(KEY_SAVED_CONFIGS_JSON to gson.toJson(updated))
        return updated
    }

    private fun load(context: Context): AppCustomization {
        val raw = context.mainPrefs.get<String>(KEY_CUSTOMIZATION_JSON)
            ?: context.mainPrefs.get<String>(KEY_LEGACY_V5_JSON)
        if (raw.isNullOrBlank()) return AppCustomization()
        return importFromJson(raw) ?: AppCustomization()
    }
}
