package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookDraftTest {
    @Test
    fun `a volume that is not out after all is taken away`() {
        val volumes = listOf(Volume(1, owned = true), Volume(2, owned = false), Volume(3, owned = false, isbn = "978"))
        val series = Book(id = 1, title = "Akira", isSeries = true, volumesOut = 3, volumes = volumes)
        val saved = BookDraft.of(series).copy(volumesOut = 2).applyTo(series)
        assertEquals(2, saved.volumesOut)
        assertEquals(volumes.take(2), saved.volumes)
    }

    private val emma = Book(
        id = 3, title = "Emma", author = "Jane Austen", category = "Novels", owned = true, why = "A friend",
        isbn = "978", coverPath = "a.jpg", pageCount = 300, createdAt = 5, updatedAt = 6,
    )
    private val series = Book(
        id = 4, title = "Akira", isSeries = true, volumesOut = 6,
        volumes = listOf(Volume(1, true, isbn = "111"), Volume(2, true), Volume(4, false, spinePath = "4.jpg")),
    )

    @Test
    fun `a fresh draft changes nothing`() {
        for (book in listOf(emma, series)) {
            assertFalse(BookDraft.of(book).changes(book))
            assertEquals(book, BookDraft.of(book).applyTo(book))
        }
    }

    @Test
    fun `outer spaces are not a change, other text is`() {
        val draft = BookDraft.of(emma)
        assertFalse(draft.copy(why = " A friend \n").changes(emma))
        assertTrue(draft.copy(why = "A friend!").changes(emma))
        assertTrue(draft.copy(rating = 1).changes(emma))
        assertTrue(draft.copy(why = "").changes(emma))
    }

    @Test
    fun `what the page does not show stays as it was`() {
        val changed = BookDraft.of(emma).copy(title = "Emma!", rating = 4).applyTo(emma)
        assertEquals(emma.copy(title = "Emma!", rating = 4), changed)
    }

    @Test
    fun `an unticked volume keeps its barcode and photo`() {
        val changed = BookDraft.of(series).copy(ownedVolumes = setOf(4, 5)).applyTo(series)
        assertEquals(
            listOf(Volume(1, false, isbn = "111"), Volume(4, true, spinePath = "4.jpg"), Volume(5, true)),
            changed.volumes,
        )
    }

    @Test
    fun `only web addresses are opened`() {
        assertEquals("https://www.instagram.com/reel/abc", webAddress(" https://www.instagram.com/reel/abc "))
        assertEquals("HTTP://a.b", webAddress("HTTP://a.b"))
        assertEquals("https://youtu.be/x", webAddress("youtu.be/x"))
        assertEquals("https://example.com:8080/a", webAddress("example.com:8080/a"))
        for (bad in listOf("", "  ", "hello", "two words.com", "javascript:alert(1)", "intent://x#Intent;end", "file:///sdcard/a", "content://a.b/c", "tel:123")) {
            assertNull(bad, webAddress(bad))
        }
    }

    @Test
    fun `my changes move onto a newer version of the book`() {
        val from = Book(id = 1, title = "A", why = "old", isSeries = true, volumesOut = 5, volumes = listOf(1, 2, 3).map { Volume(it, true) })
        val to = from.copy(title = "B", why = "new", volumesOut = 6, volumes = listOf(1, 3, 6).map { Volume(it, true) }).withLooks(Looks("c", 1, 2))
        val draft = BookDraft.of(from).copy(why = "mine", ownedVolumes = setOf(1, 2, 4))
        val moved = draft.onto(from, to)
        assertEquals(BookDraft.of(to).copy(why = "mine", ownedVolumes = setOf(1, 4, 6)), moved)
        assertEquals("nothing changed", BookDraft.of(to), BookDraft.of(from).onto(from, to))
    }
}
