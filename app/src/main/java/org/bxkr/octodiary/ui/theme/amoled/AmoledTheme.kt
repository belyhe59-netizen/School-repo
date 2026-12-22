package org.bxkr.octodiary.ui.theme.amoled

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class AmoledGlowPalette(
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val tertiaryGlow: Color,
    val waterSurface: Color,
    val waterDeep: Color,
    val starCore: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassBorderBright: Color,
    val glassBorderDim: Color,
    val nebulaPrimary: Color,
    val nebulaSecondary: Color,
)

private fun buildAmoledColorScheme(
    primary: Color,
    onPrimary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondary: Color,
    onSecondary: Color,
    secondaryContainer: Color,
    onSecondaryContainer: Color,
    tertiary: Color,
    onTertiary: Color,
    tertiaryContainer: Color,
    onTertiaryContainer: Color,
    neutralSurfaces: Boolean = false,
): ColorScheme = darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = onSecondary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = tertiary,
    onTertiary = onTertiary,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onTertiaryContainer,
    error = Color(0xFFE55353),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF2B1010),
    onErrorContainer = Color(0xFFE55353),
    background = Color(0xFF000000),
    onBackground = if (neutralSurfaces) Color(0xFFFFFFFF) else Color(0xFFF3F6FA),
    surface = Color(0xFF000000),
    onSurface = if (neutralSurfaces) Color(0xFFFFFFFF) else Color(0xFFF3F6FA),
    surfaceVariant = if (neutralSurfaces) Color(0xFF121212) else Color(0xFF111620),
    onSurfaceVariant = if (neutralSurfaces) Color(0xFFB8B8B8) else Color(0xFFB5C0D0),
    outline = if (neutralSurfaces) Color(0xFF333333) else Color(0xFF2D394C),
    outlineVariant = if (neutralSurfaces) Color(0xFF1E1E1E) else Color(0xFF1A2230),
    scrim = Color(0xCC000000),
    inverseSurface = if (neutralSurfaces) Color(0xFFF2F2F2) else Color(0xFFEAF0F7),
    inverseOnSurface = if (neutralSurfaces) Color(0xFF000000) else Color(0xFF06080C),
    inversePrimary = if (neutralSurfaces) Color(0xFF2B2B2B) else Color(0xFF284664),
    surfaceDim = Color(0xFF000000),
    surfaceBright = if (neutralSurfaces) Color(0xFF1A1A1A) else Color(0xFF161D29),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = if (neutralSurfaces) Color(0xFF080808) else Color(0xFF06090F),
    surfaceContainer = if (neutralSurfaces) Color(0xFF0E0E0E) else Color(0xFF0B1019),
    surfaceContainerHigh = if (neutralSurfaces) Color(0xFF141414) else Color(0xFF111825),
    surfaceContainerHighest = if (neutralSurfaces) Color(0xFF1C1C1C) else Color(0xFF182233),
)

val ObsidianIceScheme = buildAmoledColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF1A1A1A),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF141414),
    onSecondaryContainer = Color(0xFFF2F2F2),
    tertiary = Color(0xFFD9D9D9),
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF101010),
    onTertiaryContainer = Color(0xFFE6E6E6),
    neutralSurfaces = true,
)

val ObsidianIceGlow = AmoledGlowPalette(
    primaryGlow = Color(0xFFFFFFFF),
    secondaryGlow = Color(0xFFCFCFCF),
    tertiaryGlow = Color(0xFFA8A8A8),
    waterSurface = Color(0xFFFFFFFF),
    waterDeep = Color(0xFF1F1F1F),
    starCore = Color(0xFFFFFFFF),
    glassFillTop = Color(0x14FFFFFF),
    glassFillBottom = Color(0x08FFFFFF),
    glassBorderBright = Color(0x66FFFFFF),
    glassBorderDim = Color(0x1EFFFFFF),
    nebulaPrimary = Color(0x0AFFFFFF),
    nebulaSecondary = Color(0x06FFFFFF),
)

val AbyssAquaScheme = buildAmoledColorScheme(
    primary = Color(0xFF72F2FF),
    onPrimary = Color(0xFF001C22),
    primaryContainer = Color(0xFF082E38),
    onPrimaryContainer = Color(0xFFC8FBFF),
    secondary = Color(0xFF64F4C8),
    onSecondary = Color(0xFF001F16),
    secondaryContainer = Color(0xFF093126),
    onSecondaryContainer = Color(0xFFC5FFE9),
    tertiary = Color(0xFF9AC5FF),
    onTertiary = Color(0xFF041730),
    tertiaryContainer = Color(0xFF132645),
    onTertiaryContainer = Color(0xFFDCEBFF),
)

val AbyssAquaGlow = AmoledGlowPalette(
    primaryGlow = Color(0xFF5CEBFF),
    secondaryGlow = Color(0xFF59F0BE),
    tertiaryGlow = Color(0xFF8AB8FF),
    waterSurface = Color(0xFF58F0FF),
    waterDeep = Color(0xFF0B4E5C),
    starCore = Color(0xFFE9FFFF),
    glassFillTop = Color(0x2084F6FF),
    glassFillBottom = Color(0x0A2CE3D0),
    glassBorderBright = Color(0x60A9FAFF),
    glassBorderDim = Color(0x1E46D9E8),
    nebulaPrimary = Color(0x1C14A3B8),
    nebulaSecondary = Color(0x142A6BB5),
)

