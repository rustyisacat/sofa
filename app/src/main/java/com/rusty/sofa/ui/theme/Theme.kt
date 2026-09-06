package com.rusty.sofa.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Sofa's palette: a cool blue-cyan accent on a graphite-blue neutral scale,
// dark-first since it runs on an always-on panel in a dim room. Built as a
// full tonal system (container/on-container pairs, layered surface levels,
// real outlines) rather than a handful of flat colors, so cards read as
// actually elevated and selected/active states have somewhere to live
// beyond "brighter version of the same teal".
val SofaBackground = Color(0xFF0A0E13)
val SofaSurface = Color(0xFF10151B)
val SofaSurfaceContainerLow = Color(0xFF141A21)
val SofaSurfaceContainer = Color(0xFF1A2129)
val SofaSurfaceContainerHigh = Color(0xFF212A34)
val SofaSurfaceContainerHighest = Color(0xFF29323D)
val SofaOutline = Color(0xFF34404D)
val SofaOutlineVariant = Color(0xFF232B34)

val SofaPrimary = Color(0xFF5FD3C4)
val SofaOnPrimary = Color(0xFF00352E)
val SofaPrimaryContainer = Color(0xFF124A42)
val SofaOnPrimaryContainer = Color(0xFFB6EFE4)

// A genuine blue alongside the cyan primary - reinforces "blue and gray"
// as a two-tone system instead of one accent doing every job.
val SofaBlue = Color(0xFF5B9DF9)
val SofaOnBlue = Color(0xFF00284F)
val SofaBlueContainer = Color(0xFF163A63)
val SofaOnBlueContainer = Color(0xFFD3E4FF)

val SofaAccentWarn = Color(0xFFF2A65A)
val SofaOnAccentWarn = Color(0xFF452500)
val SofaAccentDanger = Color(0xFFE0637A)
val SofaOnAccentDanger = Color(0xFF4A0016)
val SofaSuccess = Color(0xFF6CCB7E)

val SofaOnSurface = Color(0xFFE9EEF3)
val SofaOnSurfaceMuted = Color(0xFF9FADBA)
val SofaOnSurfaceFaint = Color(0xFF6B7885)

/**
 * Colors Material3's [androidx.compose.material3.ColorScheme] has no slot
 * for (success, a distinct warn/danger pair with their own "on" colors,
 * faint text). Reached via [SofaColors.current] instead of stuffing
 * unrelated meanings into `secondary`/`tertiary`.
 */
data class SofaExtraColors(
    val success: Color,
    val warn: Color,
    val onWarn: Color,
    val danger: Color,
    val onDanger: Color,
    val faintText: Color,
    val blue: Color,
    val onBlue: Color,
)

private val SofaExtraColorsDark = SofaExtraColors(
    success = SofaSuccess,
    warn = SofaAccentWarn,
    onWarn = SofaOnAccentWarn,
    danger = SofaAccentDanger,
    onDanger = SofaOnAccentDanger,
    faintText = SofaOnSurfaceFaint,
    blue = SofaBlue,
    onBlue = SofaOnBlue,
)

private val SofaExtraColorsNight = SofaExtraColorsDark.copy(
    success = Color(0xFF4E8C5B),
    warn = Color(0xFF8A6238),
    danger = Color(0xFF8A4A57),
    faintText = Color(0xFF444C54),
    blue = Color(0xFF3E5D82),
)

private val SofaExtraColorsLight = SofaExtraColors(
    success = Color(0xFF1E8A3C),
    warn = Color(0xFFA6650F),
    onWarn = Color.White,
    danger = Color(0xFFB3273E),
    onDanger = Color.White,
    faintText = Color(0xFF7C8790),
    blue = Color(0xFF2F6FED),
    onBlue = Color.White,
)

val LocalSofaExtraColors = staticCompositionLocalOf { SofaExtraColorsDark }

object SofaColors {
    val current: SofaExtraColors
        @Composable get() = LocalSofaExtraColors.current
}

