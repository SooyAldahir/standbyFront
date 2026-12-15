package dev.standby.data.notifications

import dev.standby.domain.model.StandbyNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class NotificationRepositoryTest {

    @Test
    fun `keeps notifications ordered newest first and caps list at twenty`() {
        val repository = enabledRepository()
        (1..25).forEach { repository.upsert(notification("key-$it", it.toLong())) }

        assertEquals(20, repository.notifications.value.size)
        assertEquals("key-25", repository.notifications.value.first().key)
        assertEquals("key-6", repository.notifications.value.last().key)
    }

    @Test
    fun `upsert replaces an existing key`() {
        val repository = enabledRepository()
        repository.upsert(notification("same-key", 1, title = "Old"))
        repository.upsert(notification("same-key", 2, title = "New"))

        assertEquals(1, repository.notifications.value.size)
        assertEquals("New", repository.notifications.value.single().title)
    }

    @Test
    fun `remove deletes the notification and its hidden key`() {
        val repository = enabledRepository()
        repository.upsert(notification("key-1", 1))
        repository.hide("key-1")

        repository.remove("key-1")

        assertTrue(repository.notifications.value.isEmpty())
        assertFalse("key-1" in repository.hiddenKeys.value)
    }

    @Test
    fun `hide records a local key without removing the notification`() {
        val repository = enabledRepository()
        repository.upsert(notification("key-1", 1))

        repository.hide("key-1")

        assertEquals(1, repository.notifications.value.size)
        assertTrue("key-1" in repository.hiddenKeys.value)
    }

    @Test
    fun `replace all retains only active keys and applies the maximum`() {
        val repository = enabledRepository()
        repository.upsert(notification("old", 0))
        repository.hide("old")

        repository.replaceAll((1..22).map { notification("key-$it", it.toLong()) })

        assertEquals(20, repository.notifications.value.size)
        assertTrue(repository.hiddenKeys.value.isEmpty())
        assertEquals("key-22", repository.notifications.value.first().key)
    }

    @Test
    fun `disabling clears notifications and hidden keys and ignores later events`() {
        val repository = enabledRepository()
        repository.upsert(notification("key-1", 1))
        repository.hide("key-1")

        repository.setEnabled(false)
        repository.upsert(notification("key-2", 2))
        repository.replaceAll(listOf(notification("key-3", 3)))

        assertTrue(repository.notifications.value.isEmpty())
        assertTrue(repository.hiddenKeys.value.isEmpty())
        assertFalse(repository.enabled.value)
    }

    @Test
    fun `remove and clear empty repository contents`() {
        val repository = enabledRepository()
        repository.upsert(notification("key-1", 1))
        repository.upsert(notification("key-2", 2))
        repository.remove("key-1")
        repository.clear()

        assertTrue(repository.notifications.value.isEmpty())
        assertTrue(repository.hiddenKeys.value.isEmpty())
    }

    private fun enabledRepository(): NotificationRepository = NotificationRepository().also {
        it.setEnabled(true)
    }

    private fun notification(key: String, second: Long, title: String = key) = StandbyNotification(
        key = key,
        packageName = "com.example.app",
        appName = "Example",
        title = title,
        text = "Body",
        postedAt = Instant.ofEpochSecond(second),
    )
}
