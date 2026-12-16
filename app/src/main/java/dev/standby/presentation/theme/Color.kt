package dev.standby.presentation.theme

import androidx.compose.ui.graphics.Color
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.ThemeOption

// Neutral AMOLED palette.
val Black = Color(0xFF000000)
val Surface1 = Color(0xFF0E0E10)
val Surface2 = Color(0xFF17171A)
val Surface3 = Color(0xFF222226)
val Outline = Color(0xFF2E2E33)
val TextPrimary = Color(0xFFF2F2F4)
val TextSecondary = Color(0xFF9A9AA2)
val TextTertiary = Color(0xFF5E5E66)

// Standby accents (original 4 preserved + iOS-inspired dark-mode accents).
val AccentMono = Color(0xFFF2F2F4)
val AccentRed = Color(0xFFFF453A)
val AccentOrange = Color(0xFFFF7A2F)
val AccentAmber = Color(0xFFFFB547)
val AccentYellow = Color(0xFFFFD60A)
val AccentGreen = Color(0xFF30D158)
val AccentMint = Color(0xFF7DE0B5)
val AccentTeal = Color(0xFF38C6D9)
val AccentIce = Color(0xFF8CC8FF)
val AccentBlue = Color(0xFF2E8BFF)
val AccentPurple = Color(0xFFBF5AF2)
val AccentPink = Color(0xFFFF4F8B)

/** Deep red used by the night clock: low perceived brightness, minimal blue light. */
val NightRed = Color(0xFFB3261E)
val NightRedDim = Color(0xFF5C1410)

fun ThemeOption.accent(): Color = when (this) {
    ThemeOption.Mono -> AccentMono
    ThemeOption.Red -> AccentRed
    ThemeOption.Orange -> AccentOrange
    ThemeOption.Amber -> AccentAmber
    ThemeOption.Yellow -> AccentYellow
    ThemeOption.Green -> AccentGreen
    ThemeOption.Mint -> AccentMint
    ThemeOption.Teal -> AccentTeal
    ThemeOption.Ice -> AccentIce
    ThemeOption.Blue -> AccentBlue
    ThemeOption.Purple -> AccentPurple
    ThemeOption.Pink -> AccentPink
}

/** Main text color for Standby, taking the night style into account. */
fun standbyContentColor(style: ClockStyle, theme: ThemeOption): Color =
    if (style == ClockStyle.Night) NightRed else theme.accent()
