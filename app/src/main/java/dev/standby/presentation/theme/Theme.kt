package dev.standby.presentation.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.UserSettings

const val NIGHT_MODE_TRANSITION_MS = 600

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
 * except in Night mode (manual Night style or automatic ambient darkness) where everything
 * transitions smoothly to red.
 */
@Composable
fun StandbyTheme(
    settings: UserSettings = UserSettings(),
    autoNightModeActive: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isNightMode = settings.clockStyle == ClockStyle.Night || autoNightModeActive
    val primaryColor by animateColorAsState(
        targetValue = if (isNightMode) NightRed else TextPrimary,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "standbyPrimaryColor",
    )
    val secondaryColor by animateColorAsState(
        targetValue = if (isNightMode) NightRedDim else TextSecondary,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "standbySecondaryColor",
    )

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
