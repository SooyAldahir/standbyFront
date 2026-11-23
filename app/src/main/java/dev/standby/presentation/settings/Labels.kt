package dev.standby.presentation.settings

import androidx.annotation.StringRes
import dev.standby.R
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.ScreenOffDelay
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.TimeFormat

@StringRes
fun TimeFormat.labelRes(): Int = when (this) {
    TimeFormat.System -> R.string.time_format_system
    TimeFormat.H12 -> R.string.time_format_12
    TimeFormat.H24 -> R.string.time_format_24
}

@StringRes
fun ClockStyle.labelRes(): Int = when (this) {
    ClockStyle.Minimal -> R.string.clock_style_minimal
    ClockStyle.Bold -> R.string.clock_style_bold
    ClockStyle.Elegant -> R.string.clock_style_elegant
    ClockStyle.DateFocused -> R.string.clock_style_date
    ClockStyle.Night -> R.string.clock_style_night
}

@StringRes
fun ThemeOption.labelRes(): Int = when (this) {
    ThemeOption.Mono -> R.string.theme_mono
    ThemeOption.Amber -> R.string.theme_amber
    ThemeOption.Ice -> R.string.theme_ice
    ThemeOption.Mint -> R.string.theme_mint
}

@StringRes
fun ScreenOffDelay.labelRes(): Int = when (this) {
    ScreenOffDelay.Never -> R.string.screen_off_never
    ScreenOffDelay.Minutes30 -> R.string.screen_off_30_minutes
    ScreenOffDelay.Hour1 -> R.string.screen_off_1_hour
    ScreenOffDelay.Hours2 -> R.string.screen_off_2_hours
}
