package dev.standby.data.notifications

import dev.standby.domain.model.LiveActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory only store for active live activities and locally hidden fingerprints. */
class LiveActivityRepository {

    private val lock = Any()
    private val entries = LinkedHashMap<String, LiveActivity>()
    private val hiddenFingerprints = LinkedHashMap<String, String>()
    private val mutableActivities = MutableStateFlow<List<LiveActivity>>(emptyList())
    private val mutableEnabled = MutableStateFlow(false)

    val activities: StateFlow<List<LiveActivity>> = mutableActivities.asStateFlow()
    val enabled: StateFlow<Boolean> = mutableEnabled.asStateFlow()

    fun setEnabled(enabled: Boolean) = synchronized(lock) {
        if (mutableEnabled.value == enabled) return@synchronized
        mutableEnabled.value = enabled
        if (!enabled) {
            entries.clear()
            hiddenFingerprints.clear()
            publish()
        }
    }

    fun upsert(activity: LiveActivity) = synchronized(lock) {
        if (!mutableEnabled.value) return@synchronized
        entries[activity.key] = activity
        val hiddenFingerprint = hiddenFingerprints[activity.key]
        if (hiddenFingerprint != null && hiddenFingerprint != activity.fingerprint) {
            hiddenFingerprints.remove(activity.key)
        }
        trimToLimit()
        publish()
    }

    /** Replaces the active snapshot after the listener connects or resynchronizes. */
    fun replaceAll(activities: List<LiveActivity>) = synchronized(lock) {
        if (!mutableEnabled.value) return@synchronized
        val replacement = LinkedHashMap<String, LiveActivity>()
        activities.forEach { replacement[it.key] = it }
        entries.clear()
        entries.putAll(replacement)
        trimToLimit()
        hiddenFingerprints.entries.removeAll { (key, fingerprint) ->
            entries[key]?.fingerprint != fingerprint
        }
        publish()
    }

    fun remove(key: String) = synchronized(lock) {
        if (!mutableEnabled.value) return@synchronized
        entries.remove(key)
        hiddenFingerprints.remove(key)
        publish()
    }

    fun hide(key: String) = synchronized(lock) {
        if (!mutableEnabled.value) return@synchronized
        val current = entries[key] ?: return@synchronized
        hiddenFingerprints[key] = current.fingerprint
        publish()
    }

    fun clear() = synchronized(lock) {
        entries.clear()
        hiddenFingerprints.clear()
        publish()
    }

    private fun trimToLimit() {
        val newestFirst = entries.values
            .sortedByDescending(LiveActivity::postedAt)
            .take(MAX_ACTIVITIES)
        entries.clear()
        newestFirst.forEach { entries[it.key] = it }
        hiddenFingerprints.keys.retainAll(entries.keys)
    }

    private fun publish() {
        mutableActivities.value = entries.values
            .asSequence()
            .filter { entry -> hiddenFingerprints[entry.key] != entry.fingerprint }
            .sortedByDescending(LiveActivity::postedAt)
            .take(MAX_ACTIVITIES)
            .toList()
    }

    private companion object {
        const val MAX_ACTIVITIES = 5
    }
}
