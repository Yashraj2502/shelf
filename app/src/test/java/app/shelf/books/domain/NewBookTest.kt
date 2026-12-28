package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewBookTest {
    private val emma = Book(id = 1, title = "Emma", author = "Jane Austen", category = "Novels", subCategory = "Classics")
    private val ownedEmma = emma.copy(owned = true)
    private val english = Book(
        id = 2,
        title = "Lantern Street",
        author = "A. Writer",
        category = "Manga",
        subCategory = "Mystery",
        language = "English",
        isSeries = true,
        volumesOut = 14,
        volumes = listOf(Volume(1, owned = true)),
    )
    private val japanese = english.copy(id = 3, language = "Japanese")

    @Test
    fun `only a title is needed`() {
        assertFalse(NewBook().check(emptyList()).canSave)
        assertFalse(NewBook(title = " ").check(emptyList()).canSave)
        assertTrue(NewBook(title = "Walden").check(emptyList()).canSave)
    }

    @Test
    fun `a book I own is found however I write it, and cannot be saved`() {
        for (title in listOf("Emma", "emma ", "The Emma", "EMMA!")) {
            val check = NewBook(title = title).check(listOf(ownedEmma))
            assertEquals(title, Match.Owned(ownedEmma), check.match)
            assertFalse(title, check.canSave)
        }
        assertNull(NewBook(title = "Emm").check(listOf(ownedEmma)).match)
        // Saying that I have it does not make it a second book.
        assertFalse(NewBook(title = "Emma", owned = true).check(listOf(ownedEmma)).canSave)
    }

    @Test
    fun `a Japanese title I own is found`() {
        val book = Book(id = 9, title = "こころ", owned = true)
        assertEquals(Match.Owned(book), NewBook(title = "こころ").check(listOf(book)).match)
        assertNull(NewBook(title = "ここ").check(listOf(book)).match)
    }

    @Test
    fun `a gift can be saved, and is not mine`() {
        val draft = NewBook(title = "Emma", gift = true)
        val check = draft.check(listOf(ownedEmma))
        assertTrue(check.canSave)
        val gift = draft.toBook(check)
        assertTrue(gift.isGift)
        assertFalse(gift.isOwned)
    }

    @Test
    fun `the gift mark does not stay behind when the title changes`() {
        val draft = NewBook(title = "Emmanuelle", gift = true)
        val check = draft.check(listOf(ownedEmma))
        assertFalse(check.isGift)
        assertFalse(draft.toBook(check).isGift)
    }

    @Test
    fun `a gift on my list does not mean that I have the book`() {
        val gift = emma.copy(isGift = true)
        assertNull(NewBook(title = "Emma").check(listOf(gift)).match)
        assertEquals(Match.Owned(ownedEmma), NewBook(title = "Emma").check(listOf(gift, ownedEmma)).match)
    }

    @Test
    fun `another language is another book, the same one is not`() {
        val book = ownedEmma.copy(language = "English")
        assertTrue(NewBook(title = "Emma", language = "German").check(listOf(book)).canSave)
        assertFalse(NewBook(title = "Emma", language = " english ").check(listOf(book)).canSave)
        assertFalse(NewBook(title = "Emma").check(listOf(book)).canSave)
    }

    @Test
    fun `the copy I own counts before the one on my list`() {
        val german = emma.copy(id = 5, language = "German")
        assertEquals(Match.Owned(ownedEmma), NewBook(title = "Emma").check(listOf(german, ownedEmma)).match)
    }

    @Test
    fun `a book on my list is not added twice, but can become mine`() {
        assertEquals(Match.ToBuy(emma), NewBook(title = "Emma").check(listOf(emma)).match)
        assertFalse(NewBook(title = "Emma").check(listOf(emma)).canSave)
        assertTrue(NewBook(title = "Emma", owned = true).check(listOf(emma)).canSave)
    }

    @Test
    fun `marking a saved book as mine keeps everything I wrote`() {
        val saved = emma.copy(why = "From a reel", link = "https://a.example", rating = 0)
        val now = NewBook(title = "emma", why = "Found it cheap", link = "https://b.example", category = "Novels").markOwned(saved)
        assertTrue(now.owned)
        assertEquals("Emma", now.title)
        assertEquals("Jane Austen", now.author)
        assertEquals("From a reel\nFound it cheap\nhttps://b.example", now.why)
        assertEquals("https://a.example", now.link)

        val bare = NewBook(title = "Emma", link = "https://b.example").markOwned(emma)
        assertEquals("", bare.why)
        assertEquals("https://b.example", bare.link)
        assertEquals("Classics", bare.subCategory)
    }

    @Test
    fun `a series I collect is found with all its languages`() {
        val check = NewBook(title = "lantern street").check(listOf(japanese, english))
        assertTrue(check.isSeries)
        assertEquals(listOf("English", "Japanese"), (check.match as Match.Collected).languages)
        assertFalse(check.canSave)
        assertFalse("a series is never a gift", NewBook(title = "Lantern Street", gift = true).check(listOf(english)).canSave)
    }

    @Test
    fun `a new language of a series joins its shelf`() {
        val draft = NewBook(title = "Lantern Street", language = "Japanese", volumesOwned = "1-3", category = "Elsewhere")
        val check = draft.check(listOf(english))
        assertNull(check.match)
        assertEquals(english, check.joins)
        assertNull(check.newShelf)
        val book = draft.toBook(check)
        assertTrue(book.isSeries)
        assertEquals("Manga" to "Mystery", book.category to book.subCategory)
        assertEquals(listOf(1, 2, 3), book.ownedVolumes)
    }

    @Test
    fun `a novel and a manga may share a title`() {
        assertTrue(NewBook(title = "Emma", series = true).check(listOf(ownedEmma)).canSave)
        assertTrue(NewBook(title = "Lantern Street", series = false).check(listOf(english)).canSave)
    }

    @Test
    fun `manga and light novels are series until I say otherwise`() {
        assertTrue(NewBook(title = "New", category = "manga").check(emptyList()).isSeries)
        assertTrue(NewBook(title = "New", category = "Light novels").check(emptyList()).isSeries)
        assertFalse(NewBook(title = "New", category = "Novels").check(emptyList()).isSeries)
        assertFalse(NewBook(title = "New", category = "Manga", series = false).check(emptyList()).isSeries)
    }

    @Test
    fun `mistakes in the volumes block saving`() {
        fun check(have: String, out: String) =
            NewBook(title = "New", series = true, volumesOwned = have, volumesOut = out).check(emptyList())
        assertTrue(check("1-5, 7", "12").canSave)
        assertTrue(check("", "").canSave)
        for (mistake in listOf("x", "5-1", "0", "1-")) assertFalse(mistake, check(mistake, "").canSave)
        for (mistake in listOf("x", "0", "1-5", "-3", "1000")) assertFalse(mistake, check("", mistake).canSave)
        // The series fields do not count for a single book.
        assertTrue(NewBook(title = "New", volumesOwned = "x").check(emptyList()).canSave)
    }

    @Test
    fun `says when a category starts a new shelf`() {
        fun newShelf(category: String) = NewBook(title = "New", category = category).check(listOf(emma)).newShelf
        assertEquals("Comics", newShelf(" Comics "))
        assertNull(newShelf("novels"))
        assertNull(newShelf(""))
        assertNull(newShelf("Unsorted"))
    }

    @Test
    fun `fills in what the same title already says`() {
        assertEquals(Filled("Jane Austen", "Novels", "Classics"), NewBook(title = "Emma").check(listOf(emma)).filled)
        assertEquals(Filled(), NewBook(title = "Emmanuelle").check(listOf(emma)).filled)
    }

    @Test
    fun `the shelves of a book are the ones it stands on`() {
        val plain = Book(id = 7, title = "Notes")
        val books = listOf(emma, english, plain, Book(id = 8, title = "Dune", category = "Novels", subCategory = "other"))
        val keys = arrangeShelves(books).flatMap { category ->
            listOf(category.key) + category.subs.flatMap { sub -> listOf(sub.key) + sub.series.map { it.key } }
        }
        assertEquals(keys.toSet(), books.flatMap { shelvesOf(it) }.toSet())
        assertEquals(3, shelvesOf(english).size)
    }
}
