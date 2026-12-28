package app.shelf.books.ui.add

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.MainActivity
import app.shelf.books.ShelfApplication
import app.shelf.books.TestApplication
import app.shelf.books.coverPicture
import app.shelf.books.data.starterBooks
import app.shelf.books.domain.Book
import app.shelf.books.domain.Volume
import app.shelf.books.domain.shelfKey
import app.shelf.books.lookup.Answer
import app.shelf.books.ui.savePicture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class AddPageTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    /** These tests are about Add, so the covers of the starter books must not get in the way. */
    @get:Rule(order = -2)
    val noStarterCovers = object : ExternalResource() {
        override fun before() = runBlocking {
            val app = ApplicationProvider.getApplicationContext<TestApplication>()
            starterBooks.forEach { app.container.preferences.addStarterCover(it.title) }
        }
    }

    private val container get() = (compose.activity.application as ShelfApplication).container

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(5_000) {
        compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForText(text: String) = waitFor(hasText(text))

    private fun waitUntilGone(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty()
    }

    private fun library() = runBlocking { container.books.books.first() }

    private fun stored(title: String) = library().single { it.title == title }

    private fun field(label: String) = compose.onNode(hasContentDescription(label) and hasSetTextAction())

    private fun type(label: String, text: String) {
        // The volumes appear a moment after the switch.
        waitFor(hasContentDescription(label) and hasSetTextAction())
        field(label).performScrollTo().performTextReplacement(text)
        compose.waitForIdle()
    }

    private fun press(text: String) {
        compose.onNode(hasText(text) and hasClickAction()).performClick()
        compose.waitForIdle()
    }

    private fun waitUntilEnabled(button: String) = compose.waitUntil(5_000) {
        runCatching { compose.onNodeWithText(button).assertIsEnabled() }.isSuccess
    }

    private fun save(button: String = "Save book") {
        waitUntilEnabled(button)
        press(button)
    }

    private val series = Book(
        title = "Akira",
        author = "Katsuhiro Otomo",
        category = "Manga",
        language = "English",
        isSeries = true,
        volumesOut = 6,
        volumes = listOf(Volume(1, owned = true)),
    )

    @Before
    fun openAdd() {
        waitForText("My books")
        press("Add")
        compose.onNodeWithText("Add a book").assertIsDisplayed()
    }

    @Test
    fun `a title is enough, and the book lands on the shelf`() {
        compose.savePicture("add-empty")
        type("Title", "Solaris")
        save()
        waitForText("Saved to Unsorted")
        compose.onNodeWithText("Shelf").assertIsSelected()
        assertFalse(stored("Solaris").isOwned)
        waitFor(hasContentDescription("Solaris, to buy"))
        // Unsorted is the last shelf, so the list has scrolled down to it.
        compose.onNode(hasContentDescription("Solaris, to buy") and hasClickAction()).assertIsDisplayed()
        compose.savePicture("add-landed")
        assertNull(runBlocking { container.drafts.readNew() })
    }

    @Test
    fun `everything I fill in is stored`() {
        type("Title", " Solaris ")
        press("I already have it")
        type("Why this book?", "The ocean")
        type("Reel or post link", "https://example.com/reel")
        type("Author", "Stanisław Lem")
        type("Category", "novels")
        type("Sub-category", "Science fiction")
        type("Language", "Polish")
        save()
        waitForText("Saved to Novels")
        val book = stored("Solaris")
        assertTrue(book.owned)
        assertEquals(
            listOf("The ocean", "https://example.com/reel", "Stanisław Lem", "Novels", "Science fiction", "Polish"),
            listOf(book.why, book.link, book.author, book.category, book.subCategory, book.language),
        )
    }

    @Test
    fun `a new shelf is announced, opened, and undone with the book`() {
        // The shelf was closed when it last had books.
        runBlocking { container.preferences.changeClosed { it + shelfKey("Comics") } }
        type("Title", "Watchmen")
        type("Category", "Comics")
        waitForText("This starts a new shelf")
        save()
        waitForText("New shelf: Comics")
        waitFor(hasContentDescription("Watchmen, to buy") and hasClickAction())
        press("Undo")
        compose.waitUntil(5_000) { library().none { it.title == "Watchmen" } }
        // What I typed is back on Add.
        press("Add")
        field("Category").assertTextEquals("Comics")
    }

    @Test
    fun `while a title is typed, only cancel, back and save leave the page`() {
        type("Title", "Solaris")
        compose.onNodeWithText("Search").assertDoesNotExist()
        compose.onRoot().performTouchInput { swipeRight() }
        compose.onNodeWithText("Add a book").assertIsDisplayed()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithText("Shelf").assertIsSelected()
        press("Add")
        field("Title").assertTextEquals("Solaris")

        press("Cancel")
        compose.onNodeWithText("Shelf").assertIsSelected()
        waitForText("What you typed was cleared")
        press("Undo")
        press("Add")
        field("Title").assertTextEquals("Solaris")
        assertEquals(26, library().size)
    }

    @Test
    fun `back leaves the keyboard its turn`() {
        fun keyboard(open: Boolean) {
            compose.runOnUiThread {
                val height = if (open) 600 else 0
                val insets = WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, height))
                    .setVisible(WindowInsetsCompat.Type.ime(), open)
                    .build()
                ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets)
            }
            compose.waitForIdle()
        }
        fun takesBack() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.hasEnabledCallbacks() }

        type("Title", "Solaris")
        assertTrue(takesBack())
        keyboard(open = true)
        assertFalse(takesBack())
        keyboard(open = false)
        assertTrue(takesBack())
    }

    @Test
    fun `what I type is stored at once, and survives the screen being rebuilt`() {
        type("Why this book?", "A reel about Mars")
        type("Title", "Red Mars")
        compose.waitUntil(5_000) {
            runBlocking { container.drafts.readNew() }?.let { it.title == "Red Mars" && it.why == "A reel about Mars" } == true
        }
        compose.activityRule.scenario.recreate()
        waitForText("Red Mars")
        compose.onNodeWithText("Save book").assertIsDisplayed()
    }

    @Test
    fun `a book I own is blocked until it is a gift, and a bought gift leaves the list`() {
        runBlocking { container.books.save(stored("Emma").copy(owned = true)) }
        type("Title", "emma")
        waitForText("You already own this")
        compose.onNodeWithText("Save book").assertIsNotEnabled()
        compose.waitForIdle()
        compose.savePicture("add-owned")
        press("It’s a gift for someone")
        waitForText("Saving as a gift")
        save()
        waitForText("Saved to Novels")
        assertEquals(listOf(false, true), library().filter { it.title.equals("emma", true) }.map { it.isGift }.sorted())

        val spoken = "emma, Jane Austen, gift to buy"
        waitFor(hasContentDescription(spoken) and hasClickAction())
        compose.waitForIdle()
        compose.onNode(hasContentDescription(spoken) and hasClickAction()).performClick()
        waitForText("I bought the gift")
        press("I bought the gift")
        waitForText("Gift bought, off your list")
        assertTrue(library().single { it.title.equals("emma", true) }.owned)
        press("Undo")
        compose.waitUntil(5_000) { library().any { it.isGift } }
    }

    @Test
    fun `a book on my list becomes mine instead of a second one`() {
        type("Title", "Emma")
        waitForText("You already saved this to buy")
        compose.onNodeWithText("Save book").assertIsNotEnabled()
        press("I already have it")
        waitForText("Saving marks it as yours.")
        save()
        waitForText("Emma is yours now")
        assertTrue(stored("Emma").owned)
        press("Undo")
        compose.waitUntil(5_000) { !stored("Emma").owned }
        assertEquals(26, library().size)
    }

    @Test
    fun `the shelf is filled in for a known title, but never over my own words`() {
        type("Title", "Dracula")
        waitFor(hasContentDescription("Sub-category") and hasText("Gothic"))
        type("Title", "Dracula Untold")
        // An empty field shows its hint.
        waitFor(hasContentDescription("Sub-category") and hasText("Optional"))
        type("Category", "Films")
        type("Title", "Dracula")
        waitFor(hasContentDescription("Sub-category") and hasText("Gothic"))
        field("Category").assertTextEquals("Films")
    }

    @Test
    fun `a series is stored with its volumes`() {
        type("Title", "Moon Courier")
        type("Category", "Manga")
        waitForText("Save series")
        type("Volumes I have", "1-5, x")
        waitFor(hasText("Write volumes as numbers, like 1-5, 7.", substring = true))
        compose.onNodeWithText("Save series").assertIsNotEnabled()
        type("Volumes I have", "1 – 5, 7")
        waitUntilGone("Write volumes as numbers, like 1-5, 7. Leave it empty if you have none yet.")
        type("Out so far", "12")
        compose.savePicture("add-series")
        type("Out so far", "many")
        waitForText("Write one number, like 12.")
        type("Volumes I have", "x")
        compose.savePicture("add-mistakes")
        type("Volumes I have", "1 – 5, 7")
        type("Out so far", "12")
        save("Save series")
        waitForText("New shelf: Manga")
        val book = stored("Moon Courier")
        assertEquals(listOf(1, 2, 3, 4, 5, 7), book.ownedVolumes)
        assertEquals(12, book.volumesOut)
        compose.savePicture("add-series-landed")
    }

    @Test
    fun `an unfinished range is not called a mistake while I type it`() {
        type("Title", "Moon Courier")
        press("Series with volumes")
        type("Volumes I have", "1-")
        compose.onNode(hasText("Write volumes as numbers", substring = true)).assertDoesNotExist()
        field("Out so far").performClick()
        waitFor(hasText("Write volumes as numbers", substring = true))
    }

    @Test
    fun `a series I collect can be opened, or added in another language`() {
        runBlocking { container.books.add(series) }
        type("Title", "akira")
        waitForText("You already collect this in English")
        compose.onNodeWithText("Series with volumes").assertIsOn()
        compose.onNodeWithText("Save series").assertIsNotEnabled()
        compose.savePicture("add-collected")
        press("Open the series")
        waitForText("Remove")
        press("Back")
        waitUntilGone("Remove")
        field("Title").assertTextEquals("akira")

        type("Language", "Japanese")
        waitForText("It joins the series you have in Manga")
        save("Save series")
        waitForText("Saved to Manga")
        assertEquals(setOf("English", "Japanese"), library().filter { it.isSeries }.map { it.language }.toSet())
    }

    @Test
    fun `when saving fails, what I typed stays and it says so`() {
        type("Title", "Solaris")
        waitUntilEnabled("Save book")
        // Stands in for a phone whose storage does not work.
        val database = compose.activity.getDatabasePath("shelf.db")
        android.database.sqlite.SQLiteDatabase.openDatabase(database.path, null, 0).use {
            it.execSQL("CREATE TRIGGER broken BEFORE INSERT ON books BEGIN SELECT RAISE(ABORT, 'broken'); END")
        }
        press("Save book")
        waitFor(hasText("That could not be saved", substring = true))
        field("Title").assertTextEquals("Solaris")
        compose.onNodeWithText("Save book").assertIsEnabled()
        assertEquals(26, library().size)
    }

    @Test
    fun `the switch goes back to a single book`() {
        type("Title", "Solaris")
        press("Series with volumes")
        waitForText("Save series")
        compose.onNodeWithText("I already have it").assertDoesNotExist()
        press("Series with volumes")
        waitForText("Save book")
        compose.onNodeWithText("I already have it").assertIsOff()
    }

    @Test
    @Config(qualifiers = "+night")
    fun `draws in dark`() {
        type("Title", "Emma")
        waitForText("You already saved this to buy")
        compose.savePicture("add-dark")
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `works on a small phone at 200 percent text`() {
        type("Title", "Moon Courier")
        press("Series with volumes")
        type("Volumes I have", "1-5, x")
        compose.savePicture("add-large-text")
        type("Volumes I have", "1-5")
        save("Save series")
        waitForText("Saved to Unsorted")
        assertEquals(5, stored("Moon Courier").ownedVolumes.size)
    }

    private val web get() = (compose.activity.application as TestApplication).web

    private val solaris = """{"docs": [{"title": "Solaris", "author_name": ["Stanisław Lem"], "first_publish_year": 1961,
        "cover_i": 77, "number_of_pages_median": 204, "subject": ["Science fiction", "Fiction"]}]}"""

    @Test
    fun `a suggestion I pick fills in the rest, and the cover follows`() {
        web.answer = { if ("/b/id/77-" in it) Answer(200, coverPicture()) else Answer(200, solaris.toByteArray()) }
        type("Title", "solari")
        waitForText("Stanisław Lem, 1961")
        compose.savePicture("add-suggestion")
        press("Stanisław Lem, 1961")
        waitForText("Found: Stanisław Lem")
        field("Title").assertTextEquals("Solaris")
        waitFor(hasContentDescription("Sub-category") and hasText("Science fiction"))
        field("Category").assertTextEquals("Novels")
        press("I already have it")
        save()
        waitForText("Saved to Novels")
        compose.waitUntil(5_000) { stored("Solaris").coverPath != null }
        assertEquals("Stanisław Lem" to 204, stored("Solaris").run { author to pageCount })
        assertEquals("one question, one picture", 2, web.asked.size)
        waitFor(hasContentDescription("Solaris, Stanisław Lem, owned") and hasClickAction())
        compose.savePicture("add-with-cover")
    }

    @Test
    fun `nothing is taken over by itself, and no answer is no problem`() {
        web.answer = { Answer(200, solaris.toByteArray()) }
        type("Title", "Solaris")
        waitForText("Stanisław Lem, 1961")
        waitFor(hasContentDescription("Author") and hasText("Optional"))
        web.answer = { throw IOException("No connection") }
        type("Title", "Solaris II")
        waitForText("Open Library did not answer. You can fill it in yourself.")
        save()
        waitForText("Saved to Unsorted")
        assertEquals("", stored("Solaris II").author)
    }

    @Test
    fun `a book I have is not looked up`() {
        type("Title", "Emma")
        waitForText("You already saved this to buy")
        Thread.sleep(300)
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        assertEquals(emptyList<String>(), web.asked.toList())
    }

    @Test
    fun `typing goes to the field without losing letters`() {
        field("Title").performTextInput("Em")
        field("Title").performTextInput("ma")
        waitForText("You already saved this to buy")
        field("Title").assertTextEquals("Emma")
    }
}
