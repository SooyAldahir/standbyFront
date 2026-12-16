package dev.standby.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostedWidgetsTest {

    @Test
    fun parse_ignoresInvalidAndDuplicates() {
        assertEquals(emptyList<Int>(), parseHostedIds(null))
        assertEquals(emptyList<Int>(), parseHostedIds(""))
        assertEquals(emptyList<Int>(), parseHostedIds("   "))
        assertEquals(listOf(3, 7), parseHostedIds("3, x,0,-2,3,7"))
        assertEquals(listOf(12, 4, 9), parseHostedIds(" 12 , , 4 , -1 , 9 , 4 , abc "))
    }

    @Test
    fun serialize_roundTrips() {
        assertEquals("", serializeHostedIds(emptyList()))
        val original = listOf(10, 4, 25)
        val serialized = serializeHostedIds(original)
        assertEquals("10,4,25", serialized)
        assertEquals(original, parseHostedIds(serialized))
        assertEquals("10,4", serializeHostedIds(listOf(10, 0, -3, 10, 4)))
    }

    @Test
    fun canAddHostedWidget_respectsLimit() {
        assertEquals(4, MAX_HOSTED_WIDGETS)
        assertTrue(canAddHostedWidget(emptyList(), emptyList()))
        assertTrue(canAddHostedWidget(listOf(1, 2), listOf(3)))
        assertFalse(canAddHostedWidget(listOf(1, 2), listOf(3, 4)))
        assertFalse(canAddHostedWidget(listOf(1, 2, 3), listOf(4, 5)))
    }

    @Test
    fun pruneHostedIds_dropsMissingProviders() {
        val ids = listOf(10, 20, 30, 20, 40)
        val existing = setOf(20, 40, 99)
        assertEquals(listOf(20, 40), pruneHostedIds(ids, existing))
        assertEquals(emptyList<Int>(), pruneHostedIds(ids, emptySet()))
    }

    @Test
    fun moveUpDown_swapsAndClamps() {
        val initial = listOf(10, 20, 30)

        assertEquals(listOf(20, 10, 30), moveHostedUp(initial, 20))
        assertEquals(initial, moveHostedUp(initial, 10))
        assertEquals(initial, moveHostedUp(initial, 99))

        assertEquals(listOf(10, 30, 20), moveHostedDown(initial, 20))
        assertEquals(initial, moveHostedDown(initial, 30))
        assertEquals(initial, moveHostedDown(initial, 99))
    }

    @Test
    fun isSamsungProvider_matchesPrefixes() {
        assertTrue(isSamsungProvider("com.sec.android.app.clockpackage"))
        assertTrue(isSamsungProvider("com.samsung.android.weather"))
        assertFalse(isSamsungProvider("com.google.android.apps.maps"))
        assertFalse(isSamsungProvider("com.samsung"))
        assertFalse(isSamsungProvider("com.sec"))
        assertFalse(isSamsungProvider("org.com.samsung.fake"))
    }

    @Test
    fun samsungFirst_ordersGroupsThenLabel() {
        data class Item(val pkg: String, val label: String)

        val items = listOf(
            Item("com.google.android.keep", "Notas"),
            Item("com.samsung.android.weather", "tiempo"),
            Item("com.spotify.music", "Audio"),
            Item("com.sec.android.app.clockpackage", "Alarma"),
            Item("com.samsung.android.calendar", "Calendario"),
        )

        val ordered = samsungFirst(items, packageOf = { it.pkg }, labelOf = { it.label })

        assertEquals(
            listOf(
                Item("com.sec.android.app.clockpackage", "Alarma"),
                Item("com.samsung.android.calendar", "Calendario"),
                Item("com.samsung.android.weather", "tiempo"),
                Item("com.spotify.music", "Audio"),
                Item("com.google.android.keep", "Notas"),
            ),
            ordered,
        )
    }
}
