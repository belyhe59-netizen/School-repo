package org.bxkr.octodiary.ui.adaptive

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.PerformanceProfile
import kotlin.math.hypot

enum class ScreenSizeTier(val labelRu: String) {
    WATCH_ROUND("Смарт-часы"),
    COMPACT_SMALL("Компактный экран"),
    PHONE("Смартфон"),
    TABLET("Планшет"),
}

data class AdaptiveMetrics(
    val tier: ScreenSizeTier = ScreenSizeTier.PHONE,
    val widthDp: Int = 390,
    val heightDp: Int = 844,
    val horizontalPadding: Dp = 14.dp,
    val cardPadding: Dp = 16.dp,
    val pinKeySize: Dp = 66.dp,
    val clockDotSize: Dp = 4.0.dp,
    val useNavRail: Boolean = false,
    val twoPane: Boolean = false,
    val compactNavLabels: Boolean = false,
    val isLowRamDevice: Boolean = false,
    val effectiveTier: PerformanceProfile = PerformanceProfile.HIGH,
    val isWatch: Boolean = false,
    val isRound: Boolean = false,
    val roundTopPadding: Dp = 0.dp,
    val roundBottomPadding: Dp = 0.dp,
)

/**
 * Pure geometry check confirming a centered stadium capsule (`width × height`, cornerRadius = height/2)
 * placed at [verticalMarginDp] from the top or bottom edge fits completely inside a circular watch bezel.
 */
fun isCapsuleInsideRoundWatch(
    watchDiameterDp: Float,
    capsuleWidthDp: Float,
    capsuleHeightDp: Float,
    verticalMarginDp: Float,
): Boolean {
    if (watchDiameterDp <= 0f || capsuleWidthDp <= 0f || capsuleHeightDp <= 0f) return false
    val radius = watchDiameterDp / 2f
    val cornerRadius = capsuleHeightDp / 2f
    val dx = ((capsuleWidthDp / 2f) - cornerRadius).coerceAtLeast(0f)
    val dy = (radius - verticalMarginDp - cornerRadius).coerceAtLeast(0f)
    return hypot(dx.toDouble(), dy.toDouble()) + cornerRadius <= radius
}

/**
 * Pure adaptive sizing & performance-tier resolver supporting round Wear OS watches (e.g. Xiaomi Watch 2
 * 466x466px / ~225dp), compact phones (<360dp wide or <640dp tall), standard phones, and tablets (>=600dp).
 */
fun resolveAdaptiveMetrics(
    widthDp: Int,
    heightDp: Int,
    isLowRam: Boolean,
    cpuCores: Int,
    profile: PerformanceProfile,
    isScreenRound: Boolean = false,
    isWatchDevice: Boolean = false,
): AdaptiveMetrics {
    val detectedWatch = isWatchDevice || (widthDp <= 280 && heightDp <= 280)
    val tier = when {
        detectedWatch -> ScreenSizeTier.WATCH_ROUND
        widthDp >= 600 -> ScreenSizeTier.TABLET
        widthDp < 360 || heightDp < 640 -> ScreenSizeTier.COMPACT_SMALL
        else -> ScreenSizeTier.PHONE
    }
    val effectiveTier = when (profile) {
        PerformanceProfile.AUTO -> when {
            tier == ScreenSizeTier.WATCH_ROUND -> if (isLowRam) PerformanceProfile.ECO else PerformanceProfile.BALANCED
            isLowRam || cpuCores <= 4 -> PerformanceProfile.ECO
            tier == ScreenSizeTier.COMPACT_SMALL -> PerformanceProfile.BALANCED
            else -> PerformanceProfile.HIGH
        }
        else -> profile
    }
    return when (tier) {
        ScreenSizeTier.WATCH_ROUND -> AdaptiveMetrics(
            tier = tier,
            widthDp = widthDp,
            heightDp = heightDp,
            horizontalPadding = 16.dp,
            cardPadding = 10.dp,
            pinKeySize = 34.dp,
            clockDotSize = 2.3.dp,
            useNavRail = false,
            twoPane = false,
            compactNavLabels = true,
            isLowRamDevice = isLowRam,
            effectiveTier = effectiveTier,
            isWatch = true,
            isRound = isScreenRound || detectedWatch,
            roundTopPadding = 34.dp,
            roundBottomPadding = 46.dp,
        )
        ScreenSizeTier.COMPACT_SMALL -> AdaptiveMetrics(
            tier = tier,
            widthDp = widthDp,
            heightDp = heightDp,
            horizontalPadding = 10.dp,
            cardPadding = 12.dp,
            pinKeySize = if (heightDp < 600) 52.dp else 56.dp,
            clockDotSize = 3.0.dp,
            useNavRail = false,
            twoPane = false,
            compactNavLabels = widthDp < 340,
            isLowRamDevice = isLowRam,
            effectiveTier = effectiveTier,
            isWatch = false,
            isRound = isScreenRound,
            roundTopPadding = 0.dp,
            roundBottomPadding = 0.dp,
        )
        ScreenSizeTier.PHONE -> AdaptiveMetrics(
            tier = tier,
            widthDp = widthDp,
            heightDp = heightDp,
            horizontalPadding = 14.dp,
            cardPadding = 16.dp,
            pinKeySize = 66.dp,
            clockDotSize = 4.0.dp,
            useNavRail = false,
            twoPane = false,
            compactNavLabels = false,
            isLowRamDevice = isLowRam,
            effectiveTier = effectiveTier,
            isWatch = false,
            isRound = isScreenRound,
            roundTopPadding = 0.dp,
            roundBottomPadding = 0.dp,
        )
        ScreenSizeTier.TABLET -> AdaptiveMetrics(
            tier = tier,
            widthDp = widthDp,
            heightDp = heightDp,
            horizontalPadding = 20.dp,
            cardPadding = 18.dp,
            pinKeySize = if (heightDp < 560) 48.dp else 72.dp,
            clockDotSize = 4.4.dp,
            useNavRail = true,
            twoPane = widthDp >= 720,
            compactNavLabels = false,
            isLowRamDevice = isLowRam,
            effectiveTier = effectiveTier,
            isWatch = false,
            isRound = isScreenRound,
            roundTopPadding = 0.dp,
            roundBottomPadding = 0.dp,
        )
    }
}

val LocalAdaptiveMetrics = staticCompositionLocalOf { AdaptiveMetrics() }

@Composable
fun ProvideAdaptiveMetrics(
    profile: PerformanceProfile,
    content: @Composable () -> Unit,
) {
    val config = LocalConfiguration.current
    val context = LocalContext.current
    val isLowRam = remember(context) {
        runCatching {
            (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice ?: false
        }.getOrDefault(false)
    }
    val isWatchHardware = remember(context) {
        runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH)
        }.getOrDefault(false)
    }
    val cpuCores = remember { Runtime.getRuntime().availableProcessors().coerceAtLeast(1) }
    val metrics = remember(
        config.screenWidthDp,
        config.screenHeightDp,
        config.isScreenRound,
        isWatchHardware,
        isLowRam,
        cpuCores,
        profile
    ) {
        resolveAdaptiveMetrics(
            widthDp = config.screenWidthDp,
            heightDp = config.screenHeightDp,
            isLowRam = isLowRam,
            cpuCores = cpuCores,
            profile = profile,
            isScreenRound = config.isScreenRound,
            isWatchDevice = isWatchHardware
        )
    }
    CompositionLocalProvider(LocalAdaptiveMetrics provides metrics) {
        content()
    }
}
