package dev.standby.presentation.standby.widgets

import dev.standby.domain.model.BatteryStatus
import dev.standby.domain.model.TemperatureUnit
import dev.standby.domain.model.WeatherSnapshot

sealed interface WeatherUiState {
    data object Disabled : WeatherUiState
    data object NoLocation : WeatherUiState
    data class Loading(
        val unit: TemperatureUnit,
        val cached: WeatherSnapshot? = null,
    ) : WeatherUiState

    data class Available(
        val snapshot: WeatherSnapshot,
        val unit: TemperatureUnit,
    ) : WeatherUiState

    data class Error(
        val unit: TemperatureUnit,
        val lastKnown: WeatherSnapshot? = null,
    ) : WeatherUiState
}

data class BatteryWidgetState(
    val status: BatteryStatus?,
)
