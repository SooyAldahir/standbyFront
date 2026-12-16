package dev.standby.domain

import dev.standby.domain.model.NotificationSnapshot
import dev.standby.domain.model.NotificationVisibility
import dev.standby.domain.model.StandbyNotification

/** Applies product filtering and lock-screen privacy rules without Android dependencies. */
object NotificationMapper {

    fun map(
        snapshot: NotificationSnapshot,
        appName: String,
        ownPackageName: String,
        hiddenContent: String,
    ): StandbyNotification? {
        if (snapshot.packageName == ownPackageName ||
            snapshot.isOngoing ||
            snapshot.isGroupSummary ||
            snapshot.isForegroundService ||
            snapshot.hasMediaSession ||
            snapshot.visibility == NotificationVisibility.Secret
        ) {
            return null
        }

        val (title, text) = resolveNotificationContent(snapshot, hiddenContent)
        if (title == null && text == null) return null

        return StandbyNotification(
            key = snapshot.key,
            packageName = snapshot.packageName,
            appName = appName,
            title = title,
            text = text,
            postedAt = snapshot.postTime,
        )
    }
}

internal const val NOTIFICATION_TITLE_LIMIT = 120
internal const val NOTIFICATION_BODY_LIMIT = 240

internal fun cleanNotificationText(value: String?, limit: Int): String? =
    value?.trim()?.takeIf(String::isNotEmpty)?.take(limit)

internal fun resolveNotificationContent(
    snapshot: NotificationSnapshot,
    hiddenContent: String,
): Pair<String?, String?> {
    val rawTitle = cleanNotificationText(snapshot.title, NOTIFICATION_TITLE_LIMIT)
    val rawText = cleanNotificationText(snapshot.text, NOTIFICATION_BODY_LIMIT)
        ?: cleanNotificationText(snapshot.bigText, NOTIFICATION_BODY_LIMIT)
    val publicTitle = cleanNotificationText(snapshot.publicTitle, NOTIFICATION_TITLE_LIMIT)
    val publicText = cleanNotificationText(snapshot.publicText, NOTIFICATION_BODY_LIMIT)
        ?: cleanNotificationText(snapshot.publicBigText, NOTIFICATION_BODY_LIMIT)

    return when (snapshot.visibility) {
        NotificationVisibility.Public -> rawTitle to rawText
        NotificationVisibility.Private -> when {
            snapshot.hasPublicVersion && (publicTitle != null || publicText != null) ->
                publicTitle to publicText
            rawTitle != null || rawText != null -> null to hiddenContent
            else -> null to null
        }
        NotificationVisibility.Secret -> null to null
    }
}
