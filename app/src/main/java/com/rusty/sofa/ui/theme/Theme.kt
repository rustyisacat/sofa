package com.rusty.sofa.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Sofa is designed to run in a dim room on an always-on panel, so the
// palette is dark-first: deep neutral background, one accent for primary
// actions, a second for warnings/timers, and a muted surface for cards -
// kept deliberately high-contrast since it's read from a couch, not up close.
val SofaBackground = Color(0xFF0B0F14)
val SofaSurface = Color(0xFF161C24)
val SofaSurfaceVariant = Color(0xFF212A35)
val SofaPrimary = Color(0xFF5FD3C4)
val SofaOnPrimary = Color(0xFF00201B)
val SofaAccentWarn = Color(0xFFF2A65A)
val SofaAccentDanger = Color(0xFFE0637A)
val SofaOnSurface = Color(0xFFE7EEF3)
val SofaOnSurfaceMuted = Color(0xFF9AA9B4)

private val SofaDarkColors = darkColorScheme(
    primary = SofaPrimary,
    onPrimary = SofaOnPrimary,
    secondary = SofaAccentWarn,
    background = SofaBackground,
    onBackground = SofaOnSurface,
    surface = SofaSurface,
    onSurface = SofaOnSurface,
    surfaceVariant = SofaSurfaceVariant,
    onSurfaceVariant = SofaOnSurfaceMuted,
    error = SofaAccentDanger,
)

// A "night mode" variant: even dimmer, warmer, lower-contrast - meant for
// the room at night so the panel doesn't act as a nightlight.
private val SofaNightColors = darkColorScheme(
    primary = Color(0xFF3E7C72),
    onPrimary = Color(0xFF00120F),
    secondary = Color(0xFF8A6238),
    background = Color(0xFF000000),
    onBackground = Color(0xFF6B7680),
    surface = Color(0xFF0A0A0A),
    onSurface = Color(0xFF6B7680),
    surfaceVariant = Color(0xFF121212),
    onSurfaceVariant = Color(0xFF565F66),
    error = Color(0xFF8A4A57),
)

private val SofaLightColors = lightColorScheme(
    primary = Color(0xFF00786B),
    onPrimary = Color.White,
    secondary = Color(0xFFA6650F),
    background = Color(0xFFF3F6F8),
    onBackground = Color(0xFF10161C),
    surface = Color.White,
    onSurface = Color(0xFF10161C),
    surfaceVariant = Color(0xFFE1E8ED),
    onSurfaceVariant = Color(0xFF44505A),
    error = Color(0xFFB3273E),
)

enum class SofaThemeMode { DARK, LIGHT, NIGHT }

@Composable
fun SofaTheme(mode: SofaThemeMode = SofaThemeMode.DARK, content: @Composable () -> Unit) {
    val colors = when (mode) {
        SofaThemeMode.DARK -> SofaDarkColors
        SofaThemeMode.LIGHT -> SofaLightColors
        SofaThemeMode.NIGHT -> SofaNightColors
    }
    MaterialTheme(colorScheme = colors, typography = SofaTypography, content = content)
}
