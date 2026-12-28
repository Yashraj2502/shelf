package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanTest {
    private fun edition(title: String, volume: Int? = null, language: String? = "English") =
        Edition("9780141439587", Found(title, "Writer", isSeries = volume != null, subjects = listOf("manga"), pageCount = 9), volume, language)

    private fun series(id: Long, language: String, vararg owned: Int) = Book(
        id = id, title = "Akira", category = "Comics", subCategory = "Old", language = language, isSeries = true, volumesOut = 6,
        volumes = owned.map { Volume(it, owned = true) },
    )

    private val emma = Book(id = 1, title = "Emma", owned = true)

    @Test
    fun `single books`() {
        assertEquals(ScanMatch.Owned(emma, null), edition("emma").check(listOf(emma)))
        val wanted = emma.copy(owned = false)
        assertEquals(ScanMatch.ToBuy(wanted), edition("Emma").check(listOf(wanted)))
        assertEquals("the one I own counts", ScanMatch.Owned(emma.copy(id = 2), null), edition("Emma").check(listOf(wanted, emma.copy(id = 2))))
        assertEquals(ScanMatch.New(), edition("Emma").check(listOf(wanted.copy(isGift = true))))
        assertEquals("another language is another book", ScanMatch.New(), edition("Emma").check(listOf(emma.copy(language = "French"))))
        assertEquals("a manga of the same name", ScanMatch.New(), edition("Emma", volume = 1).check(listOf(emma)))
    }

    @Test
    fun `volumes go to the series in the right language`() {
        val english = series(1, "English", 1, 2)
        val japanese = series(2, "Japanese", 1, 2, 3)
        val library = listOf(english, japanese)
        assertEquals(ScanMatch.Missing(english, 3), edition("Akira", 3).check(library))
        assertEquals(ScanMatch.Owned(japanese, 3), edition("Akira", 3, "Japanese").check(library))
        assertEquals(ScanMatch.New(joins = english), edition("Akira", 3, "French").check(library))
        val any = series(3, "", 1)
        assertEquals("I never said which language", ScanMatch.Missing(any, 3), edition("Akira", 3).check(listOf(any)))
        assertEquals(ScanMatch.New(), edition("Akira", 3).check(emptyList()))
    }

    @Test
    fun `a number I scanned before is enough`() {
        val single = emma.copy(isbn = "a")
        val akira = series(2, "").copy(volumes = listOf(Volume(1, true, "b"), Volume(2, false, "c")))
        val library = listOf(emma.copy(id = 9, isGift = true, owned = false, isbn = "a"), single, akira)
        assertEquals(ScanMatch.Owned(single, null), findIsbn("a", library))
        assertEquals(ScanMatch.Owned(akira, 1), findIsbn("b", library))
        assertEquals(ScanMatch.Missing(akira, 2), findIsbn("c", library))
        assertNull(findIsbn("d", library))
    }

    @Test
    fun `new books are mine, and keep their number`() {
        val book = edition("Emma").toBook(ShelfName("Novels", "Classics"))
        assertEquals(Book(title = "Emma", author = "Writer", category = "Novels", subCategory = "Classics", owned = true, isbn = "9780141439587", pageCount = 9), book)
        val volume = edition("Akira", 3).toBook(ShelfName("Manga"))
        assertEquals(listOf(Volume(3, owned = true, isbn = "9780141439587")), volume.volumes)
        assertEquals("English" to 3, volume.language to volume.volumesOut)
        assertNull(volume.isbn)
        val beside = series(1, "Japanese", 1)
        assertEquals(ShelfName("Comics", "Old"), edition("Akira", 3).shelf(ScanMatch.New(beside), listOf(beside)))
    }

    @Test
    fun `correcting it on Add gives the same book`() {
        for (edition in listOf(edition("Emma"), edition("Akira", 3))) {
            val form = edition.toNewBook()
            val check = form.check(emptyList())
            val filled = form.copy(author = check.filled.author, category = check.filled.category, subCategory = check.filled.subCategory)
            assertEquals(
                edition.toBook(edition.shelf(ScanMatch.New(), emptyList())),
                filled.toBook(check).let { it.copy(volumesOut = maxOf(it.volumesOut, it.ownedVolumes.maxOrNull() ?: 0)) },
            )
        }
    }

    @Test
    fun `taking back a volume leaves later changes`() {
        val before = series(1, "", 1).copy(volumesOut = 2, volumes = listOf(Volume(1, true), Volume(3, false, "x")))
        val stored = before.withVolume(3, "y").copy(volumesOut = 3)
        assertEquals(Volume(3, true, "y"), stored.volumes.last())
        assertEquals(before.copy(why = "z"), stored.copy(why = "z").takeBack(3, before, stored))
        assertEquals(9, stored.copy(volumesOut = 9).takeBack(3, before, stored).volumesOut)
    }
}
