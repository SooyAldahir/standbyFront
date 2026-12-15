package dev.standby.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import dev.standby.domain.model.UserSettings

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
fun StandbyTheme(settings: UserSettings = UserSettings(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StandbyColorScheme.copy(
            primary = standbyContentColor(settings.clockStyle, settings.theme),
            secondary = standbyContentColor(settings.clockStyle, settings.theme),
            tertiary = standbyContentColor(settings.clockStyle, settings.theme),
        ),
        typography = StandbyTypography,
        content = content,
    )
}
