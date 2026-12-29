package app.shelf.books.lookup

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.TestApplication
import app.shelf.books.coverPicture
import app.shelf.books.data.starterBooks
import app.shelf.books.domain.Book
import app.shelf.books.domain.BookDraft
import app.shelf.books.domain.Looks
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.IOException

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoversTest {
    private val app = ApplicationProvider.getApplicationContext<TestApplication>()
    private val container = app.container

    @Test
    fun `a cover is made smaller, stored, and gives the spine its colour`() = runBlocking {
        app.web.answer = { Answer(200, coverPicture(Color.rgb(30, 60, 160), width = 1_600, height = 2_400)) }
        val looks = container.covers.fetch(5)
        assertEquals("https://covers.openlibrary.org/b/id/5-L.jpg?default=false", app.web.asked.single())
        val stored = BitmapFactory.decodeFile(File(app.filesDir, looks.coverPath!!).path)
        assertEquals(800 to 1_200, stored.width to stored.height)
        assertEquals(Color.rgb(30, 60, 160), looks.spineColor)
        assertEquals(Color.WHITE, looks.spineTextColor)
        assertEquals(1, File(app.filesDir, "covers").list()!!.size)
    }

    @Test
    fun `what is not a cover is refused`() = runBlocking {
        for (bytes in listOf(ByteArray(0), "<html>".toByteArray(), coverPicture(width = 1, height = 1))) {
            app.web.answer = { Answer(200, bytes) }
            try {
                container.covers.fetch(5)
                fail("It should have been refused")
            } catch (_: IOException) {
            }
        }
        assertTrue(File(app.filesDir, "covers").list().isNullOrEmpty())
    }

    @Test
    fun `starter covers wait for a connection, and one is never fetched twice`() = runBlocking {
        val covered = starterBooks.drop(2).map { it.title }
        covered.forEach { container.preferences.addStarterCover(it) }
        val removed = container.books.books.first().single { it.title == starterBooks[1].title }
        container.books.remove(removed)
        app.web.answer = { Answer(200, coverPicture()) }
        container.covers.start()
        withTimeout(10_000) {
            while (container.preferences.starterCovers().size < starterBooks.size) delay(50)
        }
        val books = container.books.books.first()
        assertEquals(listOf(starterBooks[0].title), books.filter { it.coverPath != null }.map { it.title })
        assertEquals("nothing is asked about a book I removed", 1, app.web.asked.size)
        assertTrue("only the number of a cover is sent", app.web.asked.single().contains("/b/id/${starterBooks[0].coverId}-L"))
    }

    @Test
    fun `without a connection nothing is lost`() = runBlocking {
        val book = container.books.add(Book(title = "Solaris"))
        container.covers.fetchFor(book, 5)
        withTimeout(5_000) { while (app.web.asked.isEmpty()) delay(20) }
        assertEquals(book, container.books.get(book.id))
        assertNull(container.books.get(book.id)?.coverPath)
    }

    @Test
    fun `old pictures nobody uses are thrown away, and no others`() = runBlocking {
        starterBooks.forEach { container.preferences.addStarterCover(it.title) }
        val folder = File(app.filesDir, "covers").apply { mkdirs() }
        val twoDaysAgo = System.currentTimeMillis() - 2 * 24 * 60 * 60 * 1_000L
        fun picture(name: String, time: Long = twoDaysAgo) = File(folder, name).apply {
            writeBytes(coverPicture())
            setLastModified(time)
        }
        picture("used.jpg")
        picture("draft.jpg")
        picture("new.jpg", System.currentTimeMillis())
        val unused = picture("unused.jpg")
        val half = picture("half.jpg.part")
        val book = container.books.add(Book(title = "Solaris", coverPath = "covers/used.jpg"))
        container.drafts.put(BookDraft.of(book).copy(looks = Looks("covers/draft.jpg", 1, 2)))
        withTimeout(5_000) { while (container.drafts.read() == null) delay(20) }
        container.covers.start()
        withTimeout(5_000) { while (unused.exists() || half.exists()) delay(20) }
        assertEquals(setOf("used.jpg", "draft.jpg", "new.jpg"), folder.list()!!.toSet())
    }
}
