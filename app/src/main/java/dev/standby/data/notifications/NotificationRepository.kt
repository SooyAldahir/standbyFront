package dev.standby.data.notifications

import dev.standby.domain.model.StandbyNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory only store for the currently active notifications and locally hidden keys. */
class NotificationRepository {

    private val lock = Any()
    private val entries = LinkedHashMap<String, StandbyNotification>()
    private val hidden = LinkedHashSet<String>()
    private val mutableNotifications = MutableStateFlow<List<StandbyNotification>>(emptyList())
    private val mutableHiddenKeys = MutableStateFlow<Set<String>>(emptySet())
    private val mutableEnabled = MutableStateFlow(false)

    val notifications: StateFlow<List<StandbyNotification>> = mutableNotifications.asStateFlow()
    val hiddenKeys: StateFlow<Set<String>> = mutableHiddenKeys.asStateFlow()
    val enabled: StateFlow<Boolean> = mutableEnabled.asStateFlow()

    fun setEnabled(enabled: Boolean) = synchronized(lock) {
        if (mutableEnabled.value == enabled) return@synchronized
        mutableEnabled.value = enabled
        if (!enabled) {
            entries.clear()
            hidden.clear()
            publish()
        }
    }

    fun upsert(notification: StandbyNotification) = synchronized(lock) {
        if (!mutableEnabled.value) return@synchronized
        entries[notification.key] = notification
        trimToLimit()
        publish()
    }

    /** Replaces the active snapshot after the listener connects. */
    fun replaceAll(notifications: List<StandbyNotification>) = synchronized(lock) {
        if (!mutableEnabled.value) return@synchronized
        val replacement = LinkedHashMap<String, StandbyNotification>()
        notifications.forEach { replacement[it.key] = it }
        entries.clear()
        entries.putAll(replacement)
        trimToLimit()
        hidden.retainAll(entries.keys)
        publish()
    }

    fun remove(key: String) = synchronized(lock) {
        if (!mutableEnabled.value) return@synchronized
        entries.remove(key)
        hidden.remove(key)
        publish()
    }

    fun hide(key: String) = synchronized(lock) {
        if (!mutableEnabled.value || key !in entries) return@synchronized
        hidden.add(key)
        publishHidden()
    }

    fun clear() = synchronized(lock) {
        entries.clear()
        hidden.clear()
        publish()
    }

    private fun trimToLimit() {
        val newestFirst = entries.values.sortedByDescending(StandbyNotification::postedAt).take(MAX_NOTIFICATIONS)
        entries.clear()
        newestFirst.forEach { entries[it.key] = it }
        hidden.retainAll(entries.keys)
    }

    private fun publish() {
        mutableNotifications.value = entries.values.sortedByDescending(StandbyNotification::postedAt)
        publishHidden()
    }

    private fun publishHidden() {
        mutableHiddenKeys.value = hidden.toSet()
    }

    private companion object {
        const val MAX_NOTIFICATIONS = 20
    }
}
