package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumesTest {
    @Test
    fun `reads ranges and single numbers`() {
        assertEquals(listOf(1, 2, 3, 4, 5, 7), Volumes.parse("1-5, 7"))
        assertEquals(listOf(1, 2, 3, 4, 5, 7), Volumes.parse("1–5 7"))
        assertEquals(listOf(1, 2, 3), Volumes.parse(" 1 - 3 "))
        assertEquals(listOf(1, 2, 3), Volumes.parse("3,1,2,2-3"))
    }

    @Test
    fun `empty means none yet`() {
        assertEquals(emptyList<Int>(), Volumes.parse(""))
        assertEquals(emptyList<Int>(), Volumes.parse("   "))
    }

    @Test
    fun `mistakes are refused`() {
        for (text in listOf("5-1", "0", "0-3", "x", "1-", "-3", "1-2-3", "1.5", "1000", "1, x")) {
            assertNull(text, Volumes.parse(text))
        }
    }

    @Test
    fun `writes numbers the short way`() {
        assertEquals("1–5, 7", Volumes.format(listOf(7, 1, 2, 3, 4, 5)))
        assertEquals("6", Volumes.format(listOf(6)))
        assertEquals("", Volumes.format(emptyList()))
    }

    @Test
    fun `gaps are the missing ones below the highest I own`() {
        assertEquals(listOf(6), Volumes.gaps(listOf(1, 2, 3, 4, 5, 7, 8, 9)))
        assertEquals(listOf(1, 2), Volumes.gaps(listOf(3)))
        assertEquals(emptyList<Int>(), Volumes.gaps(listOf(1, 2, 3)))
        assertEquals(emptyList<Int>(), Volumes.gaps(emptyList()))
    }

    @Test
    fun `the next volume fills a gap first`() {
        assertEquals(6, Volumes.next(listOf(1, 2, 3, 4, 5, 7), out = 14))
        assertEquals(4, Volumes.next(listOf(1, 2, 3), out = 22))
        assertEquals(1, Volumes.next(emptyList(), out = 3))
        assertNull(Volumes.next(listOf(1, 2, 3), out = 3))
        assertNull(Volumes.next(emptyList(), out = 0))
    }

    @Test
    fun `a series is owned once I have a volume`() {
        val series = Book(title = "Akira", isSeries = true, volumesOut = 6)
        assertFalse(series.isOwned)
        assertFalse(series.copy(volumes = listOf(Volume(1, owned = false))).isOwned)
        assertTrue(series.copy(volumes = listOf(Volume(2, owned = true))).isOwned)
    }
}
