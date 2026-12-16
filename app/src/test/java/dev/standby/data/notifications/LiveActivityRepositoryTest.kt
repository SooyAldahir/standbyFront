package dev.standby.data.notifications

import dev.standby.domain.model.LiveActivity
import dev.standby.domain.model.LiveActivityKind
import dev.standby.domain.model.LiveProgress
import dev.standby.domain.model.LiveTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class LiveActivityRepositoryTest {

    @Test
    fun upsert_ordersNewestFirstAndCapsAtFive() {
        val repository = enabledRepository()
        (1..7).forEach { repository.upsert(activity("key-$it", second = it.toLong())) }

        val result = repository.activities.value
        assertEquals(5, result.size)
        assertEquals(listOf("key-7", "key-6", "key-5", "key-4", "key-3"), result.map(LiveActivity::key))
    }

    @Test
    fun remove_dropsActivity() {
        val repository = enabledRepository()
        repository.upsert(activity("key-1", second = 1))
        repository.upsert(activity("key-2", second = 2))

        repository.remove("key-1")

        assertEquals(listOf("key-2"), repository.activities.value.map(LiveActivity::key))
    }

    @Test
    fun hidden_reappearsOnlyWhenFingerprintChanges() {
        val repository = enabledRepository()
        val initial = activity("order-1", second = 10, text = "Preparando pedido")
        repository.upsert(initial)
        repository.hide("order-1")

        assertTrue(repository.activities.value.isEmpty())

        // Same fingerprint (even with newer postTime) stays hidden.
        repository.upsert(initial.copy(postedAt = Instant.ofEpochSecond(20)))
        assertTrue(repository.activities.value.isEmpty())

        // Different text changes fingerprint and makes it reappear.
        val updated = initial.copy(text = "En camino", postedAt = Instant.ofEpochSecond(30))
        repository.upsert(updated)
        assertEquals(listOf(updated), repository.activities.value)
    }

    @Test
    fun disable_clearsEverything() {
        val repository = enabledRepository()
        repository.upsert(activity("key-1", second = 1))
        repository.upsert(activity("key-2", second = 2))
        repository.hide("key-1")

        repository.setEnabled(false)
        repository.upsert(activity("key-3", second = 3))
        repository.replaceAll(listOf(activity("key-4", second = 4)))

        assertFalse(repository.enabled.value)
        assertTrue(repository.activities.value.isEmpty())

        // Re-enabling starts fresh, including cleared hidden fingerprints.
        repository.setEnabled(true)
        val fresh = activity("key-1", second = 5)
        repository.upsert(fresh)
        assertEquals(listOf(fresh), repository.activities.value)
    }

    @Test
    fun replaceAll_retainsHiddenOnlyWhenFingerprintUnchanged() {
        val repository = enabledRepository()
        val first = activity("k1", second = 1, text = "Paso 1")
        val second = activity("k2", second = 2, text = "Paso 1")
        repository.upsert(first)
        repository.upsert(second)
        repository.hide("k1")
        repository.hide("k2")

        repository.replaceAll(
            listOf(
                first,
                second.copy(text = "Paso 2"),
            ),
        )

        assertEquals(listOf("k2"), repository.activities.value.map(LiveActivity::key))
    }

    private fun enabledRepository(): LiveActivityRepository = LiveActivityRepository().also {
        it.setEnabled(true)
    }

    private fun activity(
        key: String,
        second: Long,
        title: String? = "Temporizador",
        text: String? = "En curso",
        timer: LiveTimer? = LiveTimer(baseEpochMillis = 60_000L, countDown = true),
        progress: LiveProgress? = null,
    ) = LiveActivity(
        key = key,
        packageName = "com.example.clock",
        appName = "Reloj",
        kind = LiveActivityKind.Timer,
        title = title,
        text = text,
        shortCriticalText = null,
        timer = timer,
        progress = progress,
        actions = emptyList(),
        postedAt = Instant.ofEpochSecond(second),
    )
}
