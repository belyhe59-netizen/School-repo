package org.bxkr.octodiary.audio

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import org.bxkr.octodiary.get
import org.bxkr.octodiary.mainPrefs

/**
 * Semantic feedback cues (silent mode — triggers crisp haptic feedback only).
 */
enum class CosmicSound {
    WaterDrop,
    WaterSpread,
    StarChime,
    PlanetWhoosh,
    SoftTap,
    CosmicChime,
}

/**
 * Sound engine intentionally stripped of all audio playback per user preference;
 * only manages optional tactile haptic feedback.
 */
object OrganicSoundEngine {
    const val PREF_HAPTICS_ENABLED = "cosmic_haptics_enabled"

    @Suppress("UNUSED_PARAMETER")
    fun init(context: Context) = Unit

    fun isHapticsEnabled(context: Context): Boolean =
        context.mainPrefs.get<Boolean>(PREF_HAPTICS_ENABLED) ?: true

    fun release() = Unit
}

class CosmicFeedbackController(
    private val context: Context,
    private val hapticFeedback: HapticFeedback,
) {
    @Suppress("UNUSED_PARAMETER")
    fun play(
        sound: CosmicSound,
        withHaptic: Boolean = true,
        strongHaptic: Boolean = false,
        pitchOverride: Float? = null,
    ) {
        if (withHaptic && OrganicSoundEngine.isHapticsEnabled(context)) {
            runCatching {
                hapticFeedback.performHapticFeedback(
                    if (strongHaptic) HapticFeedbackType.LongPress
                    else HapticFeedbackType.TextHandleMove
                )
            }
        }
    }
}

@Composable
fun rememberSoundPlayer(): CosmicFeedbackController {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    return remember(context, haptic) {
        CosmicFeedbackController(context, haptic)
    }
}