val NebulaVioletScheme = buildAmoledColorScheme(
    primary = Color(0xFFD2C4FF),
    onPrimary = Color(0xFF160B36),
    primaryContainer = Color(0xFF281B52),
    onPrimaryContainer = Color(0xFFECE4FF),
    secondary = Color(0xFF8AD8FF),
    onSecondary = Color(0xFF041B29),
    secondaryContainer = Color(0xFF102A3E),
    onSecondaryContainer = Color(0xFFD0F0FF),
    tertiary = Color(0xFFFFA8D5),
    onTertiary = Color(0xFF2B0719),
    tertiaryContainer = Color(0xFF3E142B),
    onTertiaryContainer = Color(0xFFFFDCEB),
)

val NebulaVioletGlow = AmoledGlowPalette(
    primaryGlow = Color(0xFFB79CFF),
    secondaryGlow = Color(0xFF7BD3FF),
    tertiaryGlow = Color(0xFFFF96CD),
    waterSurface = Color(0xFF9D8EFF),
    waterDeep = Color(0xFF2D1E63),
    starCore = Color(0xFFF6EEFF),
    glassFillTop = Color(0x22DFD2FF),
    glassFillBottom = Color(0x0B9D8EFF),
    glassBorderBright = Color(0x62E7DCFF),
    glassBorderDim = Color(0x20A58CFF),
    nebulaPrimary = Color(0x1E6C4AD9),
    nebulaSecondary = Color(0x16B4468E),
)

val LunarSilverScheme = buildAmoledColorScheme(
    primary = Color(0xFFF4F6FA),
    onPrimary = Color(0xFF090B0E),
    primaryContainer = Color(0xFF1D222B),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFB9C4D4),
    onSecondary = Color(0xFF0D1117),
    secondaryContainer = Color(0xFF171D26),
    onSecondaryContainer = Color(0xFFE5EBF4),
    tertiary = Color(0xFF8FA3BA),
    onTertiary = Color(0xFF080D14),
    tertiaryContainer = Color(0xFF16202E),
    onTertiaryContainer = Color(0xFFDCE6F2),
)

val LunarSilverGlow = AmoledGlowPalette(
    primaryGlow = Color(0xFFE8EEF7),
    secondaryGlow = Color(0xFFAAB8CC),
    tertiaryGlow = Color(0xFF7D92AE),
    waterSurface = Color(0xFFDCE5F2),
    waterDeep = Color(0xFF293445),
    starCore = Color(0xFFFFFFFF),
    glassFillTop = Color(0x24FFFFFF),
    glassFillBottom = Color(0x0AFFFFFF),
    glassBorderBright = Color(0x70FFFFFF),
    glassBorderDim = Color(0x24FFFFFF),
    nebulaPrimary = Color(0x1690A4C0),
    nebulaSecondary = Color(0x1264748B),
)

val SolarAmberScheme = buildAmoledColorScheme(
    primary = Color(0xFFFFD88A),
    onPrimary = Color(0xFF261700),
    primaryContainer = Color(0xFF3A2606),
    onPrimaryContainer = Color(0xFFFFECC4),
    secondary = Color(0xFFFF9E72),
    onSecondary = Color(0xFF290B00),
    secondaryContainer = Color(0xFF3D190A),
    onSecondaryContainer = Color(0xFFFFDFD1),
    tertiary = Color(0xFF9AD8FF),
    onTertiary = Color(0xFF021A2B),
    tertiaryContainer = Color(0xFF0E293D),
    onTertiaryContainer = Color(0xFFD6EEFF),
)

val SolarAmberGlow = AmoledGlowPalette(
    primaryGlow = Color(0xFFFFCB6B),
    secondaryGlow = Color(0xFFFF8F5C),
    tertiaryGlow = Color(0xFF7ACCFF),
    waterSurface = Color(0xFFFFC978),
    waterDeep = Color(0xFF5A330B),
    starCore = Color(0xFFFFF5DC),
    glassFillTop = Color(0x20FFE5B4),
    glassFillBottom = Color(0x0AFFAD5C),
    glassBorderBright = Color(0x60FFE2AA),
    glassBorderDim = Color(0x20FFAE52),
    nebulaPrimary = Color(0x1AD67B28),
    nebulaSecondary = Color(0x142A699B),
)

val AuroraEmeraldScheme = buildAmoledColorScheme(
    primary = Color(0xFF76F7BE),
    onPrimary = Color(0xFF002112),
    primaryContainer = Color(0xFF093622),
    onPrimaryContainer = Color(0xFFC8FFE3),
    secondary = Color(0xFF6BE4FF),
    onSecondary = Color(0xFF001D26),
    secondaryContainer = Color(0xFF0A2E3B),
    onSecondaryContainer = Color(0xFFC9F4FF),
    tertiary = Color(0xFFC2B2FF),
    onTertiary = Color(0xFF170B3B),
    tertiaryContainer = Color(0xFF251A4D),
    onTertiaryContainer = Color(0xFFEBE4FF),
)

val AuroraEmeraldGlow = AmoledGlowPalette(
    primaryGlow = Color(0xFF5DF2B0),
    secondaryGlow = Color(0xFF5CDFFF),
    tertiaryGlow = Color(0xFFB5A3FF),
    waterSurface = Color(0xFF5BF2C2),
    waterDeep = Color(0xFF0B4E3C),
    starCore = Color(0xFFE8FFF6),
    glassFillTop = Color(0x20A6FFE0),
    glassFillBottom = Color(0x0A3CE2AF),
    glassBorderBright = Color(0x60A6FFE0),
    glassBorderDim = Color(0x204EE2AF),
    nebulaPrimary = Color(0x1A1CB57E),
    nebulaSecondary = Color(0x164E54C8),
)

val LocalAmoledGlow = staticCompositionLocalOf { ObsidianIceGlow }
