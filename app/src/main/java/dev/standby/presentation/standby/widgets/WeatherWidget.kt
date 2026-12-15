package dev.standby.presentation.standby.widgets

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.standby.R
import dev.standby.domain.formatTemperature
import dev.standby.domain.model.HourlyWeatherForecast
import dev.standby.domain.model.TemperatureUnit
import dev.standby.domain.model.WeatherCondition
import dev.standby.domain.model.WeatherSnapshot
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WeatherWidget(
    state: WeatherUiState,
    use24Hour: Boolean,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    when (state) {
        WeatherUiState.Disabled -> WeatherActionState(
            message = stringResource(R.string.widget_weather_configure),
            actionLabel = stringResource(R.string.widget_weather_open_settings),
            onAction = onOpenSettings,
            modifier = modifier,
        )

        WeatherUiState.NoLocation -> WeatherActionState(
            message = stringResource(R.string.widget_weather_no_location),
            actionLabel = stringResource(R.string.widget_weather_open_settings),
            onAction = onOpenSettings,
            modifier = modifier,
        )

        is WeatherUiState.Loading -> {
            if (state.cached != null) {
                WeatherForecastContent(
                    snapshot = state.cached,
                    unit = state.unit,
                    use24Hour = use24Hour,
                    staleStatusLabel = null,
                    modifier = modifier,
                )
            } else {
                val loadingLabel = stringResource(R.string.widget_weather_loading)
                Column(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(24.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = loadingLabel
                        },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        color = primaryColor,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = loadingLabel,
                        color = secondaryColor,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        is WeatherUiState.Available -> WeatherForecastContent(
            snapshot = state.snapshot,
            unit = state.unit,
            use24Hour = use24Hour,
            staleStatusLabel = null,
            modifier = modifier,
        )

        is WeatherUiState.Error -> {
            if (state.lastKnown != null) {
                val locale = LocalConfiguration.current.locales[0]
                val updatedTime = formatUpdatedClockTime(
                    updatedAtMillis = state.lastKnown.updatedAtMillis,
                    use24Hour = use24Hour,
                    locale = locale,
                )
                val staleLabel = stringResource(R.string.widget_weather_stale_time, updatedTime)
                WeatherForecastContent(
                    snapshot = state.lastKnown,
                    unit = state.unit,
                    use24Hour = use24Hour,
                    staleStatusLabel = staleLabel,
                    modifier = modifier,
                )
            } else {
                val errorLabel = stringResource(R.string.widget_weather_error)
                Column(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(24.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = errorLabel
                        },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_weather_cloudy),
                        contentDescription = null,
                        tint = secondaryColor,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = errorLabel,
                        color = secondaryColor,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherActionState(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
            .semantics { contentDescription = message },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_weather_partly_cloudy),
            contentDescription = null,
            tint = secondaryColor,
            modifier = Modifier.size(30.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            color = secondaryColor,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        TextButton(
            onClick = onAction,
            modifier = Modifier.padding(top = 4.dp),
        ) {
            Text(text = actionLabel, color = primaryColor)
        }
    }
}

@Composable
private fun WeatherForecastContent(
    snapshot: WeatherSnapshot,
    unit: TemperatureUnit,
    use24Hour: Boolean,
    staleStatusLabel: String?,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val locationLabel = snapshot.locationName
        ?.takeIf(String::isNotBlank)
        ?: stringResource(R.string.widget_weather_approximate_location)
    val conditionLabel = stringResource(snapshot.condition.labelRes())
    val currentTempText = formatTemperature(snapshot.temperatureCelsius, unit)
    val highText = formatTemperature(snapshot.highCelsius, unit)
    val lowText = formatTemperature(snapshot.lowCelsius, unit)
    val highLowText = stringResource(R.string.widget_weather_high_low, highText, lowText)
    val baseDescription = stringResource(
        R.string.widget_weather_description,
        locationLabel,
        currentTempText,
        conditionLabel,
        highText,
        lowText,
    )
    val fullDescription = if (staleStatusLabel != null) {
        "$baseDescription $staleStatusLabel."
    } else {
        baseDescription
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 22.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = fullDescription
            },
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = locationLabel,
                    color = primaryColor,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (staleStatusLabel != null) {
                    Text(
                        text = staleStatusLabel,
                        color = secondaryColor,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Icon(
                painter = painterResource(snapshot.condition.iconRes(snapshot.isDay)),
                contentDescription = null,
                tint = primaryColor,
                modifier = Modifier.size(30.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = currentTempText,
                color = primaryColor,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 54.sp,
                    lineHeight = 56.sp,
                    fontWeight = FontWeight.Light,
                ),
                maxLines = 1,
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = conditionLabel,
                    color = primaryColor,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = highLowText,
                    color = secondaryColor,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
            }
        }

        if (snapshot.hourly.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                snapshot.hourly.take(5).forEach { entry ->
                    HourlyForecastSlot(
                        entry = entry,
                        unit = unit,
                        use24Hour = use24Hour,
                        locale = locale,
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlyForecastSlot(
    entry: HourlyWeatherForecast,
    unit: TemperatureUnit,
    use24Hour: Boolean,
    locale: Locale,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val hourText = if (use24Hour) {
        entry.time.format(DateTimeFormatter.ofPattern("HH", locale)) + "h"
    } else {
        val hour12 = ((entry.time.hour + 11) % 12) + 1
        val suffix = if (entry.time.hour < 12) "a" else "p"
        "$hour12$suffix"
    }
    val isDaySlot = entry.time.hour in 6..19

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = hourText,
            color = secondaryColor,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
        Icon(
            painter = painterResource(entry.condition.iconRes(isDay = isDaySlot)),
            contentDescription = null,
            tint = primaryColor.copy(alpha = 0.88f),
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = formatTemperature(entry.temperatureCelsius, unit),
            color = primaryColor,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}

private fun formatUpdatedClockTime(
    updatedAtMillis: Long,
    use24Hour: Boolean,
    locale: Locale,
): String {
    val pattern = if (use24Hour) "HH:mm" else "h:mm a"
    return Instant.ofEpochMilli(updatedAtMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern(pattern, locale))
}

@DrawableRes
fun WeatherCondition.iconRes(isDay: Boolean = true): Int = when (this) {
    WeatherCondition.Clear -> if (isDay) R.drawable.ic_weather_clear_day else R.drawable.ic_weather_clear_night
    WeatherCondition.PartlyCloudy -> if (isDay) R.drawable.ic_weather_partly_cloudy else R.drawable.ic_weather_clear_night
    WeatherCondition.Cloudy -> R.drawable.ic_weather_cloudy
    WeatherCondition.Fog -> R.drawable.ic_weather_fog
    WeatherCondition.Drizzle,
    WeatherCondition.Rain,
    WeatherCondition.Showers -> R.drawable.ic_weather_rain
    WeatherCondition.FreezingRain,
    WeatherCondition.Snow -> R.drawable.ic_weather_snow
    WeatherCondition.Thunderstorm -> R.drawable.ic_weather_thunderstorm
    WeatherCondition.Unknown -> R.drawable.ic_weather_cloudy
}

@StringRes
fun WeatherCondition.labelRes(): Int = when (this) {
    WeatherCondition.Clear -> R.string.weather_condition_clear
    WeatherCondition.PartlyCloudy -> R.string.weather_condition_partly_cloudy
    WeatherCondition.Cloudy -> R.string.weather_condition_cloudy
    WeatherCondition.Fog -> R.string.weather_condition_fog
    WeatherCondition.Drizzle -> R.string.weather_condition_drizzle
    WeatherCondition.Rain -> R.string.weather_condition_rain
    WeatherCondition.FreezingRain -> R.string.weather_condition_freezing_rain
    WeatherCondition.Snow -> R.string.weather_condition_snow
    WeatherCondition.Showers -> R.string.weather_condition_showers
    WeatherCondition.Thunderstorm -> R.string.weather_condition_thunderstorm
    WeatherCondition.Unknown -> R.string.weather_condition_unknown
}
