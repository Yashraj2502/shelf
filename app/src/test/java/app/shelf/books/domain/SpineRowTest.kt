package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpineRowTest {
    /** The shelf on the 390 dp wide screen of the design. */
    private val shelf = 350f

    private fun books(count: Int, change: (Int, Book) -> Book = { _, book -> book }) =
        (1..count).map { change(it, Book(id = it.toLong(), title = "Book $it")) }

    private fun SpineRow.width(): Float {
        val spineWidths = spines.sumOf { it.width.toDouble() }.toFloat() + SpineRow.GAP * (spines.size - 1).coerceAtLeast(0)
        val face = if (faceOut == null) 0f else SpineRow.FACE_WIDTH + if (spines.isEmpty()) 0f else SpineRow.FACE_GAP
        return spineWidths + face + leanSpace
    }

    @Test
    fun `spines have the sizes from the spec and never change`() {
        for (id in 0L..500L) {
            val book = Book(id = id, title = "x".repeat((id % 60).toInt() + 1))
            assertTrue(book.naturalWidth in 39f..50f)
            assertTrue(book.spineHeight in 150f..190f)
            assertEquals(book.naturalWidth, book.copy(rating = 5, owned = true).naturalWidth, 0f)
        }
    }

    @Test
    fun `more pages make a thicker spine, within limits`() {
        fun width(pages: Int) = Book(title = "a", pageCount = pages).naturalWidth
        assertEquals(39f, width(20), 0f)
        assertTrue(width(300) < width(600))
        assertEquals(50f, width(3000), 0f)
    }

    @Test
    fun `a row that fits never runs over the edge, at any width`() {
        for (count in 1..20) for (available in 200..1200 step 7) {
            val row = SpineRow.layOut(books(count) { _, book -> book.copy(owned = true) }, available.toFloat())
            if (!row.scrolls) assertTrue("$count books on $available: ${row.width()}", row.width() <= available + 0.01f)
            assertEquals(count, row.spines.size + if (row.faceOut == null) 0 else 1)
        }
    }

    @Test
    fun `a row that is too wide scrolls, at natural widths`() {
        val row = SpineRow.layOut(books(12), shelf)
        assertTrue(row.scrolls)
        assertNull(row.faceOut)
        assertEquals(row.spines.map { it.book.naturalWidth }, row.spines.map { it.width })
    }

    @Test
    fun `spines widen by up to 1,4 times and keep their order`() {
        for (count in 1..8) for (available in 200..900 step 11) {
            val row = SpineRow.layOut(books(count), available.toFloat())
            row.spines.forEach { assertTrue(it.width / it.book.naturalWidth in 0.999f..1.401f) }
            assertEquals(row.spines.map { it.book.id }.sorted(), row.spines.map { it.book.id })
        }
    }

    @Test
    fun `a book turns face-out only when there is room`() {
        assertNotNull(SpineRow.layOut(books(3), shelf).faceOut)
        assertNull(SpineRow.layOut(books(7), shelf).faceOut)
        // A book alone on its shelf stands face-out.
        val alone = SpineRow.layOut(books(1), shelf)
        assertNotNull(alone.faceOut)
        assertTrue(alone.spines.isEmpty())
    }

    @Test
    fun `face-out prefers a reason, then an owned book, then the best rated`() {
        fun face(change: (Int, Book) -> Book) = SpineRow.layOut(books(4, change), shelf).faceOut!!.id
        assertEquals("nothing to choose by", 1L, face { _, book -> book })
        assertEquals("rating", 3L, face { i, book -> book.copy(rating = if (i == 3) 5 else 2) })
        assertEquals("owned", 2L, face { i, book -> book.copy(owned = i == 2, rating = if (i == 3) 5 else 0) })
        assertEquals("reason", 4L, face { i, book -> book.copy(owned = i == 2, why = if (i == 4) "A reel" else " ") })
    }

    @Test
    fun `the reason needs room beside the face-out book`() {
        val withReason = { i: Int, book: Book -> if (i == 1) book.copy(why = "A reel") else book }
        assertEquals("A reel", SpineRow.layOut(books(2, withReason), shelf).note)
        val tight = SpineRow.layOut(books(4, withReason), shelf)
        assertEquals(1L, tight.faceOut!!.id)
        assertNull(tight.note)
        assertNull("no reason, no note", SpineRow.layOut(books(2), shelf).note)
    }

    @Test
    fun `the last owned book leans into a small gap, by 8 degrees at most`() {
        var leaned = 0
        for (available in 200..900 step 5) {
            val row = SpineRow.layOut(books(4) { _, book -> book.copy(owned = true) }, available.toFloat())
            assertTrue(row.lean in 0f..8f)
            if (row.lean > 0f) leaned++
        }
        assertTrue(leaned > 0)
        // A dashed outline is not there yet, so it cannot lean.
        assertEquals(0f, SpineRow.layOut(books(3), shelf).lean, 0f)
    }

    @Test
    fun `an empty shelf is an empty row`() {
        assertEquals(SpineRow(emptyList()), SpineRow.layOut(emptyList(), shelf))
    }

    @Test
    fun `the surname stands at the foot`() {
        assertEquals("Austen", Book(title = "Emma", author = "Jane Austen").authorSurname)
        assertEquals("Plato", Book(title = "The Republic", author = " Plato ").authorSurname)
        assertEquals("村上春樹", Book(title = "x", author = "村上春樹").authorSurname)
        assertEquals("", Book(title = "x").authorSurname)
    }

    @Test
    fun `categories and sub-categories are arranged A to Z`() {
        fun book(title: String, category: String, sub: String = "") = Book(title = title, category = category, subCategory = sub)
        val shelves = arrangeShelves(
            listOf(
                book("Loose", ""),
                book("The Trial", "Novels", "Modernist"),
                book("Dubliners", "novels", "modernist"),
                book("Plain", "Novels"),
                book("Typed Other", "Novels", "other"),
                book("Emma", "Novels", "Classics"),
                book("Opticks", "Science"),
            ),
        )
        assertEquals(listOf("novels", "science", ""), shelves.map { it.key })
        assertEquals(listOf("Classics", "modernist", ""), shelves[0].subs.map { it.name })
        assertEquals(listOf("Dubliners", "The Trial"), shelves[0].subs[1].books.map { it.title })
        assertEquals(listOf("Plain", "Typed Other"), shelves[0].subs[2].books.map { it.title })
        assertNull("no sub-categories, no heading", shelves[1].subs.single().name)
        assertFalse(shelves.any { it.books.isEmpty() })
    }
}
