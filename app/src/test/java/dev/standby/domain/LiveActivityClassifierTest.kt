package dev.standby.domain

import dev.standby.domain.model.LiveActivityAction
import dev.standby.domain.model.LiveActivityKind
import dev.standby.domain.model.LiveTimer
import dev.standby.domain.model.NotificationSnapshot
import dev.standby.domain.model.NotificationVisibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class LiveActivityClassifierTest {

    @Test
    fun countdownTimer_isTimer() {
        val a = map(snapshot(showChronometer = true, chronometerCountDown = true, whenEpochMillis = 90_000))
        assertEquals(LiveActivityKind.Timer, a!!.kind)
        assertEquals(LiveTimer(90_000, true), a.timer)
    }

    @Test
    fun mapsNavigation_byCategoryOrPackage() {
        assertEquals(LiveActivityKind.Navigation, map(snapshot(category = "navigation"))!!.kind)
        assertEquals(
            LiveActivityKind.Navigation,
            map(snapshot(packageName = "com.google.android.apps.maps", progressMax = 100, progress = 10))!!.kind,
        )
    }

    @Test
    fun deliveryProgress_isDelivery() {
        val a = map(snapshot(isPromotedOngoing = true, progress = 2, progressMax = 4))
        assertEquals(LiveActivityKind.Delivery, a!!.kind)
        assertEquals(0.5f, a.progress!!.fraction)
    }

    @Test
    fun promotedOngoingWithoutSignals_isOther() {
        assertEquals(LiveActivityKind.Other, map(snapshot(isPromotedOngoing = true))!!.kind)
    }

    @Test
    fun plainOngoing_isNotActivity() {
        assertNull(map(snapshot(title = "VPN activa")))
    }

    @Test
    fun notOngoing_isNotActivity() {
        assertNull(map(snapshot(isOngoing = false, showChronometer = true)))
    }

    @Test
    fun media_isNotActivity() {
        assertNull(map(snapshot(hasMediaSession = true, isPromotedOngoing = true, progress = 1, progressMax = 10)))
    }

    @Test
    fun ownPackage_andSecret_areIgnored() {
        assertNull(map(snapshot(packageName = OWN, showChronometer = true)))
        assertNull(map(snapshot(visibility = NotificationVisibility.Secret, showChronometer = true)))
    }

    @Test
    fun private_usesPublicVersion() {
        val a = map(
            snapshot(
                visibility = NotificationVisibility.Private,
                title = "Pedido de Ana",
                showChronometer = true,
                hasPublicVersion = true,
                publicTitle = "Pedido en camino",
            ),
        )
        assertEquals("Pedido en camino", a!!.title)
    }

    @Test
    fun privateWithoutPublic_hidesContent() {
        val a = map(
            snapshot(
                visibility = NotificationVisibility.Private,
                title = "x",
                text = "y",
                showChronometer = true,
            ),
        )
        assertNull(a!!.title)
        assertEquals(HIDDEN, a.text)
    }

    @Test
    fun actions_keepLabelsAndIndexes() {
        val a = map(snapshot(showChronometer = true, actionLabels = listOf("Pausar", " ", "Parar")))
        assertEquals(listOf(LiveActivityAction(0, "Pausar"), LiveActivityAction(2, "Parar")), a!!.actions)
    }

    @Test
    fun indeterminateProgress_hasNullFraction() {
        assertNull(map(snapshot(isPromotedOngoing = true, progressIndeterminate = true))!!.progress!!.fraction)
    }

    @Test
    fun countdown_neverNegative() {
        assertEquals(0L, liveTimerDisplayMillis(LiveTimer(1_000, true), 5_000))
    }

    @Test
    fun stopwatch_countsUp() {
        assertEquals(4_000L, liveTimerDisplayMillis(LiveTimer(1_000, false), 5_000))
    }

    @Test
    fun format_minutesAndHours() {
        assertEquals("4:05", formatLiveTimer(245_000))
        assertEquals("1:02:03", formatLiveTimer(3_723_000))
    }

    @Test
    fun fingerprint_changesWithProgress() {
        assertNotEquals(
            map(snapshot(isPromotedOngoing = true, progress = 1, progressMax = 4))!!.fingerprint,
            map(snapshot(isPromotedOngoing = true, progress = 2, progressMax = 4))!!.fingerprint,
        )
    }

    @Test
    fun chronometerWithoutPositiveBase_isIgnored() {
        assertNull(map(snapshot(showChronometer = true, whenEpochMillis = 0L)))
    }

    @Test
    fun groupSummary_isIgnored() {
        assertNull(map(snapshot(isGroupSummary = true, showChronometer = true)))
    }

    @Test
    fun backupProgressCategory_isNotActivity() {
        assertNull(map(snapshot(category = "progress", progress = 3, progressMax = 50, isPromotedOngoing = false)))
    }

    @Test
    fun downloadProgressWithoutCategory_isNotActivity() {
        assertNull(map(snapshot(category = null, progress = 10, progressMax = 100, isPromotedOngoing = false)))
    }

    @Test
    fun serviceWithChronometer_isNotActivity() {
        assertNull(map(snapshot(category = "service", showChronometer = true, isPromotedOngoing = false)))
    }

    @Test
    fun promotedWithExcludedCategory_isActivity() {
        val a = map(snapshot(category = "progress", isPromotedOngoing = true, progress = 1, progressMax = 4))
        assertEquals(LiveActivityKind.Delivery, a!!.kind)
        assertEquals(0.25f, a.progress!!.fraction)
    }

    @Test
    fun mapsWithoutProgress_isNavigation() {
        val a = map(snapshot(packageName = "com.google.android.apps.maps", category = null))
        assertEquals(LiveActivityKind.Navigation, a!!.kind)
    }

    private fun map(snapshot: NotificationSnapshot) =
        LiveActivityClassifier.map(
            snapshot = snapshot,
            appName = APP_NAME,
            ownPackageName = OWN,
            hiddenContent = HIDDEN,
        )

    private fun snapshot(
        key: String = "activity-key",
        packageName: String = "com.example.clock",
        isOngoing: Boolean = true,
        isGroupSummary: Boolean = false,
        isForegroundService: Boolean = false,
        hasMediaSession: Boolean = false,
        visibility: NotificationVisibility = NotificationVisibility.Public,
        title: String? = null,
        text: String? = null,
        bigText: String? = null,
        hasPublicVersion: Boolean = false,
        publicTitle: String? = null,
        publicText: String? = null,
        publicBigText: String? = null,
        postTime: Instant = Instant.ofEpochSecond(100),
        category: String? = null,
        showChronometer: Boolean = false,
        chronometerCountDown: Boolean = false,
        whenEpochMillis: Long = 10_000L,
        progress: Int = 0,
        progressMax: Int = 0,
        progressIndeterminate: Boolean = false,
        isPromotedOngoing: Boolean = false,
        shortCriticalText: String? = null,
        actionLabels: List<String> = emptyList(),
    ) = NotificationSnapshot(
        key = key,
        packageName = packageName,
        isOngoing = isOngoing,
        isGroupSummary = isGroupSummary,
        isForegroundService = isForegroundService,
        hasMediaSession = hasMediaSession,
        visibility = visibility,
        title = title,
        text = text,
        bigText = bigText,
        hasPublicVersion = hasPublicVersion,
        publicTitle = publicTitle,
        publicText = publicText,
        publicBigText = publicBigText,
        postTime = postTime,
        category = category,
        showChronometer = showChronometer,
        chronometerCountDown = chronometerCountDown,
        whenEpochMillis = whenEpochMillis,
        progress = progress,
        progressMax = progressMax,
        progressIndeterminate = progressIndeterminate,
        isPromotedOngoing = isPromotedOngoing,
        shortCriticalText = shortCriticalText,
        actionLabels = actionLabels,
    )

    private companion object {
        const val OWN = "dev.standby"
        const val APP_NAME = "Reloj"
        const val HIDDEN = "Contenido oculto"
    }
}
