package app.shelf.books.lookup

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class InternetTest {
    @Test
    fun `an address without encryption is refused before anything is sent`() = runBlocking {
        for (address in listOf("http://openlibrary.org/search.json", "ftp://openlibrary.org", "file:///etc/hosts", "HTTP://a.example")) {
            assertTrue(address, runCatching { Internet.get(address, "test", 10) }.exceptionOrNull() is IllegalArgumentException)
        }
    }
}
