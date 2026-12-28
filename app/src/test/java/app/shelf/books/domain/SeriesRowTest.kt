package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesRowTest {
    private val shelf = 350f

    private fun series(owned: List<Int>, out: Int, language: String = "", why: String = "", title: String = "Akira") =
        Book(title = title, isSeries = true, volumesOut = out, language = language, why = why, volumes = owned.map { Volume(it, true) })

    private fun layOut(vararg books: Book, available: Float = shelf) =
        SeriesRow.layOut(SeriesShelf("key", books.toList()), available)

    private fun SeriesRow.width() =
        runs.sumOf { widthOf(it).toDouble() }.toFloat() + SeriesRow.LANGUAGE_GAP * (runs.size - 1)

    @Test
    fun `shows volumes up to the highest I own, plus the next`() {
        assertEquals(4, series(listOf(1, 2, 3), out = 22).shownVolumes)
        assertEquals(10, series(listOf(1, 2, 3, 4, 5, 7, 8, 9), out = 14).shownVolumes)
        assertEquals("complete", 5, series(listOf(1, 2, 3, 4, 5), out = 5).shownVolumes)
        assertEquals("none yet", 1, series(emptyList(), out = 8).shownVolumes)
        assertEquals("nothing known", 1, series(emptyList(), out = 0).shownVolumes)
        val listed = Book(title = "a", isSeries = true, volumesOut = 9, volumes = listOf(Volume(1, true), Volume(8, false)))
        assertEquals("a volume I only know of does not count", 2, listed.shownVolumes)
    }

    @Test
    fun `volumes are 20 to 30 dp wide, and a row that fits stays inside`() {
        for (count in 1..60) for (available in 200..900 step 9) {
            val row = layOut(series((1..count).toList(), out = count), available = available.toFloat())
            assertTrue(row.volumeWidth in 20f..30f)
            if (row.scrolls) assertTrue(row.width() > available) else assertTrue(row.width() <= available + 0.01f)
        }
    }

    @Test
    fun `three digits get a wider spine`() {
        val row = layOut(series((1..110).toList(), out = 110))
        assertTrue(row.scrolls)
        assertEquals(26f, row.volumeWidth, 0f)
    }

    @Test
    fun `two languages share the row and get a label`() {
        val row = layOut(
            series((1..9).filter { it != 6 }, out = 14, language = "English"),
            series(listOf(1, 2, 3), out = 14, language = "Japanese"),
        )
        assertEquals(listOf(10, 4), row.runs.map { it.shown })
        assertTrue(row.runs.all { it.hasLabel })
        assertFalse(row.scrolls)
        assertFalse(layOut(series(listOf(1), out = 1, language = "English")).runs.single().hasLabel)
    }

    @Test
    fun `the reason shows only when there is room`() {
        assertEquals("A fair", layOut(series(listOf(1, 2, 3), out = 22, why = "A fair")).note)
        assertNull(layOut(series((1..12).toList(), out = 22, why = "A fair")).note)
        assertNull(layOut(series(listOf(1), out = 22)).note)
        val second = layOut(series(listOf(1), 2, "English"), series(listOf(1), 2, "Japanese", why = "The spines"))
        assertEquals("the reason may be on the other language", "The spines", second.note)
    }

    @Test
    fun `languages of one title are one series and one title`() {
        val sub = arrangeShelves(
            listOf(
                series(listOf(1), 2, "Japanese"),
                series(listOf(1), 2, "English", title = "AKIRA"),
                series(listOf(1), 2, title = "Berserk"),
                Book(title = "Akira"),
            ),
        ).single().subs.single()
        assertEquals(listOf(listOf("English", "Japanese"), listOf("")), sub.series.map { s -> s.languages.map { it.language } })
        assertEquals("the single book with the same name stands by itself", 1, sub.singles.size)
        assertEquals(3, sub.count)
    }

    @Test
    fun `languages have short names`() {
        assertEquals("EN", languageCode("English"))
        assertEquals("JA", languageCode(" japanese "))
        assertEquals("DE", languageCode("German"))
        assertEquals("HI", languageCode("Hindi"))
        assertEquals("日本", languageCode("日本語"))
        assertEquals("", languageCode(""))
    }
}
