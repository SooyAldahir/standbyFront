package dev.standby.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.UserSettings

val LocalStandbyNightMode = staticCompositionLocalOf { false }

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

/**
 * Always dark: designed for AMOLED screens and night-time use.
 * Configurable accent colors apply only to the clock; other Standby views stay neutral white/gray,
 * except in Night style where everything renders in red.
 */
@Composable
fun StandbyTheme(settings: UserSettings = UserSettings(), content: @Composable () -> Unit) {
    val isNightMode = settings.clockStyle == ClockStyle.Night
    val primaryColor = if (isNightMode) NightRed else TextPrimary
    val secondaryColor = if (isNightMode) NightRedDim else TextSecondary

    CompositionLocalProvider(LocalStandbyNightMode provides isNightMode) {
        MaterialTheme(
            colorScheme = StandbyColorScheme.copy(
                primary = primaryColor,
                secondary = secondaryColor,
                tertiary = primaryColor,
            ),
            typography = StandbyTypography,
            content = content,
        )
    }
}
