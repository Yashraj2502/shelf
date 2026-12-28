package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private fun series(id: Long, title: String, owned: List<Int>, out: Int, language: String = "", author: String = "") = Book(
        id = id, title = title, author = author, category = "Manga", subCategory = "Adventure", language = language,
        isSeries = true, volumesOut = out, volumes = owned.map { Volume(it, owned = true) },
    )

    private val library = listOf(
        series(1, "Lantern Street", listOf(1, 2, 3, 4, 5, 7, 8, 9), 14, "English", "Mio Harada"),
        series(2, "Lantern Street", listOf(1, 2, 3), 14, "Japanese", "Mio Harada"),
        series(3, "Mob Psycho 100", listOf(1, 2), 16, author = "ONE"),
        series(4, "Akira", (1..6).toList(), 6, author = "Katsuhiro Ōtomo"),
        series(5, "ワンピース", listOf(1, 2), 100),
        Book(id = 6, title = "The Trial", author = "Franz Kafka", category = "Novels", subCategory = "Modernist", owned = true),
        Book(id = 7, title = "Fahrenheit 451", author = "Ray Bradbury", category = "Novels"),
        Book(id = 8, title = "Jane Eyre", author = "Charlotte Brontë", category = "Novels", subCategory = "Gothic"),
        Book(id = 9, title = "The Trial", author = "Franz Kafka", category = "Novels", isGift = true),
    )

    private fun ids(typed: String) = search(typed, library).books.map { it.id }

    /** The volume, the languages I have it in, and those I do not. */
    private fun answer(typed: String) = search(typed, library).answers.singleOrNull()?.let { answer ->
        Triple(answer.number, answer.have.map { it.id }, answer.lack.map { it.id })
    }

    @Test
    fun `finds title, author, category, sub-category and language`() {
        assertEquals(listOf(6L, 9L), ids("trial"))
        assertEquals(listOf(6L, 9L), ids("  The TRIAL "))
        assertEquals(listOf(7L), ids("bradbury"))
        assertEquals(listOf(8L), ids("gothic"))
        assertEquals(listOf(2L), ids("japanese"))
        assertEquals(listOf(7L, 8L, 6L, 9L), ids("novels"))
        assertEquals("words from several fields", listOf(2L), ids("manga japanese harada"))
        assertEquals(emptyList<Long>(), ids("solaris"))
    }

    @Test
    fun `accents and signs do not matter`() {
        assertEquals(listOf(8L), ids("bronte"))
        assertEquals(listOf(8L), ids("BRONTË"))
        assertEquals(listOf(4L), ids("otomo"))
        assertEquals(listOf(1L, 2L), ids("lantern-street"))
        assertEquals(listOf(1L, 2L), ids("lanternstreet"))
        assertEquals(listOf(5L), ids("ピース"))
        assertEquals("another sound is another word", emptyList<Long>(), ids("ビース"))
    }

    @Test
    fun `titles come before other matches`() {
        val books = listOf(
            Book(id = 1, title = "Animals", author = "Emma Stone"),
            Book(id = 2, title = "Emma", author = "Jane Austen"),
        )
        assertEquals(listOf(2L, 1L), search("emma", books).books.map { it.id })
    }

    @Test
    fun `nothing typed shows every book`() {
        assertEquals(library.size, ids(" ").size)
        assertEquals(emptyList<Long>(), ids("?!"))
        assertEquals(1, search("?!", listOf(Book(title = "?!"), Book(title = "Emma"))).books.size)
    }

    @Test
    fun `to buy lists books, gifts, and series with volumes to get`() {
        for (typed in listOf("to buy", "To Buy", "to b", "tobuy")) {
            assertTrue(typed, search(typed, library).isToBuy)
            assertEquals(typed, setOf(1L, 2L, 3L, 5L, 7L, 8L, 9L), ids(typed).toSet())
        }
        assertFalse(search("tobias", library).isToBuy)
        val wish = series(1, "Berserk", emptyList(), 0)
        assertEquals("a series I have not started", 1, search("to buy", listOf(wish)).books.size)
    }

    @Test
    fun `answers volume questions however I write them`() {
        for (typed in listOf("lantern 9", "lantern vol 9", "lantern vol. 9", "Lantern Volume 9", "lantern #9", "lantern#9", "lantern, 9", "lantern ９", "the lantern street 9")) {
            assertEquals(typed, Triple(9, listOf(1L), listOf(2L)), answer(typed))
            assertEquals(typed, listOf(1L, 2L), ids(typed))
        }
        assertEquals("the gap", Triple(6, emptyList<Long>(), listOf(1L, 2L)), answer("lantern 6"))
        assertEquals(Triple(2, listOf(1L, 2L), emptyList<Long>()), answer("lantern 2"))
        assertEquals("not out yet", Triple(20, emptyList<Long>(), listOf(4L)), answer("akira 20"))
        for (typed in listOf("ワンピース 2", "ワンピース2", "ワンピース2巻", "ワンピース 第2巻")) {
            assertEquals(typed, Triple(2, listOf(5L), emptyList<Long>()), answer(typed))
        }
    }

    @Test
    fun `a number that belongs to the title is not a volume`() {
        assertEquals(null, answer("mob psycho 100"))
        assertEquals(listOf(3L), ids("mob psycho 100"))
        assertEquals(Triple(2, listOf(3L), emptyList<Long>()), answer("mob psycho 100 2"))
        assertEquals(Triple(3, emptyList<Long>(), listOf(3L)), answer("mob psycho 3"))
        assertEquals(null, answer("fahrenheit 451"))
        assertEquals(listOf(7L), ids("fahrenheit 451"))
    }

    @Test
    fun `not everything with a number is a question`() {
        assertEquals(null, answer("lantern 0"))
        assertEquals(null, answer("lantern 1000"))
        assertEquals(null, answer("9"))
        assertEquals("too short to mean one series", null, answer("a 1"))
        assertEquals("a single book has no volumes", null, answer("trial 2"))
        assertEquals(emptyList<Long>(), ids("trial 2"))
    }

    @Test
    fun `the closest title is meant, and equal ones all answer`() {
        val dragons = listOf(
            series(1, "Dragon Ball", listOf(1), 42),
            series(2, "Dragon Quest", listOf(5), 37),
            series(3, "Blue Dragon", listOf(5), 9),
        )
        assertEquals(listOf(1L, 2L), search("dragon 5", dragons).answers.map { it.series.single().id })
        assertEquals(3, search("dragon 5", dragons).books.size)
        val exact = dragons + series(4, "Dragon", listOf(5), 5)
        assertEquals(listOf(4L), search("dragon 5", exact).answers.map { it.series.single().id })
        val many = (1L..4L).map { series(it, "Dragon $it$it$it", listOf(5), 9) }
        assertEquals("too vague", 0, search("dragon 5", many).answers.size)
        assertEquals(4, search("dragon 5", many).books.size)
    }

    @Test
    fun `a two letter title can still be asked about`() {
        val it = series(1, "It", listOf(1), 3)
        assertEquals(1, search("it 2", listOf(it)).answers.size)
    }
}
