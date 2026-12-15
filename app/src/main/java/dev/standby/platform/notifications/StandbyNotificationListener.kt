package dev.standby.platform.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import dev.standby.R
import dev.standby.StandbyApp
import dev.standby.data.notifications.NotificationRepository
import dev.standby.domain.NotificationMapper
import dev.standby.domain.model.StandbyNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** System-bound listener. All notification extraction and icon work runs off the main thread. */
class StandbyNotificationListener : NotificationListenerService() {

    private val events = Channel<Event>(Channel.UNLIMITED)
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(serviceJob + Dispatchers.IO)
    private lateinit var repository: NotificationRepository
    private lateinit var accessState: NotificationAccessState
    private lateinit var displayInfoCache: NotificationDisplayInfoCache
    private val extractor = NotificationSnapshotExtractor()
    @Volatile
    private var listenerConnected = false

    override fun onCreate() {
        super.onCreate()
        val container = (application as StandbyApp).container
        repository = container.notificationRepository
        accessState = container.notificationAccessState
        displayInfoCache = container.notificationDisplayInfoCache

        serviceScope.launch {
            for (event in events) {
                when (event) {
                    Event.LoadActive -> loadActiveNotifications()
                    is Event.Posted -> processPosted(event.notification)
                    is Event.Removed -> repository.remove(event.key)
                    Event.Disconnected -> repository.clear()
                }
            }
        }
        serviceScope.launch {
            repository.enabled.collect { enabled ->
                if (enabled) enqueue(Event.LoadActive)
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        listenerConnected = true
        serviceScope.launch { accessState.refresh() }
        enqueue(Event.LoadActive)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!repository.enabled.value) return
        enqueue(Event.Posted(sbn))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (!repository.enabled.value) return
        enqueue(Event.Removed(sbn.key))
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        listenerConnected = false
        serviceScope.launch { accessState.refresh() }
        enqueue(Event.Disconnected)
    }

    override fun onDestroy() {
        events.close()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun enqueue(event: Event) {
        if (events.trySend(event).isFailure) {
            Log.w(TAG, "Could not queue notification listener update")
        }
    }

    private fun loadActiveNotifications() {
        if (!listenerConnected || !repository.enabled.value) return
        val active = try {
            activeNotifications?.toList().orEmpty()
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied access to active notifications", error)
            repository.clear()
            return
        } catch (error: RuntimeException) {
            Log.e(TAG, "Could not read active notifications", error)
            repository.clear()
            return
        }
        repository.replaceAll(active.mapNotNull(::toStandbyNotification))
    }

    private fun processPosted(sbn: StatusBarNotification) {
        if (!repository.enabled.value) return
        val notification = toStandbyNotification(sbn)
        if (notification == null) {
            repository.remove(sbn.key)
        } else {
            repository.upsert(notification)
        }
    }

    private fun toStandbyNotification(sbn: StatusBarNotification): StandbyNotification? {
        return try {
            val snapshot = extractor.snapshot(sbn)
            val mapped = NotificationMapper.map(
                snapshot = snapshot,
                appName = sbn.packageName,
                ownPackageName = packageName,
                hiddenContent = getString(R.string.notification_hidden_content),
            ) ?: return null
            val notification = sbn.notification
            val builderApplicationInfo = extractor.builderApplicationInfo(notification)
            val appName = displayInfoCache.appName(sbn.packageName, builderApplicationInfo)
            displayInfoCache.appIcon(sbn.packageName, builderApplicationInfo)
            mapped.copy(appName = appName)
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied notification data access", error)
            null
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not extract notification data", error)
            null
        }
    }

    private sealed interface Event {
        data object LoadActive : Event
        data class Posted(val notification: StatusBarNotification) : Event
        data class Removed(val key: String) : Event
        data object Disconnected : Event
    }

    private companion object {
        const val TAG = "StandbyNotifications"
    }
}
