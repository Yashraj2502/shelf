package app.shelf.books.ui

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.MainActivity
import app.shelf.books.ui.book.BookViewModel
import app.shelf.books.ui.settings.SettingsViewModel
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class TabsTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitForTheLibrary() = compose.waitUntil(5_000) {
        compose.onAllNodesWithText("My books").fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitFor(what: SemanticsMatcher) = compose.waitUntil(5_000) { compose.onAllNodes(what).fetchSemanticsNodes().isNotEmpty() }

    private fun assertOn(tab: String, heading: String) {
        compose.onNodeWithText(tab).assertIsSelected()
        compose.onNodeWithText(heading).assertIsDisplayed()
    }

    @Test
    fun `starts on the shelf`() {
        assertOn("Shelf", "My books")
        compose.onNodeWithText("Do I have it?").assertIsNotDisplayed()
    }

    @Test
    fun `the pill switches tabs`() {
        compose.onNodeWithText("Search").performClick()
        assertOn("Search", "Do I have it?")
        compose.onNodeWithText("Add").performClick()
        assertOn("Add", "Add a book")
    }

    @Test
    fun `swiping moves one tab at a time and stops at the ends`() {
        compose.onRoot().performTouchInput { swipeLeft() }
        assertOn("Add", "Add a book")
        compose.onRoot().performTouchInput { swipeLeft() }
        assertOn("Search", "Do I have it?")
        compose.onRoot().performTouchInput { swipeLeft() }
        assertOn("Search", "Do I have it?")
        compose.onRoot().performTouchInput { swipeRight() }
        assertOn("Add", "Add a book")
    }

    @Test
    fun `the tab survives the screen being rebuilt`() {
        compose.onNodeWithText("Search").performClick()
        compose.waitForIdle()
        compose.activityRule.scenario.recreate()
        assertOn("Search", "Do I have it?")
    }

    @Test
    fun `draws in light`() = compose.savePicture("tabs-light")

    @Test
    @Config(qualifiers = "+night")
    fun `draws in dark`() = compose.savePicture("tabs-dark")

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `labels fit a small phone at 200 percent text`() {
        listOf("Shelf", "Add", "Search").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.savePicture("tabs-large-text")
    }

    @Test
    fun `the hop after a save is not hidden behind the page`() {
        val book = onShelf("The Gallic War, Julius Caesar, to buy")
        waitFor(book)
        compose.onNode(book).performClick()
        waitFor(hasText("Remove"))
        compose.onNode(hasContentDescription("Why I want it") and hasSetTextAction()).performTextInput("Short.")
        waitFor(hasText("Save changes"))
        val pages = ViewModelProvider(compose.activity)[BookViewModel::class]
        compose.mainClock.autoAdvance = false
        compose.onNode(hasText("Save changes")).performClick()
        // The order counts: on the shelf, then up, then down again.
        val heights = mutableListOf<Float>()
        repeat(200) {
            compose.mainClock.advanceTimeBy(16)
            Thread.sleep(3)
            ShadowLooper.shadowMainLooper().idle()
            val seen = compose.onAllNodes(book and hasClickAction()).fetchSemanticsNodes().map { it.boundsInRoot.top }
            if (pages.page == null) heights += seen
        }
        val top = heights.min()
        assertTrue("$heights", heights.first() > top + 20 && heights.last() == heights.first())
    }

    @Test
    fun `TalkBack does not read Settings behind the page of a book`() {
        val book = onShelf("The Gallic War, Julius Caesar, to buy")
        waitFor(book)
        compose.onNode(book).performClick()
        waitFor(hasText("Remove"))
        compose.onNode(hasContentDescription("Why I want it") and hasSetTextAction()).performTextInput("Short.")
        waitFor(hasText("Save changes"))
        // As when I tap the reminder: the page first asks about my changes, and Settings waits behind it.
        compose.runOnUiThread {
            ViewModelProvider(compose.activity)[SettingsViewModel::class].open()
            ViewModelProvider(compose.activity)[BookViewModel::class].leave()
        }
        waitFor(hasText("You have unsaved changes"))
        compose.onNodeWithText("Dark mode").assertDoesNotExist()
        compose.onNodeWithText("Discard").performClick()
        waitFor(hasText("Dark mode"))
    }
}