private val SofaDarkColors = darkColorScheme(
    primary = SofaPrimary,
    onPrimary = SofaOnPrimary,
    primaryContainer = SofaPrimaryContainer,
    onPrimaryContainer = SofaOnPrimaryContainer,
    secondary = SofaAccentWarn,
    onSecondary = SofaOnAccentWarn,
    tertiary = SofaBlue,
    onTertiary = SofaOnBlue,
    tertiaryContainer = SofaBlueContainer,
    onTertiaryContainer = SofaOnBlueContainer,
    background = SofaBackground,
    onBackground = SofaOnSurface,
    surface = SofaSurface,
    onSurface = SofaOnSurface,
    surfaceVariant = SofaSurfaceContainerHigh,
    onSurfaceVariant = SofaOnSurfaceMuted,
    surfaceContainerLowest = SofaBackground,
    surfaceContainerLow = SofaSurfaceContainerLow,
    surfaceContainer = SofaSurfaceContainer,
    surfaceContainerHigh = SofaSurfaceContainerHigh,
    surfaceContainerHighest = SofaSurfaceContainerHighest,
    outline = SofaOutline,
    outlineVariant = SofaOutlineVariant,
    error = SofaAccentDanger,
    onError = SofaOnAccentDanger,
)

// A "night mode" variant: even dimmer, warmer, lower-contrast - meant for
// the room at night so the panel doesn't act as a nightlight.
private val SofaNightColors = darkColorScheme(
    primary = Color(0xFF3E7C72),
    onPrimary = Color(0xFF00120F),
    secondary = Color(0xFF8A6238),
    tertiary = Color(0xFF3E5D82),
    background = Color(0xFF000000),
    onBackground = Color(0xFF6B7680),
    surface = Color(0xFF0A0A0A),
    onSurface = Color(0xFF6B7680),
    surfaceVariant = Color(0xFF161616),
    onSurfaceVariant = Color(0xFF565F66),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF0F0F0F),
    surfaceContainerHigh = Color(0xFF161616),
    surfaceContainerHighest = Color(0xFF1C1C1C),
    outline = Color(0xFF262626),
    outlineVariant = Color(0xFF181818),
    error = Color(0xFF8A4A57),
)

private val SofaLightColors = lightColorScheme(
    primary = Color(0xFF00786B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB6EFE4),
    onPrimaryContainer = Color(0xFF002019),
    secondary = Color(0xFFA6650F),
    onSecondary = Color.White,
    tertiary = Color(0xFF2F6FED),
    onTertiary = Color.White,
    background = Color(0xFFF3F6F8),
    onBackground = Color(0xFF10161C),
    surface = Color.White,
    onSurface = Color(0xFF10161C),
    surfaceVariant = Color(0xFFE1E8ED),
    onSurfaceVariant = Color(0xFF44505A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F9FA),
    surfaceContainer = Color(0xFFEDF1F3),
    surfaceContainerHigh = Color(0xFFE1E8ED),
    surfaceContainerHighest = Color(0xFFD5DEE3),
    outline = Color(0xFFC2CDD4),
    outlineVariant = Color(0xFFE1E8ED),
    error = Color(0xFFB3273E),
    onError = Color.White,
)

enum class SofaThemeMode { DARK, LIGHT, NIGHT }

@Composable
fun SofaTheme(mode: SofaThemeMode = SofaThemeMode.DARK, content: @Composable () -> Unit) {
    val colors = when (mode) {
        SofaThemeMode.DARK -> SofaDarkColors
        SofaThemeMode.LIGHT -> SofaLightColors
        SofaThemeMode.NIGHT -> SofaNightColors
    }
    val extraColors = when (mode) {
        SofaThemeMode.DARK -> SofaExtraColorsDark
        SofaThemeMode.LIGHT -> SofaExtraColorsLight
        SofaThemeMode.NIGHT -> SofaExtraColorsNight
    }
    CompositionLocalProvider(LocalSofaExtraColors provides extraColors) {
        MaterialTheme(colorScheme = colors, typography = SofaTypography, shapes = SofaShapes, content = content)
    }
}
