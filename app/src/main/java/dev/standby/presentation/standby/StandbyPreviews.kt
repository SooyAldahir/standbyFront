package dev.standby.presentation.standby

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.tooling.preview.Preview
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.NextAlarm
import dev.standby.domain.model.SavedWeatherLocation
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.UserSettings
import dev.standby.presentation.standby.calendar.CalendarUiState
import dev.standby.presentation.standby.calendar.CalendarView
import dev.standby.presentation.standby.clock.ClockView
import dev.standby.presentation.standby.music.MusicControlCallbacks
import dev.standby.presentation.standby.music.MusicUiState
import dev.standby.presentation.standby.music.MusicView
import dev.standby.presentation.standby.notifications.NotificationsUiState
import dev.standby.presentation.standby.notifications.NotificationsView
import dev.standby.presentation.standby.photos.PhotosView
import dev.standby.presentation.standby.sample.SampleModuleData
import dev.standby.presentation.theme.StandbyTheme
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

private val previewTime = LocalDateTime.of(2026, 11, 22, 21, 8)
private val previewSolarLocation = SavedWeatherLocation("Madrid", 40.42, -3.70)
private val previewSolarZone: ZoneId = ZoneOffset.ofHours(1)
private val previewTomorrowAlarm = NextAlarm(
    triggerAtMillis = LocalDateTime.of(2026, 11, 23, 7, 0)
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli(),
)

@Composable
private fun ClockPreview(
    style: ClockStyle,
    theme: ThemeOption = ThemeOption.Mono,
    nextAlarm: NextAlarm? = null,
    autoNightModeActive: Boolean = false,
    now: LocalDateTime = previewTime,
    zoneId: ZoneId? = null,
    weatherLocation: SavedWeatherLocation? = null,
    initialColorPickerOpen: Boolean = false,
) {
    val settings = UserSettings(
        clockStyle = style,
        theme = theme,
        weatherLocation = weatherLocation,
    )
    StandbyTheme(settings, autoNightModeActive = autoNightModeActive) {
        ClockView(
            settings = settings,
            isVisible = false,
            nextAlarm = nextAlarm,
            nowOverride = now,
            zoneIdOverride = zoneId,
            reducedMotionOverride = true,
            initialColorPickerOpen = initialColorPickerOpen,
        )
    }
}

