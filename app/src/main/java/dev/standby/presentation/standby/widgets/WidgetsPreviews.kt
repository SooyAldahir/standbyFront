package dev.standby.presentation.standby.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.standby.domain.model.BatteryChargingState
import dev.standby.domain.model.BatteryStatus
import dev.standby.domain.model.ChargingSource
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.NextAlarm
import dev.standby.domain.model.TemperatureUnit
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.UserSettings
import dev.standby.platform.calendar.CalendarPermissionStatus
import dev.standby.presentation.standby.sample.SampleModuleData
import dev.standby.presentation.theme.Black
import dev.standby.presentation.theme.StandbyTheme
import dev.standby.presentation.theme.Surface1
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private val previewWidgetsNow = LocalDateTime.of(2026, 12, 15, 15, 8, 25)
private val previewWidgetsNowMillis = previewWidgetsNow
    .atZone(ZoneId.systemDefault())
    .toInstant()
    .toEpochMilli()
private val previewNextAlarm = NextAlarm(
    triggerAtMillis = LocalDateTime.of(2026, 12, 16, 7, 0)
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli(),
)

@Preview(name = "Widgets · normal 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun WidgetsPageNormalPreview() {
    val settings = UserSettings(theme = ThemeOption.Amber, weatherEnabled = true)
    StandbyTheme(settings) {
        WidgetsView(
            settings = settings,
            calendarUiState = SampleModuleData.calendar,
            weatherUiState = SampleModuleData.weather,
            batteryStatus = SampleModuleData.battery,
            nextAlarm = previewNextAlarm,
            isVisible = false,
            nowOverride = previewWidgetsNow,
        )
    }
}

@Preview(name = "Widgets · nocturno 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun WidgetsPageNightPreview() {
    val settings = UserSettings(clockStyle = ClockStyle.Minimal, theme = ThemeOption.Ice, weatherEnabled = true)
    StandbyTheme(settings = settings, autoNightModeActive = true) {
        WidgetsView(
            settings = settings,
            calendarUiState = SampleModuleData.calendar,
            weatherUiState = SampleModuleData.weather,
            batteryStatus = SampleModuleData.battery,
            nextAlarm = previewNextAlarm,
            isVisible = false,
            nowOverride = previewWidgetsNow,
        )
    }
}

@Preview(name = "Widget · Reloj analógico", widthDp = 400, heightDp = 360)
@Composable
private fun AnalogClockWidgetPreview() {
    WidgetCardPreviewHost {
        AnalogClockWidget(
            state = AnalogClockWidgetState(
                hour = 10,
                minute = 10,
                second = 32,
                showSeconds = true,
                use24Hour = true,
                accentTheme = ThemeOption.Amber,
                isNightStyle = false,
            ),
        )
    }
}

@Preview(name = "Widget · Calendario", widthDp = 400, heightDp = 360)
@Composable
private fun CalendarWidgetPreview() {
    WidgetCardPreviewHost {
        CalendarWidget(
            state = CalendarWidgetState(
                today = LocalDate.of(2026, 12, 15),
                upcomingEvents = SampleModuleData.calendar.upcomingEvents.take(3),
                permissionStatus = CalendarPermissionStatus.Granted,
                use24Hour = true,
            ),
        )
    }
}

@Preview(name = "Widget · Clima", widthDp = 400, heightDp = 360)
@Composable
private fun WeatherWidgetPreview() {
    WidgetCardPreviewHost {
        WeatherWidget(
            state = SampleModuleData.weather,
            use24Hour = true,
        )
    }
}

@Preview(name = "Widget · Clima sin red (caché)", widthDp = 400, heightDp = 360)
@Composable
private fun WeatherWidgetStalePreview() {
    WidgetCardPreviewHost {
        WeatherWidget(
            state = WeatherUiState.Error(
                unit = TemperatureUnit.Celsius,
                lastKnown = SampleModuleData.weatherSnapshot,
            ),
            use24Hour = true,
        )
    }
}

@Preview(name = "Widget · Clima sin configurar", widthDp = 400, heightDp = 360)
@Composable
private fun WeatherWidgetDisabledPreview() {
    WidgetCardPreviewHost {
        WeatherWidget(
            state = WeatherUiState.Disabled,
            use24Hour = true,
        )
    }
}

@Preview(name = "Widget · Batería", widthDp = 400, heightDp = 360)
@Composable
private fun BatteryWidgetPreview() {
    WidgetCardPreviewHost {
        BatteryWidget(
            state = BatteryWidgetState(
                status = BatteryStatus(
                    levelPercent = 84,
                    chargingState = BatteryChargingState.ChargingWireless,
                    chargingSource = ChargingSource.Wireless,
                ),
            ),
        )
    }
}

@Preview(name = "Widget · Próxima alarma", widthDp = 400, heightDp = 360)
@Composable
private fun NextAlarmWidgetPreview() {
    WidgetCardPreviewHost {
        NextAlarmWidget(
            state = NextAlarmWidgetState(
                alarm = previewNextAlarm,
                nowMillis = previewWidgetsNowMillis,
                use24Hour = true,
            ),
        )
    }
}

@Preview(name = "Widget · Sin alarmas", widthDp = 400, heightDp = 360)
@Composable
private fun NextAlarmWidgetEmptyPreview() {
    WidgetCardPreviewHost {
        NextAlarmWidget(
            state = NextAlarmWidgetState(
                alarm = null,
                nowMillis = previewWidgetsNowMillis,
                use24Hour = true,
            ),
        )
    }
}

@Preview(name = "Widget · Ajeno no disponible", widthDp = 400, heightDp = 360)
@Composable
private fun HostedWidgetUnavailablePreview() {
    WidgetCardPreviewHost {
        HostedWidgetCard(
            appWidgetId = 1,
            createView = { _, _ -> null },
            isNightMode = false,
            timeText = "15:08",
        )
    }
}

@Preview(name = "Widget · Ajeno modo nocturno", widthDp = 400, heightDp = 360)
@Composable
private fun HostedWidgetNightPreview() {
    WidgetCardPreviewHost(autoNightModeActive = true) {
        HostedWidgetCard(
            appWidgetId = 1,
            createView = { _, _ -> null },
            isNightMode = true,
            timeText = "15:08",
        )
    }
}

@Composable
private fun WidgetCardPreviewHost(
    autoNightModeActive: Boolean = false,
    content: @Composable () -> Unit,
) {
    StandbyTheme(autoNightModeActive = autoNightModeActive) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Black),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(32.dp),
                color = if (autoNightModeActive) Black else Surface1,
            ) {
                content()
            }
        }
    }
}
