package dev.standby.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StandbyColorScheme = darkColorScheme(
    primary = TextPrimary,
    onPrimary = Black,
    primaryContainer = Surface3,
    onPrimaryContainer = TextPrimary,
    secondary = TextSecondary,
    onSecondary = Black,
    background = Black,
    onBackground = TextPrimary,
    surface = Black,
    onSurface = TextPrimary,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Black,
    surfaceContainerLow = Surface1,
    surfaceContainer = Surface1,
    surfaceContainerHigh = Surface2,
    surfaceContainerHighest = Surface3,
    outline = Outline,
    outlineVariant = Outline,
)

/** Always dark: the app is designed for AMOLED screens and night-time use. */
@Composable
fun StandbyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StandbyColorScheme,
        typography = StandbyTypography,
        content = content,
    )
}