@Preview(name = "Minimal · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun MinimalClockLandscapePreview() = ClockPreview(ClockStyle.Minimal)

@Preview(name = "Minimal · 16:9", widthDp = 800, heightDp = 450)
@Composable
private fun MinimalClockWidePreview() = ClockPreview(ClockStyle.Minimal)

@Preview(name = "Bold · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun BoldClockLandscapePreview() = ClockPreview(ClockStyle.Bold)

@Preview(name = "Bold · 16:9", widthDp = 800, heightDp = 450)
@Composable
private fun BoldClockWidePreview() = ClockPreview(ClockStyle.Bold)

@Preview(name = "Elegant · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun ElegantClockLandscapePreview() = ClockPreview(ClockStyle.Elegant)

@Preview(name = "Elegant · 16:9", widthDp = 800, heightDp = 450)
@Composable
private fun ElegantClockWidePreview() = ClockPreview(ClockStyle.Elegant)

@Preview(name = "Date Focused · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun DateFocusedClockLandscapePreview() = ClockPreview(ClockStyle.DateFocused)

@Preview(name = "Date Focused · 16:9", widthDp = 800, heightDp = 450)
@Composable
private fun DateFocusedClockWidePreview() = ClockPreview(ClockStyle.DateFocused)

@Preview(name = "Night · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun NightClockLandscapePreview() = ClockPreview(ClockStyle.Night)

@Preview(name = "Night · 16:9", widthDp = 800, heightDp = 450)
@Composable
private fun NightClockWidePreview() = ClockPreview(ClockStyle.Night)

@Preview(name = "Solar · amanecer", widthDp = 891, heightDp = 411)
@Composable
private fun SolarSunriseClockPreview() = ClockPreview(
    style = ClockStyle.Solar,
    now = LocalDateTime.of(2026, 3, 20, 7, 22),
    zoneId = previewSolarZone,
    weatherLocation = previewSolarLocation,
)

@Preview(name = "Solar · día", widthDp = 891, heightDp = 411)
@Composable
private fun SolarDayClockPreview() = ClockPreview(
    style = ClockStyle.Solar,
    now = LocalDateTime.of(2026, 3, 20, 13, 30),
    zoneId = previewSolarZone,
    weatherLocation = previewSolarLocation,
)

@Preview(name = "Solar · atardecer", widthDp = 891, heightDp = 411)
@Composable
private fun SolarSunsetClockPreview() = ClockPreview(
    style = ClockStyle.Solar,
    now = LocalDateTime.of(2026, 3, 20, 19, 25),
    zoneId = previewSolarZone,
    weatherLocation = previewSolarLocation,
)

@Preview(name = "Solar · noche", widthDp = 891, heightDp = 411)
@Composable
private fun SolarNightClockPreview() = ClockPreview(
    style = ClockStyle.Solar,
    now = LocalDateTime.of(2026, 3, 20, 23, 30),
    zoneId = previewSolarZone,
    weatherLocation = previewSolarLocation,
)

@Preview(name = "Solar · modo nocturno", widthDp = 891, heightDp = 411)
@Composable
private fun SolarAutoNightModeClockPreview() = ClockPreview(
    style = ClockStyle.Solar,
    autoNightModeActive = true,
    now = LocalDateTime.of(2026, 3, 20, 13, 30),
    zoneId = previewSolarZone,
    weatherLocation = previewSolarLocation,
)

@Preview(name = "Flotante · normal", widthDp = 891, heightDp = 411)
@Composable
private fun FloatClockNormalPreview() = ClockPreview(
    style = ClockStyle.Float,
    theme = ThemeOption.Orange,
)

@Preview(name = "Flotante · nocturno", widthDp = 891, heightDp = 411)
@Composable
private fun FloatClockNightPreview() = ClockPreview(
    style = ClockStyle.Float,
    theme = ThemeOption.Orange,
    autoNightModeActive = true,
)

@Preview(name = "Selector de color · Reloj", widthDp = 891, heightDp = 411)
@Composable
private fun ClockColorPickerPreview() = ClockPreview(
    style = ClockStyle.Float,
    theme = ThemeOption.Teal,
    initialColorPickerOpen = true,
)

@Preview(name = "Reloj con alarma · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun ClockWithAlarmLandscapePreview() = ClockPreview(
    style = ClockStyle.Minimal,
    nextAlarm = previewTomorrowAlarm,
)

@Preview(name = "Reloj con alarma · nocturno automático", widthDp = 891, heightDp = 411)
@Composable
private fun ClockWithAlarmAutoNightPreview() = ClockPreview(
    style = ClockStyle.Bold,
    nextAlarm = previewTomorrowAlarm,
    autoNightModeActive = true,
)

@Preview(name = "Reloj con alarma · estilo Night", widthDp = 891, heightDp = 411)
@Composable
private fun ClockWithAlarmNightStylePreview() = ClockPreview(
    style = ClockStyle.Night,
    nextAlarm = previewTomorrowAlarm,
)

@Preview(name = "Standby · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun StandbyLandscapePreview() {
    StandbyPagerPreview()
}

@Preview(name = "Standby · 16:9", widthDp = 800, heightDp = 450)
@Composable
private fun StandbyWidePreview() {
    StandbyPagerPreview()
}

@Composable
private fun StandbyPagerPreview() {
    val settings = UserSettings(showMusic = true, showCalendar = true, showNotifications = true)
    StandbyTheme(settings) {
        StandbyScreen(
            settings = settings,
            musicUiState = SampleModuleData.music,
            calendarUiState = SampleModuleData.calendar,
            notificationsUiState = NotificationsUiState(notifications = emptyList()),
        )
    }
}

@Preview(name = "Música · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun MusicLandscapePreview() = SampleMusicPreview()

@Preview(name = "Música · 16:9", widthDp = 800, heightDp = 450)
@Composable
private fun MusicWidePreview() = SampleMusicPreview()

@Preview(name = "Música vacía · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun EmptyMusicLandscapePreview() = EmptyMusicPreview()

@Preview(name = "Música vacía · 16:9", widthDp = 800, heightDp = 450)
@Composable
private fun EmptyMusicWidePreview() = EmptyMusicPreview()

@Composable
private fun SampleMusicPreview() {
    StandbyTheme {
        MusicView(SampleModuleData.music, callbacks = MusicControlCallbacks(), isVisible = false)
    }
}

@Composable
private fun EmptyMusicPreview() {
    StandbyTheme {
        MusicView(
            MusicUiState(mediaInfo = null, artwork = null),
            callbacks = MusicControlCallbacks(),
            isVisible = false,
        )
    }
}

@Preview(name = "Calendario · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun CalendarLandscapePreview() = SampleCalendarPreview()

@Preview(name = "Calendario · 16:9", widthDp = 800, heightDp = 450)
@Composable
private fun CalendarWidePreview() = SampleCalendarPreview()

@Preview(name = "Calendario vacío · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun EmptyCalendarLandscapePreview() = EmptyCalendarPreview()

@Preview(name = "Calendario vacío · 16:9", widthDp = 800, heightDp = 450)
@Composable
private fun EmptyCalendarWidePreview() = EmptyCalendarPreview()

@Composable
private fun SampleCalendarPreview() {
    StandbyTheme {
        CalendarView(state = SampleModuleData.calendar, isVisible = false)
    }
}

@Composable
private fun EmptyCalendarPreview() {
    StandbyTheme {
        CalendarView(state = CalendarUiState(upcomingEvents = emptyList()), isVisible = false)
    }
}

@Preview(name = "Notificaciones · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun NotificationsLandscapePreview() = SampleNotificationsPreview()

@Preview(name = "Notificaciones · 16:9", widthDp = 800, heightDp = 450)
@Composable
private fun NotificationsWidePreview() = SampleNotificationsPreview()

@Preview(name = "Notificaciones vacías · 19.5:9", widthDp = 891, heightDp = 411)
@Composable
private fun EmptyNotificationsLandscapePreview() = EmptyNotificationsPreview()

@Preview(name = "Notificaciones vacías · 16:9", widthDp = 800, heightDp = 450)
@Composable
private fun EmptyNotificationsWidePreview() = EmptyNotificationsPreview()

@Composable
private fun SampleNotificationsPreview() {
    StandbyTheme {
        NotificationsView(NotificationsUiState(notifications = emptyList()))
    }
}

@Composable
private fun EmptyNotificationsPreview() {
    StandbyTheme {
        NotificationsView(NotificationsUiState(notifications = emptyList()))
    }
}

@Preview(name = "Fotos · normal", widthDp = 891, heightDp = 411)
@Composable
private fun PhotosNormalPreview() {
    val settings = UserSettings(showPhotos = true)
    val photo = remember { createPreviewPhoto() }
    StandbyTheme(settings) {
        PhotosView(
            settings = settings,
            isVisible = false,
            decode = { _, _, _ -> null },
            onOpenSettings = {},
            nowOverride = previewTime,
            previewPhoto = photo,
        )
    }
}

@Preview(name = "Fotos · nocturno", widthDp = 891, heightDp = 411)
@Composable
private fun PhotosNightPreview() {
    val settings = UserSettings(showPhotos = true)
    val photo = remember { createPreviewPhoto() }
    StandbyTheme(settings, autoNightModeActive = true) {
        PhotosView(
            settings = settings,
            isVisible = false,
            decode = { _, _, _ -> null },
            onOpenSettings = {},
            nowOverride = previewTime,
            previewPhoto = photo,
        )
    }
}

@Preview(name = "Fotos · vacío", widthDp = 891, heightDp = 411)
@Composable
private fun PhotosEmptyPreview() {
    val settings = UserSettings(showPhotos = true)
    StandbyTheme(settings) {
        PhotosView(
            settings = settings,
            isVisible = false,
            decode = { _, _, _ -> null },
            onOpenSettings = {},
            nowOverride = previewTime,
        )
    }
}

private fun createPreviewPhoto(): ImageBitmap {
    val width = 320
    val height = 180
    val bitmap = ImageBitmap(width, height)
    val canvas = Canvas(bitmap)
    val skyPaint = Paint().apply {
        shader = LinearGradientShader(
            from = Offset(0f, 0f),
            to = Offset(0f, height.toFloat()),
            colors = listOf(Color(0xFF1F3B68), Color(0xFF7B4B6A), Color(0xFFE08E5B)),
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), skyPaint)
    val horizonPaint = Paint().apply { color = Color(0xFF161A26) }
    canvas.drawRect(0f, height * 0.68f, width.toFloat(), height.toFloat(), horizonPaint)
    return bitmap
}
