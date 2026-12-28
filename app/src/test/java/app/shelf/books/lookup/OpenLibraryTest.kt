package app.shelf.books.lookup

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.FakeWeb
import app.shelf.books.domain.Edition
import app.shelf.books.domain.Found
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.FileNotFoundException
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class OpenLibraryTest {
    private val web = FakeWeb()

    private fun TestScope.library(contact: String = "") = OpenLibrary(web, contact, now = { currentTime })

    private fun json(text: String) = Answer(200, text.toByteArray())

    private suspend fun fails(action: suspend () -> Unit) {
        try {
            action()
        } catch (_: IOException) {
            return
        }
        fail("It should have failed")
    }

    @Test
    fun `reads books, and prefers the title of the edition`() = runTest {
        web.answer = {
            json(
                """{"numFound": 3, "docs": [
                {"title": "\u1f39\u03c3\u03c4\u03bf\u03c1\u03af\u03b1\u03b9", "author_name": ["Herodotus", "Someone"], "first_publish_year": 1494,
                 "cover_i": 9829028, "number_of_pages_median": 563, "subject": ["History"],
                 "editions": {"docs": [{"title": "The history of Herodotus.", "cover_i": 6366973}]}},
                {"title": "Bare"},
                {"cover_i": 4}, {"title": null}, 7
                ]}""",
            )
        }
        assertEquals(
            listOf(
                Found("The history of Herodotus", "Herodotus", 1494, false, listOf("History"), 6366973, 563),
                Found("Bare"),
            ),
            library().search("Histories"),
        )
    }

    @Test
    fun `the volumes of a series are one suggestion`() = runTest {
        web.answer = {
            json(
                """{"docs": [
                {"title": "Akira, Vol. 1", "author_name": ["Otomo"], "cover_i": 11, "number_of_pages_median": 361, "subject": ["manga"]},
                {"title": "Akira, Vol. 2", "author_name": ["Otomo"], "cover_i": 12, "subject": ["manga"]},
                {"title": "Akira 3", "author_name": ["Otomo"], "cover_i": -1, "subject": ["form:manga"]}
                ]}""",
            )
        }
        assertEquals(listOf(Found("Akira", "Otomo", isSeries = true, subjects = listOf("manga"), coverId = 11)), library().search("akira"))
    }

    @Test
    fun `sends only my words, without signs that mean something there`() = runTest {
        web.answer = { json("""{"docs": []}""") }
        library().search("  Emma: *A* (novel) \"x\" ノルウェイ ")
        val address = web.asked.single()
        assertTrue(address, address.startsWith("https://openlibrary.org/search.json?q=emma+a+novel+x+%E3%83%8E"))
        assertTrue(web.userAgents.single().startsWith("Shelf/"))
        assertFalse(web.userAgents.single().contains("("))
        library(contact = "someone@example.com").search("b")
        assertTrue(web.userAgents.last().endsWith(" (someone@example.com)"))
        assertEquals(emptyList<Found>(), library().search("?!"))
        assertEquals(2, web.asked.size)
    }

    @Test
    fun `the same question is asked once, and others wait their turn`() = runTest {
        web.answer = { json("""{"docs": []}""") }
        val library = library()
        library.search("Emma")
        library.search("emma!")
        assertEquals(1, web.asked.size)
        assertEquals(0, currentTime)
        library.search("Dracula")
        library.search("Walden")
        assertEquals(2_200, currentTime)
    }

    @Test
    fun `keeps quiet for as long as it is told`() = runTest {
        web.answer = { Answer(429, retryAfter = "30") }
        val library = library()
        fails { library.search("Emma") }
        web.answer = { json("""{"docs": []}""") }
        fails { library.search("Emma") }
        assertEquals(1, web.asked.size)
        testScheduler.advanceTimeBy(30_001)
        library.search("Emma")
        assertEquals(2, web.asked.size)
    }

    @Test
    fun `an ISBN gives the edition in my hand, not the original`() = runTest {
        web.answer = {
            if ("search.json" in it) {
                json(
                    """{"docs": [{"title": "犬夜叉 23", "author_name": ["高橋留美子"], "cover_i": 5274190, "first_publish_year": 2001,
                    "number_of_pages_median": 188, "subject": ["Comics & graphic novels, manga, fantasy"]}]}""",
                )
            } else {
                json("""{"title": "InuYasha, Volume 23", "covers": [764812], "languages": [{"key": "/languages/eng"}], "number_of_pages": 192}""")
            }
        }
        val library = library()
        val expected = Edition(
            "9781421500249",
            Found("InuYasha", "高橋留美子", 2001, true, listOf("Comics & graphic novels, manga, fantasy"), 764812, null),
            23,
            "English",
        )
        assertEquals(expected, library.byIsbn("9781421500249"))
        assertEquals(expected, library.byIsbn("9781421500249"))
        assertEquals("asked once", 2, web.asked.size)
        assertEquals("https://openlibrary.org/isbn/9781421500249.json", web.asked.last())
    }

    @Test
    fun `an ISBN may be known by half, or not at all`() = runTest {
        web.answer = { if ("search.json" in it) json("""{"docs": [{"title": "Emma", "number_of_pages_median": 457}]}""") else Answer(404) }
        assertEquals(Edition("9780141439587", Found("Emma", pageCount = 457), null, "English"), library().byIsbn("9780141439587"))
        web.answer = { if ("search.json" in it) json("""{"docs": []}""") else Answer(404) }
        assertEquals(null, library().byIsbn("9780141439587"))
        web.answer = { throw IOException("No connection") }
        fails { library().byIsbn("9780141439587") }
    }

    @Test
    fun `strange answers are failures, not crashes`() = runTest {
        val library = library()
        for (text in listOf("", "<html>", "[]", "{\"docs\":")) {
            web.answer = { json(text) }
            fails { library.search("Emma") }
        }
        web.answer = { json("{}") }
        assertEquals(emptyList<Found>(), library.search("Emma"))
        web.answer = { Answer(404) }
        try {
            library.cover(5)
            fail("There is no such cover")
        } catch (_: FileNotFoundException) {
        }
    }
}
