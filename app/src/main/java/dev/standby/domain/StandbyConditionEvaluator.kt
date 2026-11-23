package dev.standby.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest

data class StandbyCondition(
    val isActive: Boolean,
    val landscapeSide: DeviceOrientation? = null,
) {
    init {
        require(landscapeSide == null || landscapeSide.isLandscape)
        require(isActive || landscapeSide == null)
    }

    companion object {
        val Inactive = StandbyCondition(isActive = false)
    }
}

/** Identifies the synthetic initial state so a resumed host does not mistake it for a transition. */
data class StandbyConditionUpdate(
    val condition: StandbyCondition,
    val isInitial: Boolean,
)

class StandbyConditionEvaluator(
    private val activationDelayMillis: Long = DEFAULT_ACTIVATION_DELAY_MILLIS,
    private val deactivationDelayMillis: Long = DEFAULT_DEACTIVATION_DELAY_MILLIS,
) {
    init {
        require(activationDelayMillis >= 0) { "Activation delay must not be negative" }
        require(deactivationDelayMillis >= 0) { "Deactivation delay must not be negative" }
    }

    fun evaluate(
        charging: Flow<Boolean>,
        orientation: Flow<DeviceOrientation>,
    ): Flow<Boolean> = evaluateCondition(charging, orientation).map { it.isActive }.distinctUntilChanged()

    fun evaluateCondition(
        charging: Flow<Boolean>,
        orientation: Flow<DeviceOrientation>,
    ): Flow<StandbyCondition> = evaluateUpdates(charging, orientation)
        .map { it.condition }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun evaluateUpdates(
        charging: Flow<Boolean>,
        orientation: Flow<DeviceOrientation>,
    ): Flow<StandbyConditionUpdate> = flow {
        var active = false
        var landscapeSide: DeviceOrientation? = null
        emit(StandbyConditionUpdate(StandbyCondition.Inactive, isInitial = true))
        emitAll(
            combine(charging, orientation) { isCharging, deviceOrientation ->
                PowerAndOrientation(isCharging, deviceOrientation)
            }
                .distinctUntilChanged()
                .transformLatest { (isCharging, deviceOrientation) ->
                    when {
                        !isCharging -> {
                            active = false
                            landscapeSide = null
                            emit(StandbyConditionUpdate(StandbyCondition.Inactive, isInitial = false))
                        }

                        !active && deviceOrientation.isLandscape -> {
                            delay(activationDelayMillis)
                            active = true
                            landscapeSide = deviceOrientation
                            emit(
                                StandbyConditionUpdate(
                                    StandbyCondition(isActive = true, landscapeSide = landscapeSide),
                                    isInitial = false,
                                ),
                            )
                        }

                        !active -> {
                            emit(StandbyConditionUpdate(StandbyCondition.Inactive, isInitial = false))
                        }

                        deviceOrientation.isLandscape -> {
                            if (landscapeSide != deviceOrientation) {
                                landscapeSide = deviceOrientation
                                emit(
                                    StandbyConditionUpdate(
                                        StandbyCondition(isActive = true, landscapeSide = landscapeSide),
                                        isInitial = false,
                                    ),
                                )
                            }
                        }

                        deviceOrientation == DeviceOrientation.Portrait -> {
                            delay(deactivationDelayMillis)
                            active = false
                            landscapeSide = null
                            emit(StandbyConditionUpdate(StandbyCondition.Inactive, isInitial = false))
                        }

                        // Flat and Unknown preserve the current state and cancel pending transitions.
                        else -> Unit
                    }
                }
                .distinctUntilChanged(),
        )
    }

    private data class PowerAndOrientation(
        val isCharging: Boolean,
        val orientation: DeviceOrientation,
    )

    private companion object {
        const val DEFAULT_ACTIVATION_DELAY_MILLIS = 1_500L
        const val DEFAULT_DEACTIVATION_DELAY_MILLIS = 1_000L
    }
}
