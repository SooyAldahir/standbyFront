package dev.standby.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PhotoSelectionTest {

    @Test
    fun parse_dedupesTrimsAndCaps() {
        val raw = (listOf(" a ", "", "b", "a") + (1..60).map { "u$it" }).joinToString("\n")
        val parsed = parsePhotoUris(raw)
        assertEquals(listOf("a", "b"), parsed.take(2))
        assertEquals(MAX_PHOTOS, parsed.size)
    }

    @Test
    fun parse_nullOrBlank_isEmpty() {
        assertTrue(parsePhotoUris(null).isEmpty())
        assertTrue(parsePhotoUris("\n \n").isEmpty())
    }

    @Test
    fun serialize_roundTrips() {
        val l = listOf("content://x/1", "content://x/2")
        assertEquals(l, parsePhotoUris(serializePhotoUris(l)))
    }

    @Test
    fun rotation_visitsEveryPhotoBeforeRepeating() {
        val uris = (1..10).map { "u$it" }
        val r = PhotoRotation(uris, Random(7))
        val seen = mutableSetOf(r.current!!)
        repeat(9) { seen += r.next()!! }
        assertEquals(uris.toSet(), seen)
    }

    @Test
    fun rotation_noImmediateRepeatAcrossReshuffle() {
        val r = PhotoRotation((1..3).map { "u$it" }, Random(1))
        var prev = r.current
        repeat(30) {
            val n = r.next()
            assertNotEquals(prev, n)
            prev = n
        }
    }

    @Test
    fun singlePhoto_nextReturnsSame() {
        val r = PhotoRotation(listOf("only"), Random(0))
        assertEquals("only", r.next())
        assertEquals("only", r.peekNext())
    }

    @Test
    fun remove_current_advances_andLastRemovalEmpties() {
        val r = PhotoRotation(listOf("a", "b"), Random(0))
        val first = r.current!!
        val after = r.remove(first)
        assertNotEquals(first, after)
        assertNull(r.remove(after!!))
        assertTrue(r.isEmpty)
    }

    @Test
    fun emptyList_isEmpty() {
        val r = PhotoRotation(emptyList(), Random(0))
        assertNull(r.current)
        assertNull(r.next())
        assertTrue(r.isEmpty)
    }

    @Test
    fun peekNext_matchesNextAcrossReshuffle() {
        val r = PhotoRotation((1..4).map { "u$it" }, Random(42))
        repeat(20) {
            val expected = r.peekNext()
            assertEquals(expected, r.next())
        }
    }

    @Test
    fun landscapeBox_coversWithoutUpscaling() {
        assertEquals(PhotoSize(2400, 1800), photoTargetSize(4000, 3000, 2400, 1080))
    }

    @Test
    fun smallPhoto_isNeverUpscaled() {
        assertEquals(PhotoSize(800, 600), photoTargetSize(800, 600, 2400, 1080))
    }

    @Test
    fun panorama_isBoundedByLongSide() {
        val s = photoTargetSize(12000, 3000, 2400, 1080)
        assertTrue(s.width <= 2560 && s.height >= 1)
    }

    @Test
    fun zeroDimensions_returnAtLeastOne() {
        val s = photoTargetSize(0, 0, 2400, 1080)
        assertTrue(s.width >= 1 && s.height >= 1)
    }
}
