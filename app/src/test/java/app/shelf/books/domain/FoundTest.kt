package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The titles and subjects are real answers of Open Library. */
class FoundTest {
    @Test
    fun `reads the series and the volume from a title`() {
        fun read(title: String, comic: Boolean = true) = volumeTitle(title, comic)?.let { it.series to it.number }
        assertEquals("One Piece - Édition originale" to 1, read("One Piece - Édition originale Tome 01"))
        assertEquals("One Piece" to 3, read("One Piece, Band 3", comic = false))
        assertEquals("ワンピース" to 3, read("ワンピース 第3巻"))
        assertEquals("Akira" to 1, read("Akira, Vol. 1", comic = false))
        assertEquals("One Piece" to 2, read("One Piece, Vol. 2: Buggy the Clown"))
        assertEquals("One Piece" to 4, read("One Piece Volume 4"))
        assertEquals("Spice & Wolf" to 5, read("Spice & Wolf, Volume 5"))
        assertEquals("ONE PIECE" to 1, read("ONE PIECE 1"))
        assertNull(read("Catch 22", comic = false))
        assertNull(read("Emma"))
        assertNull(read("Volume 3"))
        assertNull(read("Akira, Vol. 0"))
    }

    private val emma = listOf(
        "Social life and customs", "Mate selection", "Fiction", "Fathers and daughters", "open_syllabus_project",
        "Historical Fiction", "Classic Literature", "Love stories, English", "Reading Level-Grade 7", "England, fiction",
    )
    private val akira = listOf(
        "Teenagers", "Comic books, strips", "Science fiction", "Graphic novels",
        "Comics & graphic novels, manga, science fiction", "Japanese Science fiction",
    )
    private val spiceAndWolf = listOf(
        "form:light novel", "genre:adventure", "genre:romance", "genre:fantasy", "nyt:manga=2013-09-08",
        "New York Times bestseller", "Comics & graphic novels, manga, fantasy",
    )

    @Test
    fun `messy subjects become one shelf`() {
        assertEquals(ShelfName("Novels", "Classics"), shelfFor(emma, emptyList()))
        assertEquals(ShelfName("Manga", "Science fiction"), shelfFor(akira, emptyList()))
        assertEquals(ShelfName("Light novels", "Fantasy"), shelfFor(spiceAndWolf, emptyList()))
        assertEquals(ShelfName("History"), shelfFor(listOf("Ancient History", "History", "Greece, history, military"), emptyList()))
        assertEquals(ShelfName("Science"), shelfFor(listOf("Cosmology", "Big Bang", "Nonfiction"), emptyList()))
        assertEquals(ShelfName("Comics"), shelfFor(listOf("Graphic novels"), emptyList()))
    }

    @Test
    fun `says nothing rather than something wrong`() {
        assertNull(shelfFor(emptyList(), emptyList()))
        assertNull(shelfFor(listOf("Whales", "nyt:manga=2013", "Reading Level-Grade 7"), emptyList()))
    }

    @Test
    fun `uses a shelf I already have`() {
        val library = listOf(
            Book(title = "A", category = "fiction", subCategory = "Sci-fi"),
            Book(title = "B", category = "Strategy"),
        )
        assertEquals("fiction", shelfFor(emma, library)?.category)
        assertEquals(ShelfName("Strategy"), shelfFor(listOf("Military art", "Strategy", "History"), library))
    }

    @Test
    fun `a manga list in a newspaper does not make a manga`() {
        assertTrue(isManga(akira))
        assertFalse(isManga(listOf("nyt:manga=2011-05-01", "Fiction")))
    }

    @Test
    fun `a suggestion fills in the new book, but my library comes first`() {
        val found = Found("Akira", "Katsuhiro Otomo", isSeries = true, subjects = akira, coverId = 5)
        val draft = NewBook(title = "Akira", found = found)
        val check = draft.check(emptyList())
        assertTrue(check.isSeries)
        assertEquals(Filled("Katsuhiro Otomo", "Manga", "Science fiction"), check.filled)

        val other = draft.copy(title = "Akira Kurosawa").check(emptyList())
        assertFalse("another title is another book", other.isSeries)
        assertEquals(Filled(), other.filled)

        val mine = Book(id = 1, title = "Akira", author = "Me", category = "Comics", isSeries = true, language = "English")
        assertEquals(Filled("Me", "Comics"), draft.copy(language = "Japanese").check(listOf(mine)).filled)
    }

    @Test
    fun `the page count belongs to single books`() {
        val draft = NewBook(title = "Emma", found = Found("Emma", pageCount = 457))
        assertEquals(457, draft.toBook(draft.check(emptyList())).pageCount)
        val series = draft.copy(series = true)
        assertNull(series.toBook(series.check(emptyList())).pageCount)
    }
}
