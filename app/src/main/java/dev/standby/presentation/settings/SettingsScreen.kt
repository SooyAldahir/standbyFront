package dev.standby.presentation.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.standby.R
import dev.standby.domain.MAX_HOSTED_WIDGETS
import dev.standby.domain.WidgetStackSide
import dev.standby.domain.canAddHostedWidget
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.SavedWeatherLocation
import dev.standby.domain.model.ScreenOffDelay
import dev.standby.domain.model.TemperatureUnit
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.TimeFormat
import dev.standby.domain.model.UserSettings
import dev.standby.domain.model.WidgetType
import dev.standby.platform.calendar.CalendarPermissionStatus
import dev.standby.platform.location.LocationPermissionStatus
import dev.standby.platform.widgets.HostedWidgetSummary
import dev.standby.platform.widgets.InstalledWidgetProvider
import dev.standby.presentation.components.ActionRow
import dev.standby.presentation.components.OptionRow
import dev.standby.presentation.components.RowDivider
import dev.standby.presentation.components.SettingsSection
import dev.standby.presentation.components.SwitchRow
import dev.standby.presentation.theme.Black
import dev.standby.presentation.theme.Outline
import dev.standby.presentation.theme.SectionLabelStyle
import dev.standby.presentation.theme.StandbyTheme
import dev.standby.presentation.theme.accent

/** All callbacks the settings screen can trigger. Keeps the screen free of ViewModel references. */
data class SettingsActions(
    val onStartStandby: () -> Unit = {},
    val onAutoActivation: (Boolean) -> Unit = {},
    val onAutoNightMode: (Boolean) -> Unit = {},
    val onDarkScreenOff: (Boolean) -> Unit = {},
    val onNotificationsPermission: () -> Unit = {},
    val onOpenNotificationListenerSettings: () -> Unit = {},
    val onFullScreenIntentPermission: () -> Unit = {},
    val onKeepScreenOn: (Boolean) -> Unit = {},
    val onScreenOffDelay: (ScreenOffDelay) -> Unit = {},
    val onConfigureScreenSaver: () -> Unit = {},
    val onTimeFormat: (TimeFormat) -> Unit = {},
    val onClockStyle: (ClockStyle) -> Unit = {},
    val onTheme: (ThemeOption) -> Unit = {},
    val onShowDate: (Boolean) -> Unit = {},
    val onShowWeekday: (Boolean) -> Unit = {},
    val onShowNextAlarm: (Boolean) -> Unit = {},
    val onShowWidgets: (Boolean) -> Unit = {},
    val onWidgetAutoRotate: (Boolean) -> Unit = {},
    val onWidgetAnalogShowSeconds: (Boolean) -> Unit = {},
    val onToggleLeftWidget: (WidgetType) -> Unit = {},
    val onMoveLeftWidgetUp: (WidgetType) -> Unit = {},
    val onMoveLeftWidgetDown: (WidgetType) -> Unit = {},
    val onToggleRightWidget: (WidgetType) -> Unit = {},
    val onMoveRightWidgetUp: (WidgetType) -> Unit = {},
    val onMoveRightWidgetDown: (WidgetType) -> Unit = {},
    val onLoadInstalledWidgetProviders: () -> Unit = {},
    val onPickHostedWidget: (WidgetStackSide, InstalledWidgetProvider) -> Unit = { _, _ -> },
    val onMoveHostedWidgetUp: (WidgetStackSide, Int) -> Unit = { _, _ -> },
    val onMoveHostedWidgetDown: (WidgetStackSide, Int) -> Unit = { _, _ -> },
    val onRemoveHostedWidget: (WidgetStackSide, Int) -> Unit = { _, _ -> },
    val onWeatherEnabled: (Boolean) -> Unit = {},
    val onWeatherUnit: (TemperatureUnit) -> Unit = {},
    val onWeatherUseApproximateLocation: (Boolean) -> Unit = {},
    val onOpenLocationPermission: () -> Unit = {},
    val onSearchWeatherCity: (String) -> Unit = {},
    val onClearWeatherCity: () -> Unit = {},
    val onResetCitySearchState: () -> Unit = {},
    val onShowPhotos: (Boolean) -> Unit = {},
    val onPickPhotos: () -> Unit = {},
    val onClearPhotos: () -> Unit = {},
    val onShowCalendar: (Boolean) -> Unit = {},
    val onOpenCalendarPermission: () -> Unit = {},
    val onShowMusic: (Boolean) -> Unit = {},
    val onLyricsEnabled: (Boolean) -> Unit = {},
    val onShowNotifications: (Boolean) -> Unit = {},
    val onShowLiveActivities: (Boolean) -> Unit = {},
    val onReset: () -> Unit = {},
)

