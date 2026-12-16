package dev.standby.presentation.standby

import dev.standby.domain.DarkScreenStateMachine
import dev.standby.domain.MotionWakeDetector
import dev.standby.domain.model.LiveActivity
import dev.standby.platform.device.AccelerationSample
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
fun darkScreenFlow(
    enabled: Flow<Boolean>,
    lux: Flow<Float>,
    wakeEvents: Flow<Unit>,
    motionFactory: () -> Flow<AccelerationSample>,
    clock: () -> Long,
): Flow<Boolean> = enabled
    .distinctUntilChanged()
    .flatMapLatest { isEnabled ->
        if (!isEnabled) {
            flowOf(false)
        } else {
            activeDarkScreenFlow(
                lux = lux,
                wakeEvents = wakeEvents,
                motionFactory = motionFactory,
                clock = clock,
            )
        }
    }
    .distinctUntilChanged()

internal fun Flow<List<LiveActivity>>.activityWakeEvents(): Flow<Unit> = flow {
    var previous: Set<Pair<String, String>>? = null
    collect { activities ->
        val current = activities.mapTo(HashSet(activities.size)) { it.key to it.fingerprint }
        val prev = previous
        previous = current
        if (prev != null && current.any { it !in prev }) {
            emit(Unit)
        }
    }
}

private sealed interface DarkScreenInput {
    data class Lux(val value: Float) : DarkScreenInput
    data object Wake : DarkScreenInput
    data object Tick : DarkScreenInput
}

private fun activeDarkScreenFlow(
    lux: Flow<Float>,
    wakeEvents: Flow<Unit>,
    motionFactory: () -> Flow<AccelerationSample>,
    clock: () -> Long,
): Flow<Boolean> = channelFlow {
    var lastEmitted = false
    send(false)

    val machine = DarkScreenStateMachine()
    val inputs = Channel<DarkScreenInput>(Channel.UNLIMITED)
    var timerJob: Job? = null
    var motionJob: Job? = null

    suspend fun syncEffects() {
        val blanked = machine.isBlanked
        if (blanked != lastEmitted) {
            lastEmitted = blanked
            send(blanked)
        }

        if (blanked && motionJob == null) {
            motionJob = launch {
                val detector = MotionWakeDetector()
                motionFactory().collect { sample ->
                    if (detector.onSample(sample.x, sample.y, sample.z, sample.timestampMillis)) {
                        inputs.trySend(DarkScreenInput.Wake)
                    }
                }
            }
        } else if (!blanked && motionJob != null) {
            motionJob?.cancel()
            motionJob = null
        }

        timerJob?.cancel()
        timerJob = null
        val deadline = machine.nextDeadlineMillis()
        if (deadline != null) {
            val waitMillis = (deadline - clock()).coerceAtLeast(0L)
            timerJob = launch {
                delay(waitMillis)
                inputs.trySend(DarkScreenInput.Tick)
            }
        }
    }

    val luxJob = launch {
        lux.collect { value ->
            inputs.trySend(DarkScreenInput.Lux(value))
        }
    }
    val wakeJob = launch {
        wakeEvents.collect {
            inputs.trySend(DarkScreenInput.Wake)
        }
    }

    try {
        for (input in inputs) {
            val now = clock()
            when (input) {
                is DarkScreenInput.Lux -> machine.onLux(input.value, now)
                DarkScreenInput.Wake -> machine.onWakeEvent(now)
                DarkScreenInput.Tick -> machine.onTick(now)
            }
            syncEffects()
        }
    } finally {
        luxJob.cancel()
        wakeJob.cancel()
        timerJob?.cancel()
        motionJob?.cancel()
        inputs.close()
    }
}
