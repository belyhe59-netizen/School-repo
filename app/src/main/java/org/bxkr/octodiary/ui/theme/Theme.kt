package org.bxkr.octodiary.ui.theme

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import org.bxkr.octodiary.ui.theme.amoled.AmoledGlowPalette
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import org.bxkr.octodiary.ui.theme.amoled.ObsidianIceGlow
import org.bxkr.octodiary.ui.theme.amoled.ObsidianIceScheme

val enterTransition = expandVertically(
    expandFrom = Alignment.Top, animationSpec = tween(260)
)

val exitTransition = shrinkVertically(
    shrinkTowards = Alignment.Top, animationSpec = tween(220)
)

val enterTransition1 = slideInHorizontally(
    tween(280)
) { it }

val exitTransition1 = slideOutHorizontally(
    tween(240)
) { it }

val enterTransition2 = slideInHorizontally(
    tween(280)
) { -it }

val exitTransition2 = slideOutHorizontally(
    tween(240)
) { -it }

@Composable
fun OctoDiaryTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    lightScheme: ColorScheme = ObsidianIceScheme,
    darkScheme: ColorScheme = ObsidianIceScheme,
    glowPalette: AmoledGlowPalette = ObsidianIceGlow,
    portable: Boolean = false,
    content: @Composable () -> Unit,
) {
    // App enforces Pure AMOLED Dark void across all screens regardless of system light mode
    val activeScheme = darkScheme
    val view = LocalView.current
    if (!view.isInEditMode && !portable) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.setBackgroundDrawable(ColorDrawable(Color.BLACK))
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    CompositionLocalProvider(LocalAmoledGlow provides glowPalette) {
        MaterialTheme(
            colorScheme = activeScheme,
            typography = Typography,
            content = content
        )
    }
}
