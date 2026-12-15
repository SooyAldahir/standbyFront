package dev.standby.domain.model

enum class TimeFormat { System, H12, H24 }

enum class ClockStyle { Minimal, Bold, Elegant, DateFocused, Night }

/** General accent applied to Standby text. The Night clock style always overrides it with red. */
enum class ThemeOption { Mono, Amber, Ice, Mint }

enum class ScreenOffDelay { Never, Minutes30, Hour1, Hours2 }

data class UserSettings(
    val autoActivation: Boolean = true,
    val autoNightMode: Boolean = true,
    val keepScreenOn: Boolean = true,
    val screenOffDelay: ScreenOffDelay = ScreenOffDelay.Never,
    val timeFormat: TimeFormat = TimeFormat.System,
    val clockStyle: ClockStyle = ClockStyle.Minimal,
    val theme: ThemeOption = ThemeOption.Mono,
    val showDate: Boolean = true,
    val showWeekday: Boolean = true,
    val showNextAlarm: Boolean = true,
    val showWidgets: Boolean = true,
    val widgetAutoRotate: Boolean = false,
    val widgetAnalogShowSeconds: Boolean = false,
    val leftWidgetStack: List<WidgetType> = DEFAULT_LEFT_WIDGET_STACK,
    val rightWidgetStack: List<WidgetType> = DEFAULT_RIGHT_WIDGET_STACK,
    val weatherEnabled: Boolean = false,
    val weatherUnit: TemperatureUnit = TemperatureUnit.Celsius,
    val weatherUseApproximateLocation: Boolean = false,
    val weatherLocation: SavedWeatherLocation? = null,
    val showCalendar: Boolean = false,
    val showMusic: Boolean = false,
    val lyricsEnabled: Boolean = false,
    val showNotifications: Boolean = false,
)
