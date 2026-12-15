package dev.standby.platform.device

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import dev.standby.domain.model.NextAlarm
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Observes the system's next scheduled alarm clock without requiring additional permissions. */
class NextAlarmSource(context: Context) {
    private val appContext = context.applicationContext

    fun observeNextAlarm(): Flow<NextAlarm?> = callbackFlow {
        val alarmManager = appContext.getSystemService<AlarmManager>()
        if (alarmManager == null) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED) {
                    trySend(readNextAlarm(alarmManager))
                }
            }
        }

        val filter = IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        trySend(readNextAlarm(alarmManager))

        awaitClose {
            try {
                appContext.unregisterReceiver(receiver)
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Next alarm receiver was already unregistered", error)
            }
        }
    }.distinctUntilChanged()

    private fun readNextAlarm(alarmManager: AlarmManager): NextAlarm? {
        val alarmInfo = try {
            alarmManager.nextAlarmClock
        } catch (error: SecurityException) {
            Log.e(TAG, "Could not read next alarm clock", error)
            return null
        }
        val triggerTime = alarmInfo?.triggerTime ?: return null
        return if (triggerTime > 0L) NextAlarm(triggerAtMillis = triggerTime) else null
    }

    private companion object {
        const val TAG = "NextAlarmSource"
    }
}
