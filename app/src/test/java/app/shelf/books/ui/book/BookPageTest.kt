package app.shelf.books.ui.book

import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.setContent
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.MainActivity
import app.shelf.books.ShelfApplication
import app.shelf.books.TestApplication
import app.shelf.books.coverPicture
import app.shelf.books.data.ShelfDatabase
import app.shelf.books.domain.Book
import app.shelf.books.domain.BookDraft
import app.shelf.books.domain.Volume
import app.shelf.books.lookup.Answer
import app.shelf.books.ui.onShelf
import app.shelf.books.ui.savePicture
import app.shelf.books.ui.theme.ShelfTheme
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class BookPageTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val container get() = (compose.activity.application as ShelfApplication).container

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(5_000) {
        compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForText(text: String) = waitFor(hasText(text))

    private fun waitForShelf() = waitForText("My books")

    private fun stored(title: String) = runBlocking { container.books.books.first().single { it.title == title } }

    private val gallicWar = "The Gallic War, Julius Caesar, to buy"
    private val why = hasContentDescription("Why I want it") and hasSetTextAction()

    private fun open(spoken: String) {
        waitFor(onShelf(spoken) and hasClickAction())
        compose.onNode(onShelf(spoken)).performClick()
        waitForText("Remove")
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun `saving stores the change, says so, closes and returns to the shelf`() {
        open(gallicWar)
        compose.onNode(why).performTextInput("Short and clear.")
        waitForText("Save changes")
        assertEquals("not before I save", "", stored("The Gallic War").why)
        compose.onNodeWithText("Save changes").performClick()
        waitForShelf()
        compose.onNodeWithText("Shelf").assertIsSelected()
        assertEquals("Short and clear.", stored("The Gallic War").why)
        assertNull(runBlocking { container.drafts.read() })
    }

    @Test
    fun `a saved book that moved off screen is scrolled into view`() {
        open(gallicWar)
        compose.onNode(hasContentDescription("Category") and hasSetTextAction()).performTextReplacement("Zoology")
        waitForText("Save changes")
        compose.onNodeWithText("Save changes").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Remove")).fetchSemanticsNodes().isEmpty() }
        waitFor(onShelf(gallicWar) and hasClickAction())
        compose.waitForIdle()
        compose.onNode(onShelf(gallicWar) and hasClickAction()).assertIsDisplayed()
        compose.onNodeWithText("History").assertDoesNotExist()
        compose.savePicture("shelf-landed")
    }

    @Test
    fun `saved is shown only after the write, for a moment`() {
        open(gallicWar)
        compose.onNode(why).performTextInput("x")
        waitForText("Save changes")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Save changes").performClick()
        compose.waitUntil(5_000) {
            compose.mainClock.advanceTimeByFrame()
            compose.onAllNodes(hasText("Saved")).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("x", stored("The Gallic War").why)
        compose.savePicture("book-saved")
    }

    @Test
    fun `back asks about unsaved changes, and discard throws them away`() {
        open(gallicWar)
        compose.onNode(why).performTextInput("Never mind")
        waitForText("Save changes")
        back()
        compose.onNodeWithText("You have unsaved changes").assertIsDisplayed()
        compose.savePicture("book-asks")
        // Typing on takes the question away.
        compose.onNode(why).performTextInput("!")
        waitForText("Save changes")
        compose.onNodeWithText("Back").performScrollTo().performClick()
        compose.onNodeWithText("Discard").performClick()
        waitForShelf()
        assertEquals("", stored("The Gallic War").why)
        open(gallicWar)
        compose.onNodeWithText("I bought it").assertIsDisplayed()
    }

    @Test
    fun `save from the question saves and leaves`() {
        open(gallicWar)
        compose.onNode(why).performTextInput("Kept")
        waitForText("Save changes")
        back()
        compose.onNodeWithText("Save").performClick()
        waitForShelf()
        assertEquals("Kept", stored("The Gallic War").why)
    }

    @Test
    fun `back without changes closes at once`() {
        open(gallicWar)
        back()
        waitForShelf()
    }

    @Test
    fun `buying saves at once and can be undone`() {
        open(gallicWar)
        compose.onNodeWithText("I bought it").performClick()
        waitFor(hasContentDescription("Why I bought it"))
        waitForText("It’s yours now")
        compose.onNodeWithText("Everything is saved").assertIsNotEnabled()
        assertTrue(stored("The Gallic War").owned)
        compose.onNodeWithText("Undo").performClick()
        waitForText("I bought it")
        assertFalse(stored("The Gallic War").owned)
    }

    @Test
    fun `a book marked as bought by mistake goes back on the list`() {
        runBlocking { container.books.save(stored("The Gallic War").copy(owned = true, rating = 4, opinion = "Dry")) }
        open("The Gallic War, Julius Caesar, owned")
        compose.onNodeWithContentDescription("Why I bought it").performTextInput("Half a thought")
        waitForText("Save changes")
        compose.onNodeWithText("I don’t have it").performScrollTo()
        compose.savePicture("book-not-mine")
        compose.onNodeWithText("I don’t have it").performClick()
        waitForText("Back on your list to buy")
        compose.onNodeWithText("I don’t have it").assertDoesNotExist()
        val book = stored("The Gallic War")
        assertFalse(book.owned)
        assertEquals("nothing I wrote is lost", listOf(4, "Dry", ""), listOf(book.rating, book.opinion, book.why))
        compose.onNodeWithText("Half a thought").assertExists()
        compose.onNodeWithText("Undo").performClick()
        waitForText("I don’t have it")
        assertTrue(stored("The Gallic War").owned)
    }

    @Test
    fun `undoing a purchase leaves what I typed since`() {
        open(gallicWar)
        compose.onNodeWithText("I bought it").performClick()
        waitForText("Everything is saved")
        compose.onNodeWithContentDescription("Why I bought it").performTextInput("On sale")
        waitForText("Save changes")
        compose.onNodeWithText("Undo").performClick()
        waitFor(hasContentDescription("Why I want it"))
        compose.onNodeWithText("On sale").assertExists()
        compose.onNodeWithText("Save changes").assertIsDisplayed()
    }

    @Test
    fun `remove works at once, and undo brings back the book with my changes`() {
        open(gallicWar)
        compose.onNode(why).performTextInput("Half a thought")
        waitForText("Save changes")
        compose.onNodeWithText("Remove").performClick()
        waitForText("Book removed")
        assertEquals(25, runBlocking { container.books.books.first().size })
        compose.onNodeWithText("Undo").performClick()
        waitForText("Half a thought")
        assertEquals("", stored("The Gallic War").why)
    }

    @Test
    fun `a volume added by mistake can be taken away`() {
        val volumes = listOf(Volume(1, owned = true), Volume(2, owned = false))
        runBlocking {
            container.books.add(Book(title = "Akira", category = "Akira", isSeries = true, volumesOut = 2, volumes = volumes))
        }
        waitFor(onShelf("Akira", substring = true) and hasClickAction())
        compose.onNode(onShelf("Akira", substring = true) and hasClickAction()).performClick()
        waitForText("Volume 2 is not out yet")
        compose.savePicture("series-not-out")
        compose.onNodeWithContentDescription("A new volume came out").performScrollTo().performClick()
        compose.onNodeWithText("Volume 3 is not out yet").performClick()
        compose.onNodeWithText("Volume 2 is not out yet").performClick()
        // Volume 1 is mine, so it stays.
        compose.onNode(hasText("is not out yet", substring = true)).assertDoesNotExist()
        waitForText("Save changes")
        compose.onNodeWithText("Save changes").performClick()
        waitForShelf()
        assertEquals(1, stored("Akira").volumesOut)
    }

    @Test
    fun `looking up again fills the gaps, and the cover is a change until I save it`() {
        val web = (compose.activity.application as TestApplication).web
        val id = runBlocking { container.books.add(Book(title = "Aaa", category = "Aaa", why = "Mine")) }.id
        val answer = """{"docs": [{"title": "Another title", "author_name": ["A. Writer"], "cover_i": 77, "number_of_pages_median": 99,
            "subject": ["Fiction"]}]}"""
        web.answer = { if ("/b/id/77-" in it) Answer(200, coverPicture()) else Answer(200, answer.toByteArray()) }
        open("Aaa, to buy")
        compose.onNodeWithText("Look up cover and details").performScrollTo().performClick()
        waitForText("Another title")
        compose.onNodeWithText("Another title").performScrollTo().performClick()
        waitForText("Save changes")
        compose.waitUntil(5_000) {
            compose.waitForIdle()
            runBlocking { container.drafts.read() }?.looks?.coverPath != null
        }
        assertNull("not before I save", stored("Aaa").coverPath)
        compose.onNodeWithText("Save changes").performClick()
        waitForShelf()
        val book = runBlocking { container.books.get(id) }!!
        assertEquals(listOf("Aaa", "A. Writer", "Aaa", "Mine", 99), with(book) { listOf(title, author, category, why, pageCount) })
        assertTrue(book.coverPath != null)
        open("Aaa, A. Writer, to buy")
        compose.waitForIdle()
        Thread.sleep(500)
        compose.waitForIdle()
        compose.savePicture("book-with-cover")
    }

    @Test
    fun `a cover that got lost on the way is not called missing`() {
        val web = (compose.activity.application as TestApplication).web
        runBlocking { container.books.add(Book(title = "Aaa", category = "Aaa")) }
        val answer = """{"docs": [{"title": "Another title", "cover_i": 77}]}"""
        web.answer = { if ("/b/id/" in it) throw IOException("Gone") else Answer(200, answer.toByteArray()) }
        open("Aaa, to buy")
        compose.onNodeWithText("Look up cover and details").performScrollTo().performClick()
        waitForText("Another title")
        compose.onNodeWithText("Another title").performScrollTo().performClick()
        waitForText("The cover did not arrive. Try again later.")
    }

    @Test
    fun `a book needs a title`() {
        open(gallicWar)
        compose.onNode(hasContentDescription("Title") and hasSetTextAction()).performTextReplacement(" ")
        waitForText("Save changes")
        compose.onNodeWithText("Save changes").performClick()
        compose.onNodeWithText("Write a title first. A book needs one.").assertIsDisplayed()
        compose.onNodeWithText("Remove").assertExists()
        assertEquals("Julius Caesar", stored("The Gallic War").author)
    }

    @Test
    fun `when saving fails, the page stays with my text and says so`() {
        open(gallicWar)
        compose.onNode(why).performTextInput("Do not lose me")
        waitForText("Save changes")
        SQLiteDatabase.openDatabase(compose.activity.getDatabasePath(ShelfDatabase.FILE_NAME).path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("CREATE TRIGGER no BEFORE UPDATE ON books BEGIN SELECT RAISE(ABORT, 'no'); END")
        }
        compose.onNodeWithText("Save changes").performClick()
        waitFor(hasText("That could not be saved", substring = true))
        compose.onNodeWithText("Do not lose me").assertExists()
        compose.onNodeWithText("Save changes").assertIsDisplayed()
    }

    @Test
    fun `a draft is stored while I type`() {
        open(gallicWar)
        compose.onNode(why).performTextInput("Before the crash")
        compose.waitUntil(5_000) { runBlocking { container.drafts.read() }?.why == "Before the crash" }
    }

    @Test
    fun `the page and its draft survive the screen being rebuilt`() {
        open(gallicWar)
        compose.onNode(why).performTextInput("Turned sideways")
        waitForText("Save changes")
        compose.activityRule.scenario.recreate()
        waitForText("Turned sideways")
        compose.onNodeWithText("Save changes").assertIsDisplayed()
    }

    @Test
    fun `a link opens in another app, and nonsense does not`() {
        open(gallicWar)
        val link = compose.onNode(hasContentDescription("Reel or post link") and hasSetTextAction())
        link.performTextInput("intent://evil")
        waitForText("Open")
        compose.onNodeWithText("Open").performScrollTo().performClick()
        waitForText("This link cannot be opened")
        assertNull(shadowOf(compose.activity).nextStartedActivity)
        link.performTextReplacement("instagram.com/reel/1")
        compose.onNodeWithText("Open").performClick()
        val started = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals("https://instagram.com/reel/1", started.dataString)
    }

    private val lantern = Book(
        title = "Lantern Street", author = "Mio Harada", category = "Comics", language = "English", isSeries = true,
        volumesOut = 14, volumes = listOf(1, 2, 3, 4, 5, 7, 8, 9).map { Volume(it, true) }, rating = 5,
        why = "Every chapter ends with someone eating noodles.",
    )

    private fun openLantern(): Book {
        waitForShelf()
        val english = runBlocking {
            container.books.add(lantern.copy(language = "Japanese", volumes = listOf(Volume(1, true))))
            container.books.add(lantern)
        }
        compose.runOnUiThread {
            androidx.lifecycle.ViewModelProvider(compose.activity, BookViewModel.Factory)[BookViewModel::class.java].open(english.id)
        }
        waitForText("8 of 14, missing 6")
        return english
    }

    private fun english() = runBlocking { container.books.books.first().single { it.language == "English" } }

    @Test
    fun `getting the next volume saves at once and can be undone`() {
        openLantern()
        compose.onNodeWithText("I got volume 6").performClick()
        waitForText("9 of 14")
        waitForText("Added Lantern Street, volume 6")
        compose.onNodeWithText("I got volume 10").assertIsDisplayed()
        assertEquals((1..9).toList(), english().ownedVolumes)
        compose.onNodeWithText("Undo").performClick()
        waitForText("8 of 14, missing 6")
        assertEquals(lantern.ownedVolumes, english().ownedVolumes)
    }

    @Test
    fun `ticking volumes and adding a new one is a draft`() {
        openLantern()
        compose.onNodeWithContentDescription("Volume 6").performClick()
        compose.onNodeWithContentDescription("Volume 9").performClick()
        compose.onNodeWithContentDescription("A new volume came out").performClick()
        waitForText("8 of 15")
        assertEquals(lantern.ownedVolumes, english().ownedVolumes)
        compose.onNodeWithText("Save changes").performClick()
        waitForShelf()
        assertEquals((1..8).toList(), english().ownedVolumes)
        assertEquals(15, english().volumesOut)
    }

    @Test
    fun `switching the language asks first when something is not saved`() {
        openLantern()
        compose.onNodeWithText("Japanese").performClick()
        waitForText("1 of 14")
        compose.onNodeWithContentDescription("Volume 2").performClick()
        waitForText("2 of 14")
        compose.onNodeWithText("English").performClick()
        compose.onNodeWithText("Save").performClick()
        waitForText("8 of 14, missing 6")
        assertEquals(
            listOf(1, 2),
            runBlocking { container.books.books.first().single { it.language == "Japanese" } }.ownedVolumes,
        )
    }

    private fun draw(name: String, book: Book, languages: List<Book> = listOf(book), dark: Boolean = false) {
        val actions = BookActions({}, {}, {}, {}, {}, {}, {}, {})
        compose.runOnUiThread {
            compose.activity.setContent {
                ShelfTheme(darkTheme = dark) { BookPageView(BookPage(book, BookForm(BookDraft.of(book)), languages), actions) }
            }
        }
        compose.savePicture(name)
    }

    private val emma = Book(
        6, "Emma", "Jane Austen", "Novels", "Classics", owned = true, rating = 4, why = "A friend said to start here.",
    )
    private val both = listOf(lantern.copy(id = 20), lantern.copy(id = 26, language = "Japanese"))

    @Test
    fun `draws a book`() = draw("book-light", emma)

    @Test
    fun `draws a book to buy in dark`() =
        draw("book-dark", emma.copy(owned = false, link = "https://www.instagram.com/reel/abc"), dark = true)

    @Test
    fun `draws a series`() = draw("series-page-light", both[0], both)

    @Test
    fun `a series with a cover shows it on its page`() {
        val file = File(compose.activity.filesDir, "covers/lantern.jpg").apply { parentFile!!.mkdirs() }
        file.writeBytes(coverPicture())
        val series = both[0].copy(coverPath = "covers/lantern.jpg")
        draw("series-page-cover", series, listOf(series, both[1]))
        val cover = compose.onNode(hasContentDescription("Lantern Street", substring = true)).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithText("Lantern Street").fetchSemanticsNode().boundsInRoot
        assertTrue("$cover $title", cover.width > 0 && title.left >= cover.right)
        Thread.sleep(500)
        compose.waitForIdle()
        compose.savePicture("series-page-cover")
    }

    @Test
    fun `draws a series in dark`() = draw("series-page-dark", both[0], both, dark = true)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `draws a book at 200 percent text`() = draw("book-large-text", emma)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `draws a series at 200 percent text`() = draw("series-page-large-text", both[0].copy(volumesOut = 112), both)
}
