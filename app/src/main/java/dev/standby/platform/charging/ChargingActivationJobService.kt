package dev.standby.platform.charging

import android.app.job.JobParameters
import android.app.job.JobService
import android.util.Log
import dev.standby.StandbyApp
import dev.standby.domain.ChargingActivationDecision
import dev.standby.domain.ChargingActivationDecider
import dev.standby.domain.ChargingActivationPostDecision
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class ChargingActivationJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val runningJobs = ConcurrentHashMap<Int, Job>()

    override fun onStartJob(params: JobParameters): Boolean {
        lateinit var activationJob: Job
        activationJob = serviceScope.launch(start = CoroutineStart.LAZY) {
            try {
                process(params)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: SecurityException) {
                Log.i(TAG, "Job id=${params.jobId} ended: permission denied", error)
                finishJob(params)
            } catch (error: Exception) {
                Log.i(TAG, "Job id=${params.jobId} ended after an error", error)
                finishJob(params)
            } finally {
                runningJobs.remove(params.jobId, activationJob)
            }
        }
        runningJobs[params.jobId] = activationJob
        activationJob.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        runningJobs.remove(params.jobId)?.cancel()
        return true
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun process(params: JobParameters) {
        val app = application as? StandbyApp
        if (app == null) {
            Log.i(TAG, "Job id=${params.jobId} ended: settings repository unavailable")
            finishJob(params)
            return
        }

        val settings = app.container.settingsRepository.settings.first()
        val pluggedIn = ChargingActivationScheduler.isPluggedIn(this)
        val fired = ChargingActivationSession.hasFired(this)
        val decision = ChargingActivationDecider.decide(
            autoActivation = settings.autoActivation,
            isPluggedIn = pluggedIn,
            alreadyFiredThisSession = fired,
            consumeCurrentSession = false,
        )
        Log.i(TAG, "job start id=${params.jobId} isPluggedIn=$pluggedIn alreadyFired=$fired decision=$decision")

        var rescheduleWatchAfterFinish = false
        when (decision) {
            ChargingActivationDecision.Fire -> {
                val notificationResult = ChargingActivationSession.withLock {
                    if (ChargingActivationSession.hasFired(this)) {
                        null
                    } else {
                        val posted = StandbyActivationNotifier.post(this)
                        when (ChargingActivationDecider.decideAfterNotificationPost(posted)) {
                            ChargingActivationPostDecision.MarkFired ->
                                if (ChargingActivationSession.markFired(this)) true else null

                            ChargingActivationPostDecision.LeaveUnfired -> false
                        }
                    }
                }
                when (notificationResult) {
                    true -> {
                        if (params.jobId == ChargingActivationScheduler.WATCH_JOB_ID) {
                            rescheduleWatchAfterFinish = true
                        } else {
                            app.container.chargingActivationScheduler.ensureWatchJob()
                        }
                    }

                    false -> Log.i(TAG, "job id=${params.jobId} did not mark session: notification was not posted")
                    null -> Log.i(TAG, "job id=${params.jobId} skipped notification: session was consumed concurrently")
                }
            }

            ChargingActivationDecision.ConsumeCurrentSession -> {
                // JobService decisions do not consume; this branch is reserved for explicit UI synchronization.
                Log.i(TAG, "job id=${params.jobId} ignored UI-only session consumption decision")
            }

            ChargingActivationDecision.KeepWatching -> {
                if (params.jobId == ChargingActivationScheduler.WATCH_JOB_ID) {
                    rescheduleWatchAfterFinish = true
                } else {
                    app.container.chargingActivationScheduler.ensureWatchJob()
                }
            }

            ChargingActivationDecision.Rearm -> {
                ChargingActivationSession.clear(this)
                if (params.jobId != ChargingActivationScheduler.CHARGING_JOB_ID) {
                    app.container.chargingActivationScheduler.ensureChargingJob()
                }
                if (params.jobId != ChargingActivationScheduler.WATCH_JOB_ID) {
                    app.container.chargingActivationScheduler.cancelWatchJob()
                }
                finishJob(
                    params,
                    needsReschedule = params.jobId == ChargingActivationScheduler.CHARGING_JOB_ID,
                )
                return
            }

            ChargingActivationDecision.WaitForCharge -> {
                if (params.jobId == ChargingActivationScheduler.CHARGING_JOB_ID) {
                    finishJob(params, needsReschedule = true)
                    return
                }
                app.container.chargingActivationScheduler.ensureChargingJob()
            }

            ChargingActivationDecision.Cancel -> {
                app.container.chargingActivationScheduler.cancelJobs()
            }
        }
        finishJob(params, rescheduleWatchAfterFinish = rescheduleWatchAfterFinish)
    }

    private suspend fun finishJob(
        params: JobParameters,
        needsReschedule: Boolean = false,
        rescheduleWatchAfterFinish: Boolean = false,
    ) {
        withContext(NonCancellable) {
            withContext(Dispatchers.Main.immediate) {
                jobFinished(params, needsReschedule)
            }
            if (rescheduleWatchAfterFinish) {
                try {
                    val app = application as? StandbyApp
                    val scheduled = app?.container?.chargingActivationScheduler?.scheduleNextWatchJob() == true
                    Log.i(TAG, "job id=${params.jobId} chained watchdog scheduled=$scheduled")
                } catch (error: SecurityException) {
                    Log.i(TAG, "job id=${params.jobId} could not chain watchdog: permission denied", error)
                }
            }
        }
    }

    private companion object {
        const val TAG = "StandbyActivation"
    }
}