enum class ScreenSaverStatus { StandbySelected, OtherSelected, Unknown }

@Composable
fun SettingsScreen(
    settings: UserSettings?,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    screenSaverStatus: ScreenSaverStatus = ScreenSaverStatus.Unknown,
    notificationsAllowed: Boolean = false,
    notificationListenerAccessGranted: Boolean = false,
    fullScreenIntentAllowed: Boolean = true,
    calendarPermissionStatus: CalendarPermissionStatus = CalendarPermissionStatus.Denied,
    locationPermissionStatus: LocationPermissionStatus = LocationPermissionStatus.Denied,
    citySearchState: WeatherCitySearchState = WeatherCitySearchState.Idle,
    lightSensorAvailable: Boolean = true,
    hostedWidgetSummaries: Map<Int, HostedWidgetSummary> = emptyMap(),
    installedWidgetsState: InstalledWidgetsState = InstalledWidgetsState.Idle,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (settings != null) {
            SettingsContent(
                settings = settings,
                actions = actions,
                screenSaverStatus = screenSaverStatus,
                notificationsAllowed = notificationsAllowed,
                notificationListenerAccessGranted = notificationListenerAccessGranted,
                fullScreenIntentAllowed = fullScreenIntentAllowed,
                calendarPermissionStatus = calendarPermissionStatus,
                locationPermissionStatus = locationPermissionStatus,
                citySearchState = citySearchState,
                lightSensorAvailable = lightSensorAvailable,
                hostedWidgetSummaries = hostedWidgetSummaries,
                installedWidgetsState = installedWidgetsState,
            )
        }
    }
}

