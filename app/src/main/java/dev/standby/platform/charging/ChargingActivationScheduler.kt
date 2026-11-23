package dev.standby.platform.charging

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.util.Log
import androidx.core.content.edit
import dev.standby.domain.ChargingActivationDecision
import dev.standby.domain.ChargingActivationDecider

/** Schedules the persistent charging trigger and its persistent unplugged-state watchdog. */
class ChargingActivationScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val jobScheduler = appContext.getSystemService(JobScheduler::class.java)
    private val serviceComponent = ComponentName(appContext, ChargingActivationJobService::class.java)

    /**
     * Synchronizes scheduled jobs. UI calls consume an already-connected, unfired session; process
     * startup calls leave it available for the charging job to activate.
     */
    fun synchronize(autoActivation: Boolean, consumeCurrentSession: Boolean) {
        ChargingActivationSession.withLock {
            val alreadyFired = ChargingActivationSession.hasFired(appContext)
            val pluggedIn = isPluggedIn(appContext)
            val decision = ChargingActivationDecider.decide(
                autoActivation = autoActivation,
                isPluggedIn = pluggedIn,
                alreadyFiredThisSession = alreadyFired,
                consumeCurrentSession = consumeCurrentSession,
            )
            val actions = mutableListOf<String>()

            when (decision) {
                ChargingActivationDecision.Cancel -> {
                    if (cancelJob(CHARGING_JOB_ID)) actions += "charging canceled"
                    if (cancelJob(WATCH_JOB_ID)) actions += "watchdog canceled"
                }

                ChargingActivationDecision.ConsumeCurrentSession -> {
                    ChargingActivationSession.markFired(appContext)
                    if (cancelJob(CHARGING_JOB_ID)) actions += "charging canceled"
                    actions += jobAction("watchdog", WATCH_JOB_ID, ensureWatchJob())
                }

                ChargingActivationDecision.KeepWatching -> {
                    if (cancelJob(CHARGING_JOB_ID)) actions += "charging canceled"
                    actions += jobAction("watchdog", WATCH_JOB_ID, ensureWatchJob())
                }

                ChargingActivationDecision.Rearm -> {
                    ChargingActivationSession.clear(appContext)
                    if (cancelJob(WATCH_JOB_ID)) actions += "watchdog canceled"
                    actions += jobAction("charging", CHARGING_JOB_ID, ensureChargingJob())
                }

                ChargingActivationDecision.WaitForCharge -> {
                    if (cancelJob(WATCH_JOB_ID)) actions += "watchdog canceled"
                    actions += jobAction("charging", CHARGING_JOB_ID, ensureChargingJob())
                }

                ChargingActivationDecision.Fire -> {
                    if (cancelJob(WATCH_JOB_ID)) actions += "watchdog canceled"
                    actions += jobAction("charging", CHARGING_JOB_ID, ensureChargingJob())
                }
            }

            Log.i(
                TAG,
                "sync mode=${if (consumeCurrentSession) "ui" else "process"} " +
                    "autoActivation=$autoActivation plugged=$pluggedIn alreadyFired=$alreadyFired " +
                    "decision=$decision jobs=${actions.ifEmpty { listOf("unchanged") }.joinToString()}",
            )
        }
    }

    fun cancelJobs() {
        val canceled = buildList {
            if (cancelJob(CHARGING_JOB_ID)) add("charging")
            if (cancelJob(WATCH_JOB_ID)) add("watchdog")
        }
        Log.i(TAG, "jobs canceled=${canceled.ifEmpty { listOf("none") }.joinToString()}")
    }

    fun ensureChargingJob(): Boolean {
        val existing = scheduledJob(CHARGING_JOB_ID)
        if (existing != null && existing.isPersisted && existing.isRequireCharging &&
            existing.service == serviceComponent
        ) return false

        if (existing != null) jobScheduler.cancel(CHARGING_JOB_ID)
        val info = JobInfo.Builder(CHARGING_JOB_ID, serviceComponent)
            .setRequiresCharging(true)
            .setPersisted(true)
            .build()
        val scheduled = jobScheduler.schedule(info) == JobScheduler.RESULT_SUCCESS
        Log.i(TAG, "charging job ${if (scheduled) "scheduled" else "rejected"}")
        return scheduled
    }

    fun ensureWatchJob(): Boolean {
        val existing = scheduledJob(WATCH_JOB_ID)
        if (isExpectedWatchJob(existing)) return false

        if (existing != null) jobScheduler.cancel(WATCH_JOB_ID)
        return scheduleWatchJob()
    }

    /** Schedules the next one-shot watchdog after this watchdog job has finished. */
    fun scheduleNextWatchJob(): Boolean {
        val existing = scheduledJob(WATCH_JOB_ID)
        if (existing != null) jobScheduler.cancel(WATCH_JOB_ID)
        return scheduleWatchJob()
    }

    fun cancelWatchJob() = cancelJob(WATCH_JOB_ID)

    private fun scheduleWatchJob(): Boolean {
        val info = JobInfo.Builder(WATCH_JOB_ID, serviceComponent)
            .setMinimumLatency(WATCH_MINIMUM_LATENCY_MILLIS)
            .setOverrideDeadline(WATCH_OVERRIDE_DEADLINE_MILLIS)
            .setPersisted(true)
            .build()
        val scheduled = jobScheduler.schedule(info) == JobScheduler.RESULT_SUCCESS
        Log.i(TAG, "watchdog job ${if (scheduled) "scheduled" else "rejected"}")
        return scheduled
    }

    private fun isExpectedWatchJob(job: JobInfo?): Boolean =
        job != null && job.isPersisted && !job.isPeriodic && !job.isRequireCharging &&
            job.service == serviceComponent &&
            job.minLatencyMillis == WATCH_MINIMUM_LATENCY_MILLIS &&
            job.maxExecutionDelayMillis == WATCH_OVERRIDE_DEADLINE_MILLIS

    private fun jobAction(name: String, jobId: Int, newlyScheduled: Boolean) = when {
        newlyScheduled -> "$name scheduled"
        scheduledJob(jobId) != null -> "$name already scheduled"
        else -> "$name not scheduled"
    }

    private fun scheduledJob(jobId: Int): JobInfo? =
        jobScheduler.allPendingJobs.firstOrNull { it.id == jobId }

    private fun cancelJob(jobId: Int): Boolean {
        if (scheduledJob(jobId) == null) return false
        jobScheduler.cancel(jobId)
        return true
    }

    companion object {
        const val CHARGING_JOB_ID = 23_301
        const val WATCH_JOB_ID = 23_302
        const val WATCH_MINIMUM_LATENCY_MILLIS = 60_000L
        const val WATCH_OVERRIDE_DEADLINE_MILLIS = 120_000L
        private const val TAG = "StandbyActivation"

        /** EXTRA_PLUGGED treats Samsung's 80% protection as connected even when status is NOT_CHARGING. */
        fun isPluggedIn(context: Context): Boolean? {
            val appContext = context.applicationContext
            val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val batteryState = try {
                if (Build.VERSION.SDK_INT >= 33) {
                    appContext.registerReceiver(null, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    appContext.registerReceiver(null, filter)
                }
            } catch (error: SecurityException) {
                Log.i(TAG, "Battery state unavailable: permission denied", error)
                return null
            }
            if (batteryState == null) {
                Log.i(TAG, "Battery state unavailable; preserving current session state")
                return null
            }
            return batteryState.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        }
    }
}

/** Stores only whether the current plugged-in session has already triggered. */
internal object ChargingActivationSession {
    private const val PREFERENCES = "charging_activation"
    private const val KEY_FIRED = "fired_this_session"

    fun <T> withLock(block: () -> T): T = synchronized(this, block)

    fun hasFired(context: Context): Boolean = synchronized(this) {
        preferences(context).getBoolean(KEY_FIRED, false)
    }

    fun markFired(context: Context): Boolean = synchronized(this) {
        val prefs = preferences(context)
        if (prefs.getBoolean(KEY_FIRED, false)) return@synchronized false
        prefs.edit(commit = true) { putBoolean(KEY_FIRED, true) }
        true
    }

    fun clear(context: Context) = synchronized(this) {
        preferences(context).edit(commit = true) { remove(KEY_FIRED) }
    }

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
}
