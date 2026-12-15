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

        val rawTitle = clean(snapshot.title, TITLE_LIMIT)
        val rawText = clean(snapshot.text, BODY_LIMIT) ?: clean(snapshot.bigText, BODY_LIMIT)
        val publicTitle = clean(snapshot.publicTitle, TITLE_LIMIT)
        val publicText = clean(snapshot.publicText, BODY_LIMIT) ?: clean(snapshot.publicBigText, BODY_LIMIT)

        val (title, text) = when (snapshot.visibility) {
            NotificationVisibility.Public -> rawTitle to rawText
            NotificationVisibility.Private -> {
                when {
                    snapshot.hasPublicVersion && (publicTitle != null || publicText != null) ->
                        publicTitle to publicText
                    rawTitle != null || rawText != null -> null to hiddenContent
                    else -> return null
                }
            }
            NotificationVisibility.Secret -> return null
        }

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

    private fun clean(value: String?, limit: Int): String? =
        value?.trim()?.takeIf(String::isNotEmpty)?.take(limit)

    private const val TITLE_LIMIT = 120
    private const val BODY_LIMIT = 240
}
