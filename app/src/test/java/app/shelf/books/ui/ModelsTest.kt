package app.shelf.books.ui

import android.net.Uri
import android.os.Looper
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.R
import app.shelf.books.TestApplication
import app.shelf.books.backup.writeBackup
import app.shelf.books.coverPicture
import app.shelf.books.domain.Book
import app.shelf.books.domain.Found
import app.shelf.books.domain.Looks
import app.shelf.books.domain.NewBook
import app.shelf.books.domain.Volume
import app.shelf.books.lookup.Answer
import app.shelf.books.ui.add.AddViewModel
import app.shelf.books.ui.book.BookViewModel
import app.shelf.books.ui.search.SearchViewModel
import app.shelf.books.ui.settings.BackupStep
import app.shelf.books.ui.settings.SettingsViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** Two parts of the app that change my library at the same time. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ModelsTest {
    private val app = ApplicationProvider.getApplicationContext<TestApplication>()
    private val container = app.container
    private val file = File(app.cacheDir, "out.zip")

    private fun library() = runBlocking { container.books.books.first() }
    private fun get(id: Long) = runBlocking { container.books.get(id) }
    private fun add(book: Book) = runBlocking { container.books.add(book) }

    /** The models work on the main thread and in the background, so each step has to be waited for. */
    private fun until(what: String, test: () -> Boolean) {
        val end = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < end) {
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idle()
            if (test()) return
            Thread.sleep(5)
        }
        fail("Never: $what")
    }

    private fun bookModel() =
        BookViewModel(container.books, container.drafts, container.notices, SavedStateHandle(), container.openLibrary, container.covers)

    private fun addModel() =
        AddViewModel(container.books, container.drafts, container.preferences, container.notices, container.openLibrary, container.covers)

    private fun settingsModel() =
        SettingsViewModel(container.books, container.preferences, container.backups, container.reminder, container.notices, SavedStateHandle())

    private fun open(book: Book) = bookModel().also { model ->
        model.open(book.id)
        until("open") { model.page != null }
    }

    private fun backupOf(vararg books: Book) = file.outputStream().use { writeBackup(it, books.toList(), app.filesDir, 1, "1") }

    @Test
    fun `Settings offers a copy that got its place after the app had started`() {
        val model = settingsModel()
        assertFalse(model.hasSafetyCopy)
        File(app.filesDir, "safety").mkdirs()
        File(app.filesDir, "safety/before-restore.zip").writeText("x")
        model.open()
        assertTrue(model.hasSafetyCopy)
    }

    @Test
    fun `an open page closes when a restore puts another book in its place`() {
        val mine = add(Book(title = "Mine", owned = true))
        val model = open(mine)
        model.page!!.form.why.setTextAndPlaceCursorAtEnd("typed")
        until("changed") { model.page!!.changed }
        val restored = Book(id = mine.id, title = "Restored", why = "precious", createdAt = 5)
        runBlocking { container.books.replaceAll { listOf(restored) } }
        until("closed") { model.page == null }
        assertEquals(listOf(restored), library())
    }

    @Test
    fun `an open page does not bring back what was undone elsewhere`() {
        val series = add(Book(title = "Lantern", isSeries = true, volumesOut = 3, volumes = listOf(Volume(1, true))))
        val search = SearchViewModel(container.books, container.notices, SavedStateHandle())
        search.got(series.id, 2)
        until("got") { container.notices.current?.undo != null }
        val model = open(series)
        assertEquals(listOf(1, 2), model.page!!.shown.ownedVolumes)
        model.page!!.form.why.setTextAndPlaceCursorAtEnd("typed")
        container.notices.current!!.undo!!()
        until("undone") { model.page!!.shown.ownedVolumes == listOf(1) }
        assertEquals("what I typed stays", "typed", model.page!!.shown.why)
        model.save()
        until("saved") { get(series.id)!!.why == "typed" }
        assertEquals(listOf(1), get(series.id)!!.ownedVolumes)
    }

    @Test
    fun `a cover that arrives shows on the open page`() {
        val book = add(Book(title = "New"))
        val model = open(book)
        runBlocking { container.books.attachCover(book, Looks("covers/a.jpg", 1, 2)) }
        until("cover") { model.page!!.shown.coverPath == "covers/a.jpg" }
        assertFalse(model.page!!.changed)
    }

    @Test
    fun `a change of a book that is gone never reaches the one in its place`() {
        val mine = add(Book(title = "Mine", owned = true))
        val restored = Book(id = mine.id, title = "Restored", why = "precious", createdAt = 5)
        runBlocking {
            container.books.replaceAll { listOf(restored) }
            assertTrue(runCatching { container.books.save(mine.copy(rating = 5)) }.isFailure)
            container.books.remove(mine)
        }
        assertEquals(listOf(restored), library())
    }

    @Test
    fun `when Add says that a book is saved, the shelf is ready for it`() {
        val model = addModel()
        model.form.title.setTextAndPlaceCursorAtEnd("Solaris")
        until("can save") { model.check.canSave }
        model.save()
        until("saved") { container.notices.current != null }
        assertEquals(library().single { it.title == "Solaris" }.id, model.added?.bookId)
        assertTrue(model.form.draft().isEmpty)
    }

    @Test
    fun `Settings stays open while my books are being replaced`() {
        val picture = coverPicture()
        File(app.filesDir, "covers").mkdirs()
        repeat(100) {
            File(app.filesDir, "covers/c-$it.jpg").writeBytes(picture)
            add(Book(title = "Old $it", coverPath = "covers/c-$it.jpg"))
        }
        backupOf(Book(id = 1, title = "Restored", createdAt = 5))
        val settings = settingsModel()
        settings.open()
        settings.read(Uri.fromFile(file))
        until("asking") { settings.step is BackupStep.Asking }
        settings.restore()
        settings.close()
        assertTrue(settings.isOpen)
        until("restored") { settings.step == BackupStep.Ready }
        assertNull(settings.problem)
        assertEquals(listOf("Restored"), library().map { it.title })
        settings.close()
        assertFalse(settings.isOpen)
    }

    @Test
    fun `Undo on Add keeps what I wrote about the book since`() {
        val emma = library().single { it.title == "Emma" }
        val model = addModel()
        model.form.title.setTextAndPlaceCursorAtEnd("Emma")
        model.form.why.setTextAndPlaceCursorAtEnd("Found it cheap")
        model.form.toggleOwned()
        until("can save") { model.check.canSave }
        model.save()
        until("mine") { container.notices.current?.undo != null }
        runBlocking { container.books.save(get(emma.id)!!.copy(rating = 5, opinion = "Loved it")) }
        container.notices.current!!.undo!!()
        until("undone") { !get(emma.id)!!.owned }
        val now = get(emma.id)!!
        assertEquals(listOf("", "Loved it", 5), listOf(now.why, now.opinion, now.rating))
    }

    @Test
    fun `Undo on Add never loses what I typed`() {
        val model = addModel()
        model.form.title.setTextAndPlaceCursorAtEnd("Brand new")
        model.form.why.setTextAndPlaceCursorAtEnd("A long reason")
        until("can save") { model.check.canSave }
        model.save()
        until("added") { container.notices.current?.undo != null && !model.saving }
        model.form.title.setTextAndPlaceCursorAtEnd("Next")
        container.notices.current!!.undo!!()
        assertEquals(R.string.add_unfinished, container.notices.current!!.text)
        assertTrue("nothing is removed", library().any { it.title == "Brand new" })
        model.form.show(NewBook())
        container.notices.current!!.undo!!()
        until("removed") { library().none { it.title == "Brand new" } }
        until("back in the form") { model.form.why.text.toString() == "A long reason" }
    }

    @Test
    fun `a title I picked before gets suggestions again for another book`() {
        app.web.answer = { Answer(200, """{"docs":[]}""".toByteArray()) }
        val model = addModel()
        model.pick(Found("Solaris"))
        until("filled in") { model.check.canSave }
        // The model waits until I pause.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertTrue("nothing is asked about it", app.web.asked.isEmpty())
        model.form.show(NewBook())
        until("empty") { !model.check.canSave }
        model.form.title.setTextAndPlaceCursorAtEnd("Solaris")
        until("asked") {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            app.web.asked.size == 1
        }
    }
}
