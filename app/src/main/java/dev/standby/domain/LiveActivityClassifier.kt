package dev.standby.domain

import dev.standby.domain.model.LiveActivity
import dev.standby.domain.model.LiveActivityAction
import dev.standby.domain.model.LiveActivityKind
import dev.standby.domain.model.LiveProgress
import dev.standby.domain.model.LiveTimer
import dev.standby.domain.model.NotificationSnapshot
import dev.standby.domain.model.NotificationVisibility
import kotlin.math.max

/** Classifies ongoing notifications into Standby live activities without Android dependencies. */
object LiveActivityClassifier {

    fun map(
        snapshot: NotificationSnapshot,
        appName: String,
        ownPackageName: String,
        hiddenContent: String,
    ): LiveActivity? {
        if (!snapshot.isOngoing ||
            snapshot.packageName == ownPackageName ||
            snapshot.hasMediaSession ||
            snapshot.isGroupSummary ||
            snapshot.visibility == NotificationVisibility.Secret
        ) {
            return null
        }

        val timer = if (snapshot.showChronometer && snapshot.whenEpochMillis > 0L) {
            LiveTimer(
                baseEpochMillis = snapshot.whenEpochMillis,
                countDown = snapshot.chronometerCountDown,
            )
        } else {
            null
        }

        val progress = if (snapshot.progressIndeterminate || snapshot.progressMax > 0) {
            LiveProgress(
                current = snapshot.progress,
                max = snapshot.progressMax,
                indeterminate = snapshot.progressIndeterminate,
            )
        } else {
            null
        }

        val isExcludedCategory = snapshot.category in EXCLUDED_CATEGORIES
        val hasActivityCategory = snapshot.category in ACTIVITY_CATEGORIES
        val isMaps = snapshot.packageName == MAPS_PACKAGE
        val isActivity = snapshot.isPromotedOngoing ||
            (!isExcludedCategory && (timer != null || hasActivityCategory || isMaps))
        if (!isActivity) {
            return null
        }

        val (title, text) = resolveNotificationContent(snapshot, hiddenContent)
        val shortCriticalText = if (snapshot.visibility == NotificationVisibility.Public) {
            cleanNotificationText(snapshot.shortCriticalText, SHORT_CRITICAL_TEXT_LIMIT)
        } else {
            null
        }

        val actions = snapshot.actionLabels.mapIndexedNotNull { index, label ->
            val cleaned = cleanNotificationText(label, ACTION_LABEL_LIMIT) ?: return@mapIndexedNotNull null
            LiveActivityAction(index = index, label = cleaned)
        }

        val kind = when {
            snapshot.category == CATEGORY_NAVIGATION || isMaps ->
                LiveActivityKind.Navigation
            timer != null || snapshot.category == CATEGORY_STOPWATCH ->
                LiveActivityKind.Timer
            snapshot.isPromotedOngoing && progress != null ->
                LiveActivityKind.Delivery
            else -> LiveActivityKind.Other
        }

        return LiveActivity(
            key = snapshot.key,
            packageName = snapshot.packageName,
            appName = appName,
            kind = kind,
            title = title,
            text = text,
            shortCriticalText = shortCriticalText,
            timer = timer,
            progress = progress,
            actions = actions,
            postedAt = snapshot.postTime,
        )
    }

    private const val MAPS_PACKAGE = "com.google.android.apps.maps"
    private const val CATEGORY_NAVIGATION = "navigation"
    private const val CATEGORY_STOPWATCH = "stopwatch"
    private val ACTIVITY_CATEGORIES = setOf(CATEGORY_NAVIGATION, CATEGORY_STOPWATCH)
    private val EXCLUDED_CATEGORIES = setOf(
        "progress",
        "service",
        "sys",
        "transport",
        "status",
        "err",
        "recommendation",
    )
    private const val SHORT_CRITICAL_TEXT_LIMIT = 60
    private const val ACTION_LABEL_LIMIT = 40
}

fun liveTimerDisplayMillis(timer: LiveTimer, nowMillis: Long): Long =
    if (timer.countDown) {
        max(0L, timer.baseEpochMillis - nowMillis)
    } else {
        max(0L, nowMillis - timer.baseEpochMillis)
    }

fun formatLiveTimer(millis: Long): String {
    val totalSeconds = max(0L, millis) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    val formattedSeconds = seconds.toString().padStart(2, '0')
    return if (hours > 0L) {
        val formattedMinutes = minutes.toString().padStart(2, '0')
        "$hours:$formattedMinutes:$formattedSeconds"
    } else {
        "$minutes:$formattedSeconds"
    }
}
