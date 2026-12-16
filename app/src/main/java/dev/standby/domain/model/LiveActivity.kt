package dev.standby.domain.model

import java.time.Instant

enum class LiveActivityKind { Timer, Navigation, Delivery, Other }

data class LiveTimer(
    val baseEpochMillis: Long,
    val countDown: Boolean,
)

data class LiveProgress(
    val current: Int,
    val max: Int,
    val indeterminate: Boolean,
) {
    val fraction: Float?
        get() = if (indeterminate || max <= 0) {
            null
        } else {
            (current.toFloat() / max.toFloat()).coerceIn(0f, 1f)
        }
}

data class LiveActivityAction(
    val index: Int,
    val label: String,
)

/** In-memory representation of an ongoing live activity derived from a notification. */
data class LiveActivity(
    val key: String,
    val packageName: String,
    val appName: String,
    val kind: LiveActivityKind,
    val title: String?,
    val text: String?,
    val shortCriticalText: String?,
    val timer: LiveTimer?,
    val progress: LiveProgress?,
    val actions: List<LiveActivityAction>,
    val postedAt: Instant,
) {
    val fingerprint: String
        get() = buildString {
            append(title ?: NULL_TOKEN)
            append(SEPARATOR)
            append(text ?: NULL_TOKEN)
            append(SEPARATOR)
            append(progress?.let { "${it.current}/${it.max}/${it.indeterminate}" } ?: NULL_TOKEN)
            append(SEPARATOR)
            append(timer?.let { "${it.baseEpochMillis}/${it.countDown}" } ?: NULL_TOKEN)
        }

    private companion object {
        const val SEPARATOR = "\u001F"
        const val NULL_TOKEN = "\u0000"
    }
}
