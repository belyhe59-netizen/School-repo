package org.bxkr.octodiary.ui.theme

import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import org.bxkr.octodiary.R
import org.bxkr.octodiary.ui.theme.amoled.AbyssAquaGlow
import org.bxkr.octodiary.ui.theme.amoled.AbyssAquaScheme
import org.bxkr.octodiary.ui.theme.amoled.AmoledGlowPalette
import org.bxkr.octodiary.ui.theme.amoled.AuroraEmeraldGlow
import org.bxkr.octodiary.ui.theme.amoled.AuroraEmeraldScheme
import org.bxkr.octodiary.ui.theme.amoled.LunarSilverGlow
import org.bxkr.octodiary.ui.theme.amoled.LunarSilverScheme
import org.bxkr.octodiary.ui.theme.amoled.NebulaVioletGlow
import org.bxkr.octodiary.ui.theme.amoled.NebulaVioletScheme
import org.bxkr.octodiary.ui.theme.amoled.ObsidianIceGlow
import org.bxkr.octodiary.ui.theme.amoled.ObsidianIceScheme
import org.bxkr.octodiary.ui.theme.amoled.SolarAmberGlow
import org.bxkr.octodiary.ui.theme.amoled.SolarAmberScheme

enum class CustomColorScheme(
    @StringRes val labelRes: Int,
    val lightColorScheme: ColorScheme,
    val darkColorScheme: ColorScheme,
    val glowPalette: AmoledGlowPalette,
) {
    Monochrome(
        R.string.aura_obsidian_ice,
        ObsidianIceScheme,
        ObsidianIceScheme,
        ObsidianIceGlow
    ),
    Blue(
        R.string.aura_abyss_aqua,
        AbyssAquaScheme,
        AbyssAquaScheme,
        AbyssAquaGlow
    ),
    Purple(
        R.string.aura_nebula_violet,
        NebulaVioletScheme,
        NebulaVioletScheme,
        NebulaVioletGlow
    ),
    Teal(
        R.string.aura_aurora_emerald,
        AuroraEmeraldScheme,
        AuroraEmeraldScheme,
        AuroraEmeraldGlow
    ),
    Yellow(
        R.string.aura_solar_amber,
        SolarAmberScheme,
        SolarAmberScheme,
        SolarAmberGlow
    ),
    Brown(
        R.string.aura_lunar_silver,
        LunarSilverScheme,
        LunarSilverScheme,
        LunarSilverGlow
    ),
}
