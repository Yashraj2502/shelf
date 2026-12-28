package app.shelf.books.ui.scan

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.MainActivity
import app.shelf.books.TestApplication
import app.shelf.books.domain.Book
import app.shelf.books.domain.Volume
import app.shelf.books.lookup.Answer
import app.shelf.books.ui.savePicture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The computer has no camera, so these tests type the ISBN or hand over what the camera would have read. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class ScanPageTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = compose.activity.application as TestApplication
    private val container get() = app.container
    private val scan get() = ViewModelProvider(compose.activity)[ScanViewModel::class]

    private val emma = "9780141439587"
    private val akira = "9781935429005"

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(5_000) {
        compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForText(text: String) = waitFor(hasText(text))

    private fun waitUntilGone(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty()
    }

    private fun press(text: String) {
        compose.onNode(hasText(text) and hasClickAction()).performClick()
        compose.waitForIdle()
    }

    private fun library() = runBlocking { container.books.books.first() }

    private fun stored(title: String) = library().single { it.title == title }

    private fun add(book: Book) = runBlocking { container.books.add(book) }

    /** Two pictures in a row, as one alone does not count. */
    private fun show(vararg barcodes: String) {
        compose.runOnUiThread { repeat(2) { scan.seen(barcodes.toList()) } }
        compose.waitForIdle()
    }

    private fun typeIsbn(text: String) {
        if (compose.onAllNodes(hasText("Type the ISBN instead")).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("Type the ISBN instead").performScrollTo()
            press("Type the ISBN instead")
        }
        compose.onNode(hasContentDescription("ISBN") and hasSetTextAction()).performScrollTo().performTextReplacement(text)
        compose.onNodeWithText("Look it up").performScrollTo()
        press("Look it up")
    }

    private fun answerWith(title: String, author: String, subject: String) {
        app.web.answer = {
            when {
                "search.json?q=isbn:" in it ->
                    Answer(200, """{"docs": [{"title": "$title", "author_name": ["$author"], "subject": ["$subject"]}]}""".toByteArray())
                "/isbn/" in it -> Answer(200, """{"title": "$title", "languages": [{"key": "/languages/eng"}]}""".toByteArray())
                else -> Answer(404)
            }
        }
    }

    @Before
    fun openScan() {
        waitForText("My books")
        press("Add")
        compose.onNodeWithText("Scan barcode").performScrollTo()
        compose.savePicture("add-with-scan")
        press("Scan barcode")
        waitForText("Scan books")
    }

    @Test
    fun `a new book is added only after I confirm, and can be undone`() {
        answerWith("Solaris", "Stanisław Lem", "Science fiction")
        typeIsbn("978-0-15-602760-1")
        waitForText("Add to my shelf")
        compose.savePicture("scan-new")
        assertEquals(26, library().size)
        press("Add to my shelf")
        waitForText("Added to your shelf")
        assertEquals("9780156027601" to true, stored("Solaris").run { isbn to owned })
        press("Undo")
        waitUntilGone("Added to your shelf")
        assertEquals(26, library().size)
    }

    @Test
    fun `volumes are added one after another`() {
        answerWith("Akira, Vol. 1", "Katsuhiro Otomo", "manga")
        show(akira)
        waitForText("A new series. Goes to Manga.")
        press("I got volume 1")
        waitForText("Added volume 1 to your shelf")
        answerWith("Akira, Vol. 3", "Katsuhiro Otomo", "manga")
        show("9781935429043")
        waitForText("You don’t have volume 3")
        compose.savePicture("scan-volume")
        press("I got volume 3")
        waitForText("Added volume 3 to your shelf")
        assertEquals(listOf(Volume(1, true, akira), Volume(3, true, "9781935429043")), stored("Akira").volumes)
        press("Done")
        waitUntilGone("Scan books")
        compose.onNodeWithText("Shelf").assertIsSelected()
    }

    @Test
    fun `says so when I own it, without asking anyone`() {
        add(Book(title = "Mine", owned = true, isbn = emma))
        val asked = app.web.asked.size
        show("1929979004006", emma)
        waitForText("You already own this")
        compose.savePicture("scan-owned")
        assertEquals(asked, app.web.asked.size)
        press("Open it")
        waitForText("Remove")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitUntilGone("Remove")
        compose.onNodeWithText("Scan books").assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitUntilGone("Scan books")
    }

    @Test
    fun `a book from my list becomes mine`() {
        answerWith("Emma", "Jane Austen", "Fiction")
        show(emma)
        waitForText("This is on your list to buy")
        press("I bought it")
        waitForText("Added to your shelf")
        assertEquals(true to emma, stored("Emma").run { owned to isbn })
        press("Undo")
        waitUntilGone("Added to your shelf")
        assertEquals(false to null, stored("Emma").run { owned to isbn })
    }

    @Test
    fun `an unknown book can be typed in, and keeps its number`() {
        app.web.answer = { if ("search.json" in it) Answer(200, """{"docs": []}""".toByteArray()) else Answer(404) }
        show(emma)
        waitForText("Open Library does not know this book")
        press("Type it in yourself")
        waitUntilGone("Scan books")
        waitForText("Scanned: ISBN $emma")
        compose.onNode(hasContentDescription("Title") and hasSetTextAction()).performScrollTo().performTextReplacement("Zine")
        compose.waitUntil(5_000) { container.let { runBlocking { it.drafts.readNew() } }?.title == "Zine" }
        press("Save book")
        waitForText("Saved to Unsorted")
        assertEquals(true to emma, stored("Zine").run { owned to isbn })
    }

    @Test
    fun `I can correct what was found`() {
        answerWith("Akira, Vol. 1", "Katsuhiro Otomo", "manga")
        show(akira)
        waitForText("A new series. Goes to Manga.")
        press("Change something first")
        waitForText("Save series")
        compose.onNode(hasContentDescription("Volumes I have") and hasSetTextAction()).assertTextEquals("1")
        compose.onNode(hasContentDescription("Title") and hasSetTextAction()).assertTextEquals("Akira")
    }

    @Test
    fun `no answer can be tried again`() {
        show(emma)
        waitForText("Open Library did not answer")
        answerWith("Emma", "Jane Austen", "Fiction")
        press("Try again")
        waitForText("This is on your list to buy")
    }

    @Test
    fun `other barcodes and half numbers are explained`() {
        show("4006381333931")
        waitForText("That is not a book’s barcode. Look for one that starts with 978.")
        typeIsbn("97801")
        waitForText("That is not a complete ISBN. It has 10 or 13 digits.")
        assertNull(scan.scan)
    }

    @Test
    fun `one misread picture does not count`() {
        compose.runOnUiThread {
            scan.seen(listOf(emma))
            scan.seen(listOf(akira))
            scan.seen(emptyList())
        }
        compose.waitForIdle()
        assertNull(scan.scan)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `fits a small phone at 200 percent text`() {
        answerWith("Akira, Vol. 1", "Katsuhiro Otomo", "manga")
        show(akira)
        waitForText("A new series. Goes to Manga.")
        compose.savePicture("scan-large-text")
    }

    @Test
    @Config(qualifiers = "w844dp-h390dp-land-night-xhdpi")
    fun `fits sideways and in dark`() {
        answerWith("Akira, Vol. 1", "Katsuhiro Otomo", "manga")
        show(akira)
        waitForText("A new series. Goes to Manga.")
        compose.savePicture("scan-landscape")
    }
}
