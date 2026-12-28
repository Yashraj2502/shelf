package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TitlesTest {
    @Test
    fun `case, signs and a leading The do not matter`() {
        assertTrue(sameTitle("The Trial", "trial"))
        assertTrue(sameTitle("Moby-Dick", "moby dick"))
        assertTrue(sameTitle("  THE   Prince! ", "Prince"))
    }

    @Test
    fun `The is only dropped as a word at the start`() {
        assertEquals("theology", matchKey("Theology"))
        assertEquals("overthehill", matchKey("Over the Hill"))
        assertEquals("the", matchKey("The"))
    }

    @Test
    fun `different titles stay different`() {
        assertFalse(sameTitle("Emma", "Emma 2"))
        assertFalse(sameTitle("Dracula", "Dubliners"))
    }

    @Test
    fun `Japanese titles work`() {
        assertEquals("進撃の巨人", matchKey("進撃の巨人"))
        assertTrue(sameTitle("僕の・ヒーロー", "僕のヒーロー"))
        assertFalse(sameTitle("進撃の巨人", "鬼滅の刃"))
        // A long vowel sign is part of the word.
        assertNotEquals(matchKey("ビル"), matchKey("ビール"))
    }

    @Test
    fun `the same letters typed in another way still match`() {
        assertTrue("full width", sameTitle("ＡＫＩＲＡ １", "Akira 1"))
        assertTrue("half width kana", sameTitle("ｶﾞﾝﾀﾞﾑ", "ガンダム"))
        assertTrue("separate accent", sameTitle("Bronte\u0308", "Brontë"))
    }

    @Test
    fun `Hindi vowel signs are kept`() {
        assertFalse(sameTitle("की", "का"))
    }

    @Test
    fun `titles made only of signs are not all the same`() {
        assertFalse(sameTitle("?!", "..."))
        assertTrue(sameTitle("?!", " ?! "))
    }

    @Test
    fun `typing a shelf in another case joins the one I have`() {
        val shelves = listOf("", "Manga", "Light novels")
        assertEquals("Manga", joinShelf(" manga ", shelves))
        assertEquals("Light novels", joinShelf("LIGHT NOVELS", shelves))
        assertEquals("Poetry", joinShelf("Poetry", shelves))
        assertEquals("", joinShelf("  ", shelves))
    }

    @Test
    fun `books sort A to Z without The`() {
        val books = listOf("Walden", "The Republic", "Émile", "ethics", "Zadig", "Meditations").map { Book(title = it) }
        assertEquals(
            listOf("Émile", "ethics", "Meditations", "The Republic", "Walden", "Zadig"),
            ShelfOrder.sort(books).map { it.title },
        )
    }

    @Test
    fun `the same title sorts by language`() {
        val books = listOf(
            Book(id = 1, title = "Akira", language = "Japanese"),
            Book(id = 2, title = "Akira", language = "English"),
        )
        assertEquals(listOf("English", "Japanese"), ShelfOrder.sort(books).map { it.language })
    }

    @Test
    fun `unsorted goes last`() {
        assertEquals(listOf("History", "manga", "Novels", ""), ShelfOrder.sortShelves(listOf("", "Novels", "manga", "History")))
    }
}
