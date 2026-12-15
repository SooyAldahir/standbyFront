package dev.standby.domain

import dev.standby.domain.model.NotificationSnapshot
import dev.standby.domain.model.NotificationVisibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class NotificationMapperTest {

    @Test
    fun `discards notifications from this app`() {
        assertNull(
            NotificationMapper.map(
                snapshot(packageName = OWN_PACKAGE),
                "Standby",
                OWN_PACKAGE,
                HIDDEN_CONTENT,
            ),
        )
    }

    @Test
    fun `discards ongoing notifications`() {
        assertNull(NotificationMapper.map(snapshot(isOngoing = true), APP_NAME, OWN_PACKAGE, HIDDEN_CONTENT))
    }

    @Test
    fun `discards group summaries`() {
        assertNull(NotificationMapper.map(snapshot(isGroupSummary = true), APP_NAME, OWN_PACKAGE, HIDDEN_CONTENT))
    }

    @Test
    fun `discards foreground service notifications`() {
        assertNull(NotificationMapper.map(snapshot(isForegroundService = true), APP_NAME, OWN_PACKAGE, HIDDEN_CONTENT))
    }

    @Test
    fun `discards media notifications`() {
        assertNull(NotificationMapper.map(snapshot(hasMediaSession = true), APP_NAME, OWN_PACKAGE, HIDDEN_CONTENT))
    }

    @Test
    fun `discards secret notifications`() {
        assertNull(
            NotificationMapper.map(
                snapshot(visibility = NotificationVisibility.Secret),
                APP_NAME,
                OWN_PACKAGE,
                HIDDEN_CONTENT,
            ),
        )
    }

    @Test
    fun `uses only public version for private notifications`() {
        val notification = NotificationMapper.map(
            snapshot(
                visibility = NotificationVisibility.Private,
                title = "Private title",
                text = "Private body",
                hasPublicVersion = true,
                publicTitle = "Public title",
                publicText = "Public body",
            ),
            APP_NAME,
            OWN_PACKAGE,
            HIDDEN_CONTENT,
        )

        assertEquals("Public title", notification?.title)
        assertEquals("Public body", notification?.text)
    }

    @Test
    fun `hides private content when there is no public version`() {
        val notification = NotificationMapper.map(
            snapshot(visibility = NotificationVisibility.Private, title = "Private title", text = "Private body"),
            APP_NAME,
            OWN_PACKAGE,
            HIDDEN_CONTENT,
        )

        assertNull(notification?.title)
        assertEquals(HIDDEN_CONTENT, notification?.text)
    }

    @Test
    fun `uses big text when regular text is absent`() {
        val notification = NotificationMapper.map(
            snapshot(text = null, bigText = "Expanded body"),
            APP_NAME,
            OWN_PACKAGE,
            HIDDEN_CONTENT,
        )

        assertEquals("Expanded body", notification?.text)
    }

    @Test
    fun `discards notifications without title or body`() {
        assertNull(
            NotificationMapper.map(
                snapshot(title = "  ", text = "", bigText = null),
                APP_NAME,
                OWN_PACKAGE,
                HIDDEN_CONTENT,
            ),
        )
    }

    @Test
    fun `trims notification text and preserves posted time`() {
        val postedAt = Instant.ofEpochSecond(1_234)
        val notification = NotificationMapper.map(
            snapshot(title = "  Title  ", text = "  Body  ", postTime = postedAt),
            APP_NAME,
            OWN_PACKAGE,
            HIDDEN_CONTENT,
        )

        assertEquals("Title", notification?.title)
        assertEquals("Body", notification?.text)
        assertEquals(postedAt, notification?.postedAt)
    }

    private fun snapshot(
        packageName: String = "com.example.mail",
        isOngoing: Boolean = false,
        isGroupSummary: Boolean = false,
        isForegroundService: Boolean = false,
        hasMediaSession: Boolean = false,
        visibility: NotificationVisibility = NotificationVisibility.Public,
        title: String? = "Title",
        text: String? = "Body",
        bigText: String? = null,
        hasPublicVersion: Boolean = false,
        publicTitle: String? = null,
        publicText: String? = null,
        publicBigText: String? = null,
        postTime: Instant = Instant.ofEpochSecond(100),
    ) = NotificationSnapshot(
        key = "notification-key",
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
    )

    private companion object {
        const val OWN_PACKAGE = "dev.standby"
        const val APP_NAME = "Correo"
        const val HIDDEN_CONTENT = "Contenido oculto"
    }
}
