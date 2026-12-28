package app.shelf.books.ui.search

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.MainActivity
import app.shelf.books.TestApplication
import app.shelf.books.domain.Book
import app.shelf.books.domain.Volume
import app.shelf.books.ui.inResults
import app.shelf.books.ui.savePicture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class SearchPageTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val container get() = (compose.activity.application as TestApplication).container

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(5_000) {
        compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForText(text: String) = waitFor(hasText(text))

    private fun waitUntilGone(matcher: SemanticsMatcher) = compose.waitUntil(5_000) {
        compose.onAllNodes(matcher).fetchSemanticsNodes().isEmpty()
    }

    private val query = hasContentDescription("Do I have it?") and hasSetTextAction()

    private fun type(text: String) {
        compose.onNode(query).performTextReplacement(text)
        compose.waitForIdle()
    }

    private fun press(text: String) {
        compose.onNode(hasText(text) and hasClickAction()).performClick()
        compose.waitForIdle()
    }

    private fun library() = runBlocking { container.books.books.first() }

    private fun lantern(language: String) = library().single { it.title == "Lantern Street" && it.language == language }

    private fun addLantern(language: String, owned: List<Int>) = runBlocking {
        container.books.add(
            Book(
                title = "Lantern Street", author = "Mio Harada", category = "Manga", language = language,
                isSeries = true, volumesOut = 14, volumes = owned.map { Volume(it, owned = true) },
            ),
        )
    }

    @Before
    fun openSearch() {
        waitForText("My books")
        press("Search")
        waitFor(hasContentDescription("Beyond Good and Evil, Friedrich Nietzsche, to buy") and inResults)
    }

    @Test
    fun `a volume I have in one language can be bought in the other, and undone`() {
        addLantern("English", listOf(1, 2, 3, 4, 5, 7, 8, 9))
        addLantern("Japanese", listOf(1, 2, 3))
        type("lantern 9")
        waitForText("You have 9 in English, not in Japanese")
        compose.onNodeWithText("English: 8 of 14, missing 6. Japanese: 3 of 14").assertIsDisplayed()
        waitFor(hasContentDescription("Lantern Street, English, 8 of 14 volumes, missing 6") and inResults)
        compose.savePicture("search-volume")
        press("I got volume 9 in Japanese")
        waitForText("You have volume 9 in English and Japanese")
        compose.savePicture("search-volume-owned")
        assertEquals(listOf(1, 2, 3, 9), lantern("Japanese").ownedVolumes)
        press("Undo")
        waitForText("You have 9 in English, not in Japanese")
        assertEquals(listOf(1, 2, 3), lantern("Japanese").ownedVolumes)
    }

    @Test
    fun `each language I lack has its own button`() {
        addLantern("English", listOf(1))
        addLantern("Japanese", listOf(1))
        type("lantern 6")
        waitForText("You don’t have volume 6")
        press("I got volume 6 in Japanese")
        waitForText("You have 6 in Japanese, not in English")
        assertEquals(listOf(1), lantern("English").ownedVolumes)
    }

    @Test
    fun `undo also takes back a volume that was not out yet`() {
        addLantern("", listOf(1))
        type("lantern 20")
        waitForText("Lantern Street: 1 of 14")
        press("I got volume 20")
        waitForText("You have volume 20")
        assertEquals(20, lantern("").volumesOut)
        press("Undo")
        waitForText("You don’t have volume 20")
        assertEquals(14, lantern("").volumesOut)
    }

    @Test
    fun `a result opens its page, and closing it comes back here`() {
        type("bronte")
        waitUntilGone(hasContentDescription("Emma, Jane Austen, to buy") and inResults)
        compose.savePicture("search-author")
        compose.onNode(hasContentDescription("Jane Eyre, Charlotte Brontë, to buy") and inResults).performClick()
        waitForText("I bought it")
        press("Back")
        waitUntilGone(hasText("I bought it"))
        compose.onNodeWithText("Search").assertIsSelected()
        compose.onNode(query).assertTextEquals("bronte")
    }

    @Test
    fun `a missing book can be added with the title I typed`() {
        type("Solaris")
        waitForText("Not in your books")
        compose.savePicture("search-missing")
        press("Add this book")
        waitFor(hasContentDescription("Title") and hasText("Solaris"))
        waitForText("Save book")
        waitUntilGone(hasText("Search") and hasClickAction())
    }

    @Test
    fun `a book I had begun on Add is not overwritten`() {
        press("Add")
        compose.onNode(hasContentDescription("Title") and hasSetTextAction()).performTextReplacement("Walde")
        compose.waitForIdle()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        press("Search")
        type("Solaris")
        waitForText("Not in your books")
        press("Add this book")
        waitForText("Finish or cancel this book first")
        compose.onNode(hasContentDescription("Title") and hasSetTextAction()).assertTextEquals("Walde")
    }

    @Test
    fun `with everything bought there is nothing to add`() {
        library().forEach { runBlocking { container.books.remove(it.id) } }
        type("to buy")
        waitForText("There is nothing on your list to buy.")
        compose.onNodeWithText("Not in your books").assertDoesNotExist()
        type("")
        waitUntilGone(hasText("There is nothing on your list to buy."))
        compose.onNodeWithText("Not in your books").assertDoesNotExist()
    }

    @Test
    fun `the question survives the screen being rebuilt`() {
        type("bronte")
        compose.activityRule.scenario.recreate()
        waitFor(query and hasText("bronte"))
    }

    @Test
    @Config(qualifiers = "+night")
    fun `draws in dark`() {
        addLantern("English", listOf(1, 3))
        type("manga")
        waitFor(hasContentDescription("Lantern Street, English, 2 of 14 volumes, missing 2") and inResults)
        compose.savePicture("search-dark")
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `fits a small phone at 200 percent text`() {
        addLantern("English", listOf(1, 3))
        type("lantern 2")
        waitForText("You don’t have volume 2")
        compose.savePicture("search-large-text")
    }
}