@Composable
private fun SettingsContent(
    settings: UserSettings,
    actions: SettingsActions,
    screenSaverStatus: ScreenSaverStatus,
    notificationsAllowed: Boolean,
    notificationListenerAccessGranted: Boolean,
    fullScreenIntentAllowed: Boolean,
    calendarPermissionStatus: CalendarPermissionStatus,
    locationPermissionStatus: LocationPermissionStatus,
    citySearchState: WeatherCitySearchState,
    lightSensorAvailable: Boolean,
    hostedWidgetSummaries: Map<Int, HostedWidgetSummary>,
    installedWidgetsState: InstalledWidgetsState,
) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var confirmClearPhotos by rememberSaveable { mutableStateOf(false) }
    var showWeatherCityDialog by rememberSaveable { mutableStateOf(false) }
    var hostedWidgetPickerSide by rememberSaveable { mutableStateOf<WidgetStackSide?>(null) }
    val canAddMoreHostedWidgets = canAddHostedWidget(
        left = settings.leftHostedWidgets,
        right = settings.rightHostedWidgets,
    )
    val insets = WindowInsets.safeDrawing.asPaddingValues()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = insets.calculateTopPadding() + 32.dp,
            bottom = insets.calculateBottomPadding() + 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        item {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = actions.onStartStandby,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Text(stringResource(R.string.action_start_standby), style = MaterialTheme.typography.titleMedium)
            }
        }

        item {
            SettingsSection(stringResource(R.string.section_behavior)) {
                SwitchRow(
                    title = stringResource(R.string.setting_auto_activation),
                    subtitle = stringResource(R.string.setting_auto_activation_desc),
                    checked = settings.autoActivation,
                    onCheckedChange = actions.onAutoActivation,
                )
                if (settings.autoActivation) {
                    RowDivider()
                    ActionRow(
                        title = stringResource(R.string.setting_notification_permission),
                        subtitle = stringResource(
                            if (notificationsAllowed) R.string.notification_permission_allowed
                            else R.string.action_allow_notifications,
                        ),
                        onClick = actions.onNotificationsPermission,
                    )
                    RowDivider()
                    ActionRow(
                        title = stringResource(R.string.setting_full_screen_notification_permission),
                        subtitle = stringResource(
                            if (fullScreenIntentAllowed) R.string.full_screen_intent_allowed
                            else R.string.action_allow_full_screen_intent,
                        ),
                        onClick = actions.onFullScreenIntentPermission,
                    )
                }
                RowDivider()
                SwitchRow(
                    title = stringResource(R.string.setting_auto_night_mode),
                    subtitle = stringResource(
                        if (lightSensorAvailable) {
                            R.string.setting_auto_night_mode_desc
                        } else {
                            R.string.setting_auto_night_mode_unavailable
                        },
                    ),
                    checked = lightSensorAvailable && settings.autoNightMode,
                    enabled = lightSensorAvailable,
                    onCheckedChange = actions.onAutoNightMode,
                )
                RowDivider()
                SwitchRow(
                    title = stringResource(R.string.setting_dark_screen_off),
                    subtitle = stringResource(
                        if (lightSensorAvailable) {
                            R.string.setting_dark_screen_off_desc
                        } else {
                            R.string.setting_auto_night_mode_unavailable
                        },
                    ),
                    checked = lightSensorAvailable && settings.darkScreenOff,
                    enabled = lightSensorAvailable,
                    onCheckedChange = actions.onDarkScreenOff,
                )
                RowDivider()
                SwitchRow(
                    title = stringResource(R.string.setting_keep_screen_on),
                    checked = settings.keepScreenOn,
                    onCheckedChange = actions.onKeepScreenOn,
                )
                RowDivider()
                OptionRow(
                    title = stringResource(R.string.setting_screen_off_delay),
                    selected = settings.screenOffDelay,
                    options = ScreenOffDelay.entries,
                    label = { stringResource(it.labelRes()) },
                    onSelect = actions.onScreenOffDelay,
                )
            }
        }

        item {
            SettingsSection(stringResource(R.string.section_screensaver)) {
                val statusLabel = when (screenSaverStatus) {
                    ScreenSaverStatus.StandbySelected -> R.string.screensaver_selected_standby
                    ScreenSaverStatus.OtherSelected -> R.string.screensaver_selected_other
                    ScreenSaverStatus.Unknown -> R.string.screensaver_unavailable
                }
                Text(
                    stringResource(statusLabel),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
                Text(
                    stringResource(R.string.screensaver_instructions),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                )
                Button(
                    onClick = actions.onConfigureScreenSaver,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(stringResource(R.string.action_configure_screensaver))
                }
            }
        }

        item {
            SettingsSection(stringResource(R.string.section_clock)) {
                OptionRow(
                    title = stringResource(R.string.setting_clock_style),
                    selected = settings.clockStyle,
                    options = ClockStyle.entries,
                    label = { stringResource(it.labelRes()) },
                    onSelect = actions.onClockStyle,
                )
                RowDivider()
                OptionRow(
                    title = stringResource(R.string.setting_theme),
                    selected = settings.theme,
                    options = ThemeOption.entries,
                    label = { stringResource(it.labelRes()) },
                    onSelect = actions.onTheme,
                    optionBadge = { option ->
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(option.accent())
                                .border(1.dp, Outline, CircleShape),
                        )
                    },
                )
                RowDivider()
                OptionRow(
                    title = stringResource(R.string.setting_time_format),
                    selected = settings.timeFormat,
                    options = TimeFormat.entries,
                    label = { stringResource(it.labelRes()) },
                    onSelect = actions.onTimeFormat,
                )
                RowDivider()
                SwitchRow(
                    title = stringResource(R.string.setting_show_date),
                    checked = settings.showDate,
                    onCheckedChange = actions.onShowDate,
                )
                RowDivider()
                SwitchRow(
                    title = stringResource(R.string.setting_show_weekday),
                    checked = settings.showWeekday,
                    onCheckedChange = actions.onShowWeekday,
                )
                RowDivider()
                SwitchRow(
                    title = stringResource(R.string.setting_show_next_alarm),
                    subtitle = stringResource(R.string.setting_show_next_alarm_desc),
                    checked = settings.showNextAlarm,
                    onCheckedChange = actions.onShowNextAlarm,
                )
            }
        }

        item {
            SettingsSection(stringResource(R.string.section_widgets)) {
                SwitchRow(
                    title = stringResource(R.string.setting_show_widgets),
                    subtitle = stringResource(R.string.setting_show_widgets_desc),
                    checked = settings.showWidgets,
                    onCheckedChange = actions.onShowWidgets,
                )
                if (settings.showWidgets) {
                    RowDivider()
                    SwitchRow(
                        title = stringResource(R.string.setting_widget_auto_rotate),
                        subtitle = stringResource(R.string.setting_widget_auto_rotate_desc),
                        checked = settings.widgetAutoRotate,
                        onCheckedChange = actions.onWidgetAutoRotate,
                    )
                    RowDivider()
                    SwitchRow(
                        title = stringResource(R.string.setting_widget_analog_seconds),
                        subtitle = stringResource(R.string.setting_widget_analog_seconds_desc),
                        checked = settings.widgetAnalogShowSeconds,
                        onCheckedChange = actions.onWidgetAnalogShowSeconds,
                    )
                    RowDivider()
                    WidgetStackEditor(
                        title = stringResource(R.string.setting_widgets_left_stack),
                        activeWidgets = settings.leftWidgetStack,
                        hostedWidgetIds = settings.leftHostedWidgets,
                        hostedWidgetSummaries = hostedWidgetSummaries,
                        canAddHosted = canAddMoreHostedWidgets,
                        onToggle = actions.onToggleLeftWidget,
                        onMoveUp = actions.onMoveLeftWidgetUp,
                        onMoveDown = actions.onMoveLeftWidgetDown,
                        onMoveHostedUp = { id -> actions.onMoveHostedWidgetUp(WidgetStackSide.Left, id) },
                        onMoveHostedDown = { id -> actions.onMoveHostedWidgetDown(WidgetStackSide.Left, id) },
                        onRemoveHosted = { id -> actions.onRemoveHostedWidget(WidgetStackSide.Left, id) },
                        onAddHosted = {
                            actions.onLoadInstalledWidgetProviders()
                            hostedWidgetPickerSide = WidgetStackSide.Left
                        },
                    )
                    RowDivider()
                    WidgetStackEditor(
                        title = stringResource(R.string.setting_widgets_right_stack),
                        activeWidgets = settings.rightWidgetStack,
                        hostedWidgetIds = settings.rightHostedWidgets,
                        hostedWidgetSummaries = hostedWidgetSummaries,
                        canAddHosted = canAddMoreHostedWidgets,
                        onToggle = actions.onToggleRightWidget,
                        onMoveUp = actions.onMoveRightWidgetUp,
                        onMoveDown = actions.onMoveRightWidgetDown,
                        onMoveHostedUp = { id -> actions.onMoveHostedWidgetUp(WidgetStackSide.Right, id) },
                        onMoveHostedDown = { id -> actions.onMoveHostedWidgetDown(WidgetStackSide.Right, id) },
                        onRemoveHosted = { id -> actions.onRemoveHostedWidget(WidgetStackSide.Right, id) },
                        onAddHosted = {
                            actions.onLoadInstalledWidgetProviders()
                            hostedWidgetPickerSide = WidgetStackSide.Right
                        },
                    )
                    RowDivider()
                    SwitchRow(
                        title = stringResource(R.string.setting_weather_enabled),
                        subtitle = stringResource(R.string.setting_weather_privacy),
                        checked = settings.weatherEnabled,
                        onCheckedChange = actions.onWeatherEnabled,
                    )
                    if (settings.weatherEnabled) {
                        RowDivider()
                        OptionRow(
                            title = stringResource(R.string.setting_weather_unit),
                            selected = settings.weatherUnit,
                            options = TemperatureUnit.entries,
                            label = { stringResource(it.labelRes()) },
                            onSelect = actions.onWeatherUnit,
                        )
                        RowDivider()
                        val citySubtitle = settings.weatherLocation?.let { location ->
                            stringResource(
                                R.string.setting_weather_city_summary,
                                location.cityName,
                                location.latitude,
                                location.longitude,
                            )
                        } ?: stringResource(R.string.setting_weather_city_unset)
                        ActionRow(
                            title = stringResource(R.string.setting_weather_city),
                            subtitle = citySubtitle,
                            onClick = {
                                actions.onResetCitySearchState()
                                showWeatherCityDialog = true
                            },
                        )
                        RowDivider()
                        SwitchRow(
                            title = stringResource(R.string.setting_weather_approx_location),
                            subtitle = stringResource(R.string.setting_weather_approx_location_desc),
                            checked = settings.weatherUseApproximateLocation,
                            onCheckedChange = actions.onWeatherUseApproximateLocation,
                        )
                        if (settings.weatherUseApproximateLocation) {
                            RowDivider()
                            LocationPermissionRow(
                                status = locationPermissionStatus,
                                onOpenPermission = actions.onOpenLocationPermission,
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSection(stringResource(R.string.section_modules)) {
                SwitchRow(
                    title = stringResource(R.string.setting_show_photos),
                    subtitle = stringResource(R.string.setting_photos_privacy),
                    checked = settings.showPhotos,
                    onCheckedChange = actions.onShowPhotos,
                )
                if (settings.showPhotos) {
                    RowDivider()
                    PhotosSelectionRow(
                        photoCount = settings.photoUris.size,
                        onPickPhotos = actions.onPickPhotos,
                        onRequestClear = { confirmClearPhotos = true },
                    )
                }
                RowDivider()
                SwitchRow(
                    title = stringResource(R.string.setting_show_music),
                    checked = settings.showMusic,
                    onCheckedChange = actions.onShowMusic,
                )
                if (settings.showMusic) {
                    RowDivider()
                    SwitchRow(
                        title = stringResource(R.string.setting_lyrics_lrclib),
                        subtitle = stringResource(R.string.setting_lyrics_privacy),
                        checked = settings.lyricsEnabled,
                        onCheckedChange = actions.onLyricsEnabled,
                    )
                }
                RowDivider()
                SwitchRow(
                    title = stringResource(R.string.setting_show_calendar),
                    checked = settings.showCalendar,
                    onCheckedChange = actions.onShowCalendar,
                )
                if (settings.showCalendar) {
                    RowDivider()
                    CalendarPermissionRow(
                        status = calendarPermissionStatus,
                        onOpenPermission = actions.onOpenCalendarPermission,
                    )
                }
                RowDivider()
                SwitchRow(
                    title = stringResource(R.string.setting_show_notifications),
                    checked = settings.showNotifications,
                    onCheckedChange = actions.onShowNotifications,
                )
                RowDivider()
                SwitchRow(
                    title = stringResource(R.string.setting_show_live_activities),
                    subtitle = stringResource(R.string.setting_show_live_activities_desc),
                    checked = settings.showLiveActivities,
                    onCheckedChange = actions.onShowLiveActivities,
                )
                if (settings.showNotifications || settings.showMusic || settings.showLiveActivities) {
                    RowDivider()
                    NotificationListenerAccessRow(
                        isGranted = notificationListenerAccessGranted,
                        onGrant = actions.onOpenNotificationListenerSettings,
                    )
                }
            }
        }

        item {
            SettingsSection(stringResource(R.string.section_other)) {
                ActionRow(
                    title = stringResource(R.string.setting_reset),
                    onClick = { confirmReset = true },
                )
            }
        }
    }

    if (hostedWidgetPickerSide != null) {
        val side = hostedWidgetPickerSide!!
        HostedWidgetPickerDialog(
            state = installedWidgetsState,
            onSelect = { provider ->
                hostedWidgetPickerSide = null
                actions.onPickHostedWidget(side, provider)
            },
            onDismiss = { hostedWidgetPickerSide = null },
        )
    }

    if (showWeatherCityDialog) {
        WeatherCityDialog(
            currentLocation = settings.weatherLocation,
            searchState = citySearchState,
            onSearch = actions.onSearchWeatherCity,
            onClear = actions.onClearWeatherCity,
            onDismiss = {
                showWeatherCityDialog = false
                actions.onResetCitySearchState()
            },
        )
    }

    if (confirmClearPhotos) {
        AlertDialog(
            onDismissRequest = { confirmClearPhotos = false },
            title = { Text(stringResource(R.string.clear_photos_title)) },
            text = { Text(stringResource(R.string.clear_photos_message)) },
            confirmButton = {
                TextButton(onClick = {
                    actions.onClearPhotos()
                    confirmClearPhotos = false
                }) { Text(stringResource(R.string.action_clear_photos)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearPhotos = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.reset_title)) },
            text = { Text(stringResource(R.string.reset_message)) },
            confirmButton = {
                TextButton(onClick = {
                    actions.onReset()
                    confirmReset = false
                }) { Text(stringResource(R.string.action_reset)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

@Composable
private fun WidgetStackEditor(
    title: String,
    activeWidgets: List<WidgetType>,
    hostedWidgetIds: List<Int>,
    hostedWidgetSummaries: Map<Int, HostedWidgetSummary>,
    canAddHosted: Boolean,
    onToggle: (WidgetType) -> Unit,
    onMoveUp: (WidgetType) -> Unit,
    onMoveDown: (WidgetType) -> Unit,
    onMoveHostedUp: (Int) -> Unit,
    onMoveHostedDown: (Int) -> Unit,
    onRemoveHosted: (Int) -> Unit,
    onAddHosted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val orderedWidgets = activeWidgets + WidgetType.entries.filterNot { it in activeWidgets }
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(),
            style = SectionLabelStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
        )
        orderedWidgets.forEach { widget ->
            val activeIndex = activeWidgets.indexOf(widget)
            val isActive = activeIndex >= 0
            val widgetLabel = stringResource(widget.labelRes())
            val moveUpDescription = stringResource(R.string.widget_move_up_description, widgetLabel)
            val moveDownDescription = stringResource(R.string.widget_move_down_description, widgetLabel)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .toggleable(
                            value = isActive,
                            role = Role.Checkbox,
                            onValueChange = { onToggle(widget) },
                        )
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = isActive,
                        onCheckedChange = null,
                    )
                    Text(
                        text = widgetLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }

                IconButton(
                    onClick = { onMoveUp(widget) },
                    enabled = isActive && activeIndex > 0,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_up),
                        contentDescription = moveUpDescription,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = { onMoveDown(widget) },
                    enabled = isActive && activeIndex < activeWidgets.lastIndex,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_down),
                        contentDescription = moveDownDescription,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.setting_hosted_widgets_title).uppercase(),
            style = SectionLabelStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        )

        hostedWidgetIds.forEachIndexed { index, id ->
            val summary = hostedWidgetSummaries[id]
            val widgetLabel = summary?.label ?: stringResource(R.string.hosted_widget_unavailable)
            val appName = summary?.appName?.takeIf { it.isNotBlank() && !it.equals(widgetLabel, ignoreCase = true) }
            val moveUpDescription = stringResource(R.string.widget_move_up_description, widgetLabel)
            val moveDownDescription = stringResource(R.string.widget_move_down_description, widgetLabel)
            val removeDescription = stringResource(R.string.widget_remove_description, widgetLabel)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (summary?.icon != null) {
                        Image(
                            bitmap = summary.icon,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = widgetLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (appName != null) {
                        Text(
                            text = appName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = { onMoveHostedUp(id) },
                    enabled = index > 0,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_up),
                        contentDescription = moveUpDescription,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = { onMoveHostedDown(id) },
                    enabled = index < hostedWidgetIds.lastIndex,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_down),
                        contentDescription = moveDownDescription,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = { onRemoveHosted(id) },
                    modifier = Modifier.semantics { contentDescription = removeDescription },
                ) {
                    CloseGlyph(modifier = Modifier.size(18.dp))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedButton(
                onClick = onAddHosted,
                enabled = canAddHosted,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.setting_hosted_widgets_add))
            }
            if (!canAddHosted) {
                Text(
                    text = pluralStringResource(
                        R.plurals.setting_hosted_widgets_limit,
                        MAX_HOSTED_WIDGETS,
                        MAX_HOSTED_WIDGETS,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CloseGlyph(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier = modifier) {
        val inset = size.minDimension * 0.22f
        val stroke = 1.8.dp.toPx()
        drawLine(
            color = color,
            start = Offset(inset, inset),
            end = Offset(size.width - inset, size.height - inset),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width - inset, inset),
            end = Offset(inset, size.height - inset),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun HostedWidgetPickerDialog(
    state: InstalledWidgetsState,
    onSelect: (InstalledWidgetProvider) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .heightIn(max = 560.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.hosted_widget_picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                ) {
                    when (state) {
                        InstalledWidgetsState.Idle,
                        InstalledWidgetsState.Loading -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                Text(
                                    text = stringResource(R.string.hosted_widget_picker_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        is InstalledWidgetsState.Ready -> {
                            if (state.providers.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.hosted_widget_picker_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                                )
                            } else {
                                val samsungProviders = state.providers.filter { it.isSamsung }
                                val otherProviders = state.providers.filterNot { it.isSamsung }
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                ) {
                                    if (samsungProviders.isNotEmpty()) {
                                        item(key = "header_samsung") {
                                            Text(
                                                text = stringResource(R.string.hosted_widget_picker_samsung).uppercase(),
                                                style = SectionLabelStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                            )
                                        }
                                        items(
                                            items = samsungProviders,
                                            key = { "${it.providerInfo.provider.flattenToShortString()}:${it.providerInfo.profile}" },
                                        ) { provider ->
                                            InstalledWidgetProviderRow(
                                                provider = provider,
                                                onClick = { onSelect(provider) },
                                            )
                                        }
                                    }
                                    if (otherProviders.isNotEmpty()) {
                                        if (samsungProviders.isNotEmpty()) {
                                            item(key = "header_other") {
                                                Text(
                                                    text = stringResource(R.string.hosted_widget_picker_other).uppercase(),
                                                    style = SectionLabelStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(
                                                        start = 8.dp,
                                                        end = 8.dp,
                                                        top = 14.dp,
                                                        bottom = 8.dp,
                                                    ),
                                                )
                                            }
                                        }
                                        items(
                                            items = otherProviders,
                                            key = { "${it.providerInfo.provider.flattenToShortString()}:${it.providerInfo.profile}" },
                                        ) { provider ->
                                            InstalledWidgetProviderRow(
                                                provider = provider,
                                                onClick = { onSelect(provider) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun InstalledWidgetProviderRow(
    provider: InstalledWidgetProvider,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(88.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center,
        ) {
            val preview = provider.preview
            val icon = provider.icon
            when {
                preview != null -> Image(
                    bitmap = preview,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                    contentScale = ContentScale.Fit,
                )

                icon != null -> Image(
                    bitmap = icon,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = provider.label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = provider.appName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WeatherCityDialog(
    currentLocation: SavedWeatherLocation?,
    searchState: WeatherCitySearchState,
    onSearch: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var cityInput by rememberSaveable(currentLocation?.cityName) {
        mutableStateOf(currentLocation?.cityName.orEmpty())
    }
    val isSearching = searchState == WeatherCitySearchState.Searching

    LaunchedEffect(searchState) {
        if (searchState == WeatherCitySearchState.Saved) {
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.weather_city_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cityInput,
                    onValueChange = { cityInput = it },
                    label = { Text(stringResource(R.string.weather_city_dialog_hint)) },
                    singleLine = true,
                    enabled = !isSearching,
                    modifier = Modifier.fillMaxWidth(),
                )
                val feedbackRes = when (searchState) {
                    WeatherCitySearchState.Searching -> R.string.weather_city_searching
                    WeatherCitySearchState.NotFound -> R.string.weather_city_not_found
                    WeatherCitySearchState.Error -> R.string.weather_city_error
                    WeatherCitySearchState.Idle,
                    WeatherCitySearchState.Saved -> null
                }
                if (feedbackRes != null) {
                    Text(
                        text = stringResource(feedbackRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSearch(cityInput) },
                enabled = !isSearching && cityInput.isNotBlank(),
            ) {
                Text(stringResource(R.string.weather_city_dialog_search))
            }
        },
        dismissButton = {
            Row {
                if (currentLocation != null) {
                    TextButton(
                        onClick = onClear,
                        enabled = !isSearching,
                    ) {
                        Text(stringResource(R.string.weather_city_dialog_clear))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Composable
private fun PhotosSelectionRow(
    photoCount: Int,
    onPickPhotos: () -> Unit,
    onRequestClear: () -> Unit,
) {
    val summary = if (photoCount == 0) {
        stringResource(R.string.setting_photos_empty)
    } else {
        pluralStringResource(R.plurals.setting_photos_count, photoCount, photoCount)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = onPickPhotos) {
                Text(stringResource(R.string.action_pick_photos))
            }
            if (photoCount > 0) {
                TextButton(onClick = onRequestClear) {
                    Text(stringResource(R.string.action_clear_photos))
                }
            }
        }
    }
}

@Composable
private fun LocationPermissionRow(status: LocationPermissionStatus, onOpenPermission: () -> Unit) {
    val subtitle = when (status) {
        LocationPermissionStatus.Granted -> R.string.location_permission_granted
        LocationPermissionStatus.Denied -> R.string.location_permission_denied
        LocationPermissionStatus.DeniedPermanently -> R.string.location_permission_denied_permanently
    }
    val action = status != LocationPermissionStatus.Granted
    ActionRow(
        title = stringResource(R.string.location_permission_title),
        subtitle = stringResource(subtitle),
        onClick = if (action) onOpenPermission else ({}),
    )
}

@Composable
private fun CalendarPermissionRow(status: CalendarPermissionStatus, onOpenPermission: () -> Unit) {
    val subtitle = when (status) {
        CalendarPermissionStatus.Granted -> R.string.calendar_permission_granted
        CalendarPermissionStatus.Denied -> R.string.calendar_permission_denied
        CalendarPermissionStatus.DeniedPermanently -> R.string.calendar_permission_denied_permanently
    }
    val action = status != CalendarPermissionStatus.Granted
    ActionRow(
        title = stringResource(R.string.calendar_permission_title),
        subtitle = stringResource(subtitle),
        onClick = if (action) onOpenPermission else ({}),
    )
}

@Composable
private fun NotificationListenerAccessRow(isGranted: Boolean, onGrant: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.notification_access_title),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        if (isGranted) {
            Text(
                text = stringResource(R.string.notification_access_granted),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Button(onClick = onGrant) {
                Text(stringResource(R.string.notification_access_grant))
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, heightDp = 1900)
@Composable
private fun SettingsScreenPreview() {
    StandbyTheme { SettingsScreen(UserSettings(), SettingsActions()) }
}
