package com.lightning.browser.ui.theme

import androidx.compose.ui.graphics.Color

// The two token sets from the brand spec. Everything else in the app reads
// through these (or through LightningTheme.colors) so a screen never hardcodes
// a color.

data class LightningColors(
    val surface: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val outline: Color,
    val outlineVariant: Color,
    val surfaceContainerLow: Color,
    val surfaceContainerHighest: Color,
    val secondary: Color,
    val onSecondary: Color,
    val tertiary: Color,
    val onTertiary: Color,
)

val lightColors = LightningColors(
    surface = Color(0xFFFDFBF7),
    surfaceContainer = Color(0xFFF2EEE6),
    surfaceContainerHigh = Color(0xFFECE7DD),
    onSurface = Color(0xFF1E1B16),
    onSurfaceVariant = Color(0xFF5C564E),
    primary = Color(0xFFA05D00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE0B2),
    onPrimaryContainer = Color(0xFF351C00),
    secondaryContainer = Color(0xFFEBE4F5),
    onSecondaryContainer = Color(0xFF281947),
    tertiaryContainer = Color(0xFFD2EBE9),
    onTertiaryContainer = Color(0xFF00201F),
    outline = Color(0xFF8C857A),
    outlineVariant = Color(0xFFD6D0C5),
    surfaceContainerLow = Color(0xFFF7F4EE),
    surfaceContainerHighest = Color(0xFFE3DDD2),
    secondary = Color(0xFF66538A),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF286E6D),
    onTertiary = Color(0xFFFFFFFF),
)

val darkColors = LightningColors(
    surface = Color(0xFF141218),
    surfaceContainer = Color(0xFF211F26),
    surfaceContainerHigh = Color(0xFF2B2930),
    onSurface = Color(0xFFE6E0E9),
    onSurfaceVariant = Color(0xFF938F99),
    primary = Color(0xFFF5A623),
    onPrimary = Color(0xFF412402),
    primaryContainer = Color(0xFF4A3300),
    onPrimaryContainer = Color(0xFFFFDDA6),
    secondaryContainer = Color(0xFF332D41),
    onSecondaryContainer = Color(0xFFD0BCFF),
    tertiaryContainer = Color(0xFF004F58),
    onTertiaryContainer = Color(0xFF9DEEFF),
    outline = Color(0xFF49454F),
    outlineVariant = Color(0xFF494550),
    surfaceContainerLow = Color(0xFF1D1B20),
    surfaceContainerHighest = Color(0xFF36343B),
    secondary = Color(0xFFD0BCFF),
    onSecondary = Color(0xFF381E72),
    tertiary = Color(0xFF80D5D3),
    onTertiary = Color(0xFF003736),
)

val amoledColors = LightningColors(
    surface = Color(0xFF000000),
    surfaceContainer = Color(0xFF101014),
    surfaceContainerHigh = Color(0xFF18181E),
    onSurface = Color(0xFFF2EEF5),
    onSurfaceVariant = Color(0xFFA09CA8),
    primary = Color(0xFFFFB02E),
    onPrimary = Color(0xFF381E00),
    primaryContainer = Color(0xFF3D2800),
    onPrimaryContainer = Color(0xFFFFE2B3),
    secondaryContainer = Color(0xFF261F36),
    onSecondaryContainer = Color(0xFFE0D2FF),
    tertiaryContainer = Color(0xFF003D45),
    onTertiaryContainer = Color(0xFFAEF3FF),
    outline = Color(0xFF34323C),
    outlineVariant = Color(0xFF24232B),
    surfaceContainerLow = Color(0xFF0A0A0D),
    surfaceContainerHighest = Color(0xFF22222A),
    secondary = Color(0xFFD8C6FF),
    onSecondary = Color(0xFF32186B),
    tertiary = Color(0xFF7CE0DE),
    onTertiary = Color(0xFF003534),
)

data class Tone(val container: Color, val content: Color)

/** Cycles primary / secondary / tertiary / solid-primary tones by index. */
fun LightningColors.tone(index: Int): Tone = when (index.mod(4)) {
    0 -> Tone(primaryContainer, onPrimaryContainer)
    1 -> Tone(secondaryContainer, onSecondaryContainer)
    2 -> Tone(tertiaryContainer, onTertiaryContainer)
    else -> Tone(primary, onPrimary)
}
