package dev.standby.platform.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import dev.standby.R
import dev.standby.StandbyApp
import dev.standby.data.notifications.LiveActivityRepository
import dev.standby.data.notifications.NotificationRepository
import dev.standby.domain.LiveActivityClassifier
import dev.standby.domain.NotificationMapper
import dev.standby.domain.model.LiveActivity
import dev.standby.domain.model.NotificationSnapshot
import dev.standby.domain.model.StandbyNotification
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** System-bound listener. All notification extraction and icon work runs off the main thread. */
class StandbyNotificationListener : NotificationListenerService() {

    private val events = Channel<Event>(Channel.UNLIMITED)
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(serviceJob + Dispatchers.IO)
    private lateinit var repository: NotificationRepository
    private lateinit var liveActivityRepository: LiveActivityRepository
    private lateinit var liveActivityActionInvoker: LiveActivityActionInvoker
    private lateinit var accessState: NotificationAccessState
    private lateinit var displayInfoCache: NotificationDisplayInfoCache
    private val extractor = NotificationSnapshotExtractor()
    @Volatile
    private var listenerConnected = false

    override fun onCreate() {
        super.onCreate()
        val container = (application as StandbyApp).container
        repository = container.notificationRepository
        liveActivityRepository = container.liveActivityRepository
        liveActivityActionInvoker = container.liveActivityActionInvoker
        accessState = container.notificationAccessState
        displayInfoCache = container.notificationDisplayInfoCache

        serviceScope.launch {
            for (event in events) {
                when (event) {
                    Event.LoadActive -> loadActiveNotifications()
                    is Event.Posted -> processPosted(event.notification)
                    is Event.Removed -> {
                        repository.remove(event.key)
                        liveActivityRepository.remove(event.key)
                        liveActivityActionInvoker.unregister(event.key)
                    }
                    Event.Disconnected -> {
                        repository.clear()
                        liveActivityRepository.clear()
                        liveActivityActionInvoker.clear()
                    }
                    Event.ClearLiveActivityActions -> liveActivityActionInvoker.clear()
                }
            }
        }
        serviceScope.launch {
            repository.enabled.collect { enabled ->
                if (enabled) enqueue(Event.LoadActive)
            }
        }
        serviceScope.launch {
            liveActivityRepository.enabled.collect { enabled ->
                if (enabled) {
                    enqueue(Event.LoadActive)
                } else {
                    enqueue(Event.ClearLiveActivityActions)
                }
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
        if (!isAnyConsumerEnabled()) return
        enqueue(Event.Posted(sbn))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (!isAnyConsumerEnabled()) return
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

    private fun isAnyConsumerEnabled(): Boolean =
        repository.enabled.value || liveActivityRepository.enabled.value

    private fun enqueue(event: Event) {
        if (events.trySend(event).isFailure) {
            Log.w(TAG, "Could not queue notification listener update")
        }
    }

    private suspend fun loadActiveNotifications() {
        val notificationsEnabled = repository.enabled.value
        val liveActivitiesEnabled = liveActivityRepository.enabled.value
        if (!listenerConnected || (!notificationsEnabled && !liveActivitiesEnabled)) return
        val active = try {
            activeNotifications?.toList().orEmpty()
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied access to active notifications", error)
            repository.clear()
            liveActivityRepository.clear()
            liveActivityActionInvoker.clear()
            return
        } catch (error: RuntimeException) {
            Log.e(TAG, "Could not read active notifications", error)
            repository.clear()
            liveActivityRepository.clear()
            liveActivityActionInvoker.clear()
            return
        }

        val mappedNotifications = ArrayList<StandbyNotification>()
        val mappedActivities = ArrayList<LiveActivity>()
        if (liveActivitiesEnabled) {
            liveActivityActionInvoker.clear()
        }

        for (sbn in active) {
            val extracted = extractSnapshot(sbn) ?: continue
            var resolvedAppName: String? = null

            if (notificationsEnabled) {
                val mapped = NotificationMapper.map(
                    snapshot = extracted,
                    appName = sbn.packageName,
                    ownPackageName = packageName,
                    hiddenContent = getString(R.string.notification_hidden_content),
                )
                if (mapped != null) {
                    val appName = resolvedAppName ?: resolveDisplayInfo(sbn).also { resolvedAppName = it }
                    mappedNotifications.add(mapped.copy(appName = appName))
                }
            }

            if (liveActivitiesEnabled) {
                val mapped = LiveActivityClassifier.map(
                    snapshot = extracted,
                    appName = sbn.packageName,
                    ownPackageName = packageName,
                    hiddenContent = getString(R.string.notification_hidden_content),
                )
                if (mapped != null) {
                    val appName = resolvedAppName ?: resolveDisplayInfo(sbn).also { resolvedAppName = it }
                    liveActivityActionInvoker.register(sbn.key, sbn.notification.actions)
                    mappedActivities.add(mapped.copy(appName = appName))
                }
            }
        }

        if (notificationsEnabled) {
            repository.replaceAll(mappedNotifications)
        }
        if (liveActivitiesEnabled) {
            liveActivityRepository.replaceAll(mappedActivities)
        }
    }

    private suspend fun processPosted(sbn: StatusBarNotification) {
        val notificationsEnabled = repository.enabled.value
        val liveActivitiesEnabled = liveActivityRepository.enabled.value
        if (!notificationsEnabled && !liveActivitiesEnabled) return

        val extracted = extractSnapshot(sbn)
        if (extracted == null) {
            if (notificationsEnabled) repository.remove(sbn.key)
            if (liveActivitiesEnabled) {
                liveActivityRepository.remove(sbn.key)
                liveActivityActionInvoker.unregister(sbn.key)
            }
            return
        }

        var resolvedAppName: String? = null

        if (notificationsEnabled) {
            val mapped = NotificationMapper.map(
                snapshot = extracted,
                appName = sbn.packageName,
                ownPackageName = packageName,
                hiddenContent = getString(R.string.notification_hidden_content),
            )
            if (mapped == null) {
                repository.remove(sbn.key)
            } else {
                val appName = resolvedAppName ?: resolveDisplayInfo(sbn).also { resolvedAppName = it }
                repository.upsert(mapped.copy(appName = appName))
            }
        }

        if (liveActivitiesEnabled) {
            val mapped = LiveActivityClassifier.map(
                snapshot = extracted,
                appName = sbn.packageName,
                ownPackageName = packageName,
                hiddenContent = getString(R.string.notification_hidden_content),
            )
            if (mapped == null) {
                liveActivityRepository.remove(sbn.key)
                liveActivityActionInvoker.unregister(sbn.key)
            } else {
                val appName = resolvedAppName ?: resolveDisplayInfo(sbn).also { resolvedAppName = it }
                liveActivityActionInvoker.register(sbn.key, sbn.notification.actions)
                liveActivityRepository.upsert(mapped.copy(appName = appName))
            }
        }
    }

    private suspend fun extractSnapshot(sbn: StatusBarNotification): NotificationSnapshot? = try {
        extractor.snapshot(applicationContext, sbn)
    } catch (error: CancellationException) {
        throw error
    } catch (error: SecurityException) {
        Log.w(TAG, "Android denied notification data access", error)
        null
    } catch (error: RuntimeException) {
        Log.w(TAG, "Could not extract notification data", error)
        null
    }

    private fun resolveDisplayInfo(sbn: StatusBarNotification): String = try {
        val builderApplicationInfo = extractor.builderApplicationInfo(sbn.notification)
        val appName = displayInfoCache.appName(sbn.packageName, builderApplicationInfo)
        displayInfoCache.appIcon(sbn.packageName, builderApplicationInfo)
        appName
    } catch (error: SecurityException) {
        Log.w(TAG, "Android denied notification display info access", error)
        sbn.packageName
    } catch (error: RuntimeException) {
        Log.w(TAG, "Could not resolve notification display info", error)
        sbn.packageName
    }

    private sealed interface Event {
        data object LoadActive : Event
        data class Posted(val notification: StatusBarNotification) : Event
        data class Removed(val key: String) : Event
        data object Disconnected : Event
        data object ClearLiveActivityActions : Event
    }

    private companion object {
        const val TAG = "StandbyNotifications"
    }
}
