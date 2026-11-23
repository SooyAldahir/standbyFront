package dev.standby.platform.device

import android.content.Context
import dev.standby.domain.StandbyConditionEvaluator
import dev.standby.domain.StandbyConditionUpdate
import kotlinx.coroutines.flow.Flow

/** Shared sensor-to-condition pipeline used by the dream and both Activity hosts. */
class StandbyConditionMonitor(context: Context) {
    private val powerMonitor = PowerMonitor(context)
    private val orientationMonitor = OrientationMonitor(context)
    private val evaluator = StandbyConditionEvaluator()

    fun observeUpdates(): Flow<StandbyConditionUpdate> = evaluator.evaluateUpdates(
        charging = powerMonitor.observeCharging(),
        orientation = orientationMonitor.observeOrientation(),
    )
}
