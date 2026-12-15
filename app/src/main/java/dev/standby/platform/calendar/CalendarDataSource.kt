package dev.standby.platform.calendar

import android.Manifest
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.util.Log
import androidx.core.content.ContextCompat
import dev.standby.domain.CalendarInstanceValues
import dev.standby.platform.device.TimeTickSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/** Reads only visible instances in the next seven days and observes provider/time changes. */
class CalendarDataSource(context: Context) {

    private val appContext = context.applicationContext

    fun observeInstances(): Flow<List<CalendarInstanceValues>> = callbackFlow {
        val resolver = appContext.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                trySend(Unit)
            }
        }
        try {
            resolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied observing calendar changes")
        }

        val timeJob = launch {
            TimeTickSource.observe(appContext)
                .map { instant -> CalendarRefreshKey(instant.atZone(ZoneId.systemDefault()).toLocalDate(), ZoneId.systemDefault()) }
                .distinctUntilChanged()
                .collect { trySend(Unit) }
        }

        awaitClose {
            timeJob.cancel()
            runCatching { resolver.unregisterContentObserver(observer) }
                .onFailure { error -> Log.w(TAG, "Could not unregister calendar observer", error) }
        }
    }.conflate().map {
        withContext(Dispatchers.IO) { queryUpcomingInstances() }
    }

    private fun queryUpcomingInstances(): List<CalendarInstanceValues> {
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CALENDAR) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return emptyList()

        val start = Instant.now()
        val zoneId = ZoneId.systemDefault()
        val nowMillis = start.toEpochMilli()
        val endMillis = start.atZone(zoneId).plusDays(7).toInstant().toEpochMilli()
        val rangeUri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(nowMillis.toString())
            .appendPath(endMillis.toString())
            .build()
        val projection = arrayOf(
            CalendarContract.Instances._ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_COLOR,
            CalendarContract.Instances.STATUS,
            CalendarContract.Instances.VISIBLE,
            CalendarContract.Instances.START_DAY,
            CalendarContract.Instances.END_DAY,
        )

        return try {
            appContext.contentResolver.query(
                rangeUri,
                projection,
                "${CalendarContract.Instances.VISIBLE} = 1 AND " +
                    "(${CalendarContract.Instances.STATUS} IS NULL OR ${CalendarContract.Instances.STATUS} != ?)",
                arrayOf(CalendarContract.Events.STATUS_CANCELED.toString()),
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use(::readInstances).orEmpty()
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied calendar event access")
            emptyList()
        } catch (error: RuntimeException) {
            Log.e(TAG, "Could not query calendar instances", error)
            emptyList()
        }
    }

    private fun readInstances(cursor: Cursor): List<CalendarInstanceValues> {
        val idIndex = cursor.getColumnIndex(CalendarContract.Instances._ID)
        val titleIndex = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
        val beginIndex = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
        val endIndex = cursor.getColumnIndex(CalendarContract.Instances.END)
        val allDayIndex = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
        val colorIndex = cursor.getColumnIndex(CalendarContract.Instances.EVENT_COLOR)
        val statusIndex = cursor.getColumnIndex(CalendarContract.Instances.STATUS)
        val visibleIndex = cursor.getColumnIndex(CalendarContract.Instances.VISIBLE)
        val startDayIndex = cursor.getColumnIndex(CalendarContract.Instances.START_DAY)
        val endDayIndex = cursor.getColumnIndex(CalendarContract.Instances.END_DAY)
        if (idIndex < 0 || titleIndex < 0 || beginIndex < 0 || endIndex < 0 || allDayIndex < 0) {
            Log.w(TAG, "Calendar provider returned incomplete instance columns")
            return emptyList()
        }

        val events = ArrayList<CalendarInstanceValues>()
        while (cursor.moveToNext()) {
            val cancelled = statusIndex >= 0 && !cursor.isNull(statusIndex) &&
                cursor.getInt(statusIndex) == CalendarContract.Events.STATUS_CANCELED
            val visible = visibleIndex < 0 || cursor.getInt(visibleIndex) != 0
            val color = colorIndex.takeIf { it >= 0 && !cursor.isNull(it) }?.let(cursor::getInt)
            events += CalendarInstanceValues(
                id = cursor.getLong(idIndex),
                title = cursor.getString(titleIndex),
                beginMillis = cursor.getLong(beginIndex),
                endMillis = cursor.getLong(endIndex),
                allDay = cursor.getInt(allDayIndex) != 0,
                colorArgb = color,
                isVisible = visible,
                isCancelled = cancelled,
                startDay = startDayIndex.takeIf { it >= 0 && !cursor.isNull(it) }?.let(cursor::getInt),
                endDay = endDayIndex.takeIf { it >= 0 && !cursor.isNull(it) }?.let(cursor::getInt),
            )
        }
        return events
    }

    private data class CalendarRefreshKey(val day: java.time.LocalDate, val zoneId: ZoneId)

    private companion object {
        const val TAG = "StandbyCalendar"
    }
}
