package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedTest {
    private val reel = "https://www.instagram.com/reel/abc/?igsh=x%3D"

    @Test
    fun `a link goes to the link, and never to the title`() {
        assertEquals(NewBook(link = reel), readShared(reel))
        assertEquals(NewBook(link = reel), readShared(" $reel\n"))
        assertEquals(NewBook(link = reel, why = "Ten sad books"), readShared("Ten sad books $reel"))
        assertEquals(NewBook(link = "https://a.example/b", why = "See , or https://c.example"), readShared("See https://a.example/b, or https://c.example"))
    }

    @Test
    fun `text without a link is a reason`() {
        assertEquals(NewBook(why = "Emma by Jane Austen"), readShared("Emma by Jane Austen"))
        assertEquals("other kinds of links are only text", NewBook(why = "intent://x"), readShared("intent://x"))
        assertNull(readShared(" \n"))
    }

    @Test
    fun `very long text is cut`() {
        assertEquals(5_000, readShared("a".repeat(900_000))!!.why.length)
        assertEquals("", readShared("https://a.example/" + "a".repeat(9_000))!!.link)
    }
}
