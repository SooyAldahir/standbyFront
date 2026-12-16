package dev.standby.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.standby.R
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
import dev.standby.presentation.components.ActionRow
import dev.standby.presentation.components.OptionRow
import dev.standby.presentation.components.RowDivider
import dev.standby.presentation.components.SettingsSection
import dev.standby.presentation.components.SwitchRow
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
) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var confirmClearPhotos by rememberSaveable { mutableStateOf(false) }
    var showWeatherCityDialog by rememberSaveable { mutableStateOf(false) }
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
                        onToggle = actions.onToggleLeftWidget,
                        onMoveUp = actions.onMoveLeftWidgetUp,
                        onMoveDown = actions.onMoveLeftWidgetDown,
                    )
                    RowDivider()
                    WidgetStackEditor(
                        title = stringResource(R.string.setting_widgets_right_stack),
                        activeWidgets = settings.rightWidgetStack,
                        onToggle = actions.onToggleRightWidget,
                        onMoveUp = actions.onMoveRightWidgetUp,
                        onMoveDown = actions.onMoveRightWidgetDown,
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
    onToggle: (WidgetType) -> Unit,
    onMoveUp: (WidgetType) -> Unit,
    onMoveDown: (WidgetType) -> Unit,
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
