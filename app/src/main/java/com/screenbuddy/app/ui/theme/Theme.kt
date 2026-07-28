package com.screenbuddy.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = PulsePrimary,
    onPrimary = Color.White,
    primaryContainer = LightSurfaceAlt,
    onPrimaryContainer = PulsePrimaryDark,
    secondary = PulseAccent,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceAlt,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = PulseDanger,
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color(0xFF00363B),
    primaryContainer = DarkSurfaceAlt,
    onPrimaryContainer = DarkPrimary,
    secondary = PulseAccent,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceAlt,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = DarkDanger,
)

/** Budget/warning accent colors that Material's default ColorScheme has no slot for. */
data class PulseExtendedColors(
    val warning: Color,
    val orange: Color,
    val danger: Color,
    val cardElevated: Color
)

val LocalPulseColors = staticCompositionLocalOf {
    PulseExtendedColors(warning = PulseWarning, orange = PulseOrange, danger = PulseDanger, cardElevated = LightSurface)
}

@Composable
fun ScreenbuddyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val extended = PulseExtendedColors(
        warning = PulseWarning,
        orange = PulseOrange,
        danger = if (darkTheme) DarkDanger else PulseDanger,
        cardElevated = if (darkTheme) DarkSurfaceAlt else LightSurface
    )

    androidx.compose.runtime.CompositionLocalProvider(LocalPulseColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PulseTypography,
            content = content
        )
    }
}
