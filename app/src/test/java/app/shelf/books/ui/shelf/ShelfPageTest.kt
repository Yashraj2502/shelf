package app.shelf.books.ui.shelf

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.MainActivity
import app.shelf.books.ShelfApplication
import app.shelf.books.domain.Book
import app.shelf.books.domain.arrangeShelves
import app.shelf.books.ui.savePicture
import app.shelf.books.ui.theme.ShelfTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class ShelfPageTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForBook(spoken: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithContentDescription(spoken).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitUntilGone(spoken: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithContentDescription(spoken).fetchSemanticsNodes().isEmpty()
    }

    private val history = "The Gallic War, Julius Caesar, to buy"

    @Test
    fun `the starter books stand on the shelf`() {
        waitForText("History")
        compose.onNodeWithContentDescription(history).assertIsDisplayed()
        compose.onNodeWithText("Classics").assertIsDisplayed()
        compose.savePicture("shelf-fresh")
    }

    @Test
    fun `a category closes and opens, and stays closed after a restart`() {
        waitForText("History")
        compose.onNodeWithText("History").performClick()
        waitUntilGone(history)
        compose.activityRule.scenario.recreate()
        waitForText("History")
        compose.onNodeWithContentDescription(history).assertDoesNotExist()
        compose.onNodeWithText("History").performClick()
        waitForBook(history)
    }

    @Test
    fun `one button closes and opens everything`() {
        waitForText("History")
        compose.onNodeWithContentDescription("Close all shelves").performClick()
        waitForBook("Open all shelves")
        waitUntilGone(history)
        compose.onNodeWithText("Strategy").assertIsDisplayed()
        compose.savePicture("shelf-closed")
        compose.onNodeWithContentDescription("Open all shelves").performClick()
        waitForBook(history)
    }

    @Test
    fun `switches between spines and covers`() {
        waitForText("History")
        compose.onNodeWithText("Covers").performClick()
        waitForText("Spines")
        compose.onNodeWithContentDescription(history).assertIsDisplayed()
        compose.savePicture("covers-fresh")
    }

    @Test
    fun `a swipe on a wide row scrolls it and never changes the tab`() {
        waitForText("History")
        val books = (compose.activity.application as ShelfApplication).container.books
        runBlocking { for (i in 1..14) books.add(Book(title = "Atlas $i", category = "Atlases")) }
        waitForBook("Atlas 1, to buy")
        // Far more than the row is wide, in both directions.
        repeat(6) {
            compose.onAllNodesWithContentDescription("Atlas", substring = true).onFirst()
                .performTouchInput { swipeLeft(startX = centerX, endX = centerX - 900f) }
            compose.waitForIdle()
        }
        compose.onNodeWithContentDescription("Atlas 9, to buy").assertIsDisplayed()
        compose.onNodeWithText("Shelf").assertIsSelected()
        repeat(6) {
            compose.onAllNodesWithContentDescription("Atlas", substring = true).onFirst()
                .performTouchInput { swipeRight(startX = centerX, endX = centerX + 900f) }
            compose.waitForIdle()
        }
        compose.onNodeWithText("Shelf").assertIsSelected()

        // A row that fits has nothing to scroll, so there the swipe changes the tab.
        compose.onNodeWithContentDescription(history).performTouchInput { swipeLeft(startX = centerX, endX = centerX - 600f) }
        compose.waitForIdle()
        compose.onNodeWithText("Add").assertIsSelected()
    }

    /** The books of the design, only in this test, to compare the drawing with docs/design. */
    private val sample = listOf(
        Book(6, "Emma", "Jane Austen", "Novels", "Classics", owned = true, rating = 4, why = "A friend said to start here."),
        Book(8, "Great Expectations", "Charles Dickens", "Novels", "Classics", owned = true, rating = 4),
        Book(16, "Middlemarch", "George Eliot", "Novels", "Classics"),
        Book(18, "Moby-Dick", "Herman Melville", "Novels", "Classics"),
        Book(5, "Frankenstein", "Mary Shelley", "Novels", "Gothic", owned = true, rating = 5, why = "She wrote it at eighteen."),
        Book(7, "Dracula", "Bram Stoker", "Novels", "Gothic", owned = true),
        Book(9, "Jane Eyre", "Charlotte Brontë", "Novels", "Gothic", owned = true, rating = 5),
        Book(10, "Dubliners", "James Joyce", "Novels", "Modernist", owned = true, why = "Short stories."),
        Book(11, "The Trial", "Franz Kafka", "Novels", "Modernist", owned = true, rating = 3),
        Book(12, "On the Origin of Species", "Charles Darwin", "Science", owned = true, rating = 4),
        Book(13, "Opticks", "Isaac Newton", "Science", owned = true),
        Book(14, "Relativity", "Albert Einstein", "Science", owned = true),
        Book(30, "ノルウェイの森", "村上春樹", "Science", owned = true),
        Book(31, "Micrographia", "Robert Hooke", "Science", owned = true),
        Book(32, "Walden", "Henry David Thoreau", "Science", owned = true),
    )

    private fun drawSample(name: String, dark: Boolean = false, covers: Boolean = false) {
        val state = ShelfState(arrangeShelves(sample), closed = emptySet(), covers = covers)
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                ShelfTheme(darkTheme = dark) {
                    Box(
                        Modifier.background(ShelfTheme.colors.background),
                    ) {
                        ShelfContent(state, rememberLazyListState(), {}, {}, {})
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.savePicture(name)
    }

    @Test
    fun `draws the design in light`() = drawSample("shelf-light")

    @Test
    fun `draws the design in dark`() = drawSample("shelf-dark", dark = true)

    @Test
    fun `draws the design as covers`() = drawSample("shelf-covers", covers = true)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `draws on a small phone at 200 percent text`() = drawSample("shelf-large-text")

    @Test
    @Config(qualifiers = "w844dp-h390dp-land-xhdpi")
    fun `draws in landscape`() = drawSample("shelf-landscape")

    @Test
    @Config(qualifiers = "w844dp-h390dp-land-xhdpi")
    fun `draws covers in landscape`() = drawSample("shelf-covers-landscape", covers = true)
}
