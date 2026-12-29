package app.shelf.books.ui.shelf

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.MainActivity
import app.shelf.books.ShelfApplication
import app.shelf.books.domain.Book
import app.shelf.books.domain.MAX_VOLUME
import app.shelf.books.domain.Volume
import app.shelf.books.domain.arrangeShelves
import app.shelf.books.ui.book.Landing
import app.shelf.books.ui.onShelf
import app.shelf.books.ui.savePicture
import app.shelf.books.ui.theme.ShelfTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        compose.onAllNodes(onShelf(spoken)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitUntilGone(spoken: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(onShelf(spoken)).fetchSemanticsNodes().isEmpty()
    }

    private val history = "The Gallic War, Julius Caesar, to buy"

    @Test
    fun `the starter books stand on the shelf`() {
        waitForText("History")
        compose.onNode(onShelf(history)).assertIsDisplayed()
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
        compose.onNode(onShelf(history)).assertDoesNotExist()
        compose.onNodeWithText("History").performClick()
        waitForBook(history)
    }

    @Test
    fun `one button closes and opens everything`() {
        waitForText("History")
        compose.onNode(onShelf("Close all shelves")).performClick()
        waitForBook("Open all shelves")
        waitUntilGone(history)
        compose.onNodeWithText("Strategy").assertIsDisplayed()
        compose.savePicture("shelf-closed")
        compose.onNode(onShelf("Open all shelves")).performClick()
        waitForBook(history)
    }

    @Test
    fun `switches between spines and covers`() {
        waitForText("History")
        compose.onNodeWithText("Covers").performClick()
        waitForText("Spines")
        compose.onNode(onShelf(history)).assertIsDisplayed()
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
            compose.onAllNodes(onShelf("Atlas", substring = true)).onFirst()
                .performTouchInput { swipeLeft(startX = centerX, endX = centerX - 900f) }
            compose.waitForIdle()
        }
        compose.onNode(onShelf("Atlas 9, to buy")).assertIsDisplayed()
        compose.onNodeWithText("Shelf").assertIsSelected()
        repeat(6) {
            compose.onAllNodes(onShelf("Atlas", substring = true)).onFirst()
                .performTouchInput { swipeRight(startX = centerX, endX = centerX + 900f) }
            compose.waitForIdle()
        }
        compose.onNodeWithText("Shelf").assertIsSelected()

        // A row that fits has nothing to scroll, so there the swipe changes the tab.
        compose.onNode(onShelf(history)).performTouchInput { swipeLeft(startX = centerX, endX = centerX - 600f) }
        compose.waitForIdle()
        compose.onNodeWithText("Add").assertIsSelected()
    }

    private fun owned(vararg numbers: Int) = numbers.map { Volume(it, owned = true) }

    /** The series of the design, only in this test. */
    private val series = listOf(
        Book(21, "Iron Tide", "Kaito Mori", "Manga", "Adventure", isSeries = true, volumesOut = 5, volumes = owned(1, 2, 3, 4, 5), why = "Short series, complete set."),
        Book(22, "The Quiet Swordsmith", "Ren Okabe", "Manga", "Adventure", isSeries = true, volumesOut = 22, volumes = owned(1, 2, 3), why = "Found volume 1 at a book fair."),
        Book(20, "Lantern Street", "Mio Harada", "Manga", "Slice of life", "English", isSeries = true, volumesOut = 14, volumes = owned(1, 2, 3, 4, 5, 7, 8, 9)),
        Book(26, "Lantern Street", "Mio Harada", "Manga", "Slice of life", "Japanese", isSeries = true, volumesOut = 14, volumes = owned(1, 2, 3)),
        Book(40, "Long Runner", "", "Manga", "Slice of life", isSeries = true, volumesOut = 112, volumes = (1..110).filter { it % 9 != 0 }.map { Volume(it, owned = true) }),
        Book(41, "Not Started", "", "Manga", "Slice of life", isSeries = true, volumesOut = 8),
    )

    @Test
    fun `series are read out with their gaps`() {
        drawSample("series-light", books = series)
        compose.onNode(onShelf("Lantern Street, English, 8 of 14 volumes, missing 6")).assertIsDisplayed()
        compose.onNode(onShelf("Lantern Street, Japanese, 3 of 14 volumes")).assertIsDisplayed()
        compose.onNode(onShelf("Iron Tide, 5 of 5 volumes")).assertIsDisplayed()
        compose.onNodeWithText("EN 8 of 14, JA 3 of 14").assertIsDisplayed()
        compose.onNodeWithText("3 of 22").assertIsDisplayed()
        compose.onNodeWithText("Found volume 1 at a book fair.").assertIsDisplayed()
    }

    @Test
    fun `draws series in dark, scrolled down`() = drawSample("series-dark", dark = true, books = series, start = 6)

    @Test
    fun `draws series as covers`() = drawSample("series-covers", covers = true, books = series)

    @Test
    fun `draws closed series`() = drawSample(
        "series-closed", books = series, closed = setOf("manga\nadventure\nirontide", "manga\nslice of life"),
    )

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `draws series at 200 percent text`() = drawSample("series-large-text", books = series, start = 6)

    @Test
    fun `a series closes by itself and a wide one keeps the swipe`() {
        waitForText("History")
        val books = (compose.activity.application as ShelfApplication).container.books
        runBlocking {
            books.add(series[4].copy(id = 0, category = "Comics", subCategory = ""))
            books.add(series[0].copy(id = 0, category = "Comics", subCategory = ""))
        }
        val tide = "Iron Tide, 5 of 5 volumes"
        waitForBook(tide)
        // The new shelf stands above History, where the list had stopped.
        compose.onRoot().performTouchInput { swipeDown(startY = centerY, endY = bottom) }
        compose.onNode(onShelf(tide)).assertIsDisplayed()
        val long = compose.onNode(onShelf("Long Runner", substring = true)).assertIsDisplayed()
        val width = compose.onRoot().fetchSemanticsNode().size.width
        fun end() = long.fetchSemanticsNode().let { it.positionInRoot.x + it.size.width }
        assertTrue("wider than the screen", end() > width)
        val middle = long.fetchSemanticsNode().boundsInRoot.center.y
        repeat(20) {
            compose.onRoot().performTouchInput { swipe(Offset(width - 50f, middle), Offset(50f, middle)) }
            compose.waitForIdle()
        }
        assertTrue("scrolled to its end, but the row ends at ${end()}", end() <= width)
        compose.onNodeWithText("Shelf").assertIsSelected()
        compose.onNodeWithText("Iron Tide").performClick()
        waitUntilGone(tide)
        compose.onNode(onShelf("Long Runner", substring = true)).assertIsDisplayed()
        compose.savePicture("series-in-app")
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

    private fun drawSample(
        name: String,
        dark: Boolean = false,
        covers: Boolean = false,
        books: List<Book> = sample,
        closed: Set<String> = emptySet(),
        start: Int = 0,
        letters: Boolean = false,
        lost: Boolean = false,
    ) {
        val state = ShelfState(arrangeShelves(books), closed, covers, letters, lost)
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                ShelfTheme(darkTheme = dark) {
                    Box(
                        Modifier.background(ShelfTheme.colors.background),
                    ) {
                        ShelfContent(state, rememberLazyListState(start), {}, {}, {})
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
    fun `the letters jump to a category`() {
        val many = ('A'..'Z').map { Book(id = it.code.toLong(), title = "Book $it", category = "$it books", owned = true) }
        drawSample("letters-many", books = many + series, letters = true)
        compose.onNodeWithText("T books").assertDoesNotExist()
        compose.onNode(hasContentDescription("Jump to T")).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithText("T books").assertIsDisplayed()
    }

    @Test
    fun `a damaged library is not passed off as an empty one`() {
        drawSample("lost", books = emptyList(), lost = true)
        compose.onNodeWithText("restore your last backup", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the letters stand beside the books`() = drawSample("letters-few", books = series, letters = true)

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

    @Test
    @Config(qualifiers = "w411dp-h914dp-xxxhdpi")
    fun `the longest series that is allowed can be drawn`() {
        val volumes = (1..MAX_VOLUME).map { Volume(it, owned = true) }
        val endless = Book(1, "Endless", category = "All", isSeries = true, volumesOut = MAX_VOLUME, volumes = volumes)
        val state = ShelfState(arrangeShelves(listOf(endless)), emptySet(), covers = false)
        compose.activity.runOnUiThread {
            compose.activity.setContent { ShelfTheme { ShelfContent(state, rememberLazyListState(), {}, {}, {}) } }
        }
        compose.onNodeWithText("Endless", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a series in hundreds of languages can be drawn`() {
        val endless = (1..400L).map {
            Book(it, "Endless", category = "All", language = "L$it", isSeries = true, volumesOut = MAX_VOLUME, volumes = listOf(Volume(MAX_VOLUME, true)))
        }
        val state = ShelfState(arrangeShelves(endless), emptySet(), covers = false)
        compose.activity.runOnUiThread {
            compose.activity.setContent { ShelfTheme { ShelfContent(state, rememberLazyListState(), {}, {}, {}) } }
        }
        compose.onNodeWithText("Endless", substring = true).assertIsDisplayed()
    }

    @Test
    fun `turning the phone keeps the place among the covers`() {
        val many = (100..160).map { Book(id = it.toLong(), title = "Book $it", category = "All", owned = true) }
        val state = ShelfState(arrangeShelves(many), emptySet(), covers = true)
        var width by mutableStateOf(390.dp)
        lateinit var list: LazyListState
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                ShelfTheme {
                    list = rememberLazyListState()
                    Box(Modifier.requiredWidth(width)) { ShelfContent(state, list, {}, {}, {}) }
                }
            }
        }
        compose.waitForIdle()
        compose.runOnUiThread { runBlocking { list.scrollToItem(11) } }
        compose.waitForIdle()
        // The heading is the first item, so this is the eleventh row of three.
        compose.onNode(onShelf("Book 130, owned")).assertIsDisplayed()
        width = 800.dp
        compose.waitForIdle()
        assertEquals("six in a row", 1 + 30 / 6, list.firstVisibleItemIndex)
        width = 390.dp
        compose.waitForIdle()
        assertEquals(11, list.firstVisibleItemIndex)
    }

    private val twoLanguages = listOf(41L to "English", 42L to "Japanese").map { (id, language) ->
        Book(id, "Wide", category = "All", language = language, isSeries = true, volumesOut = 40, volumes = (1..40).map { Volume(it, true) }, updatedAt = 9)
    }

    /** Where the book with this description has been, from the moment it lands. */
    private fun land(spoken: SemanticsMatcher, covers: Boolean): List<Rect> {
        val state = ShelfState(arrangeShelves(twoLanguages), emptySet(), covers)
        var landing by mutableStateOf<Landing?>(null)
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                ShelfTheme { ShelfContent(state, rememberLazyListState(), {}, {}, {}, landing = landing, onLanded = { landing = null }) }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        landing = Landing(42, 9)
        return (0..80).map {
            compose.mainClock.advanceTimeBy(16)
            // Further along a wide row it is not there until the row has moved.
            compose.onAllNodes(spoken).fetchSemanticsNodes().singleOrNull()?.boundsInRoot
        }.filterNotNull()
    }

    @Test
    fun `the second language in a wide row comes into view and hops`() {
        val places = land(onShelf("Wide, Japanese", substring = true), covers = false)
        val screen = compose.onRoot().fetchSemanticsNode().size.width
        assertTrue("$places", places.last().left < screen / 2 && places.last().width > 0)
        assertTrue("$places", places.minOf { it.bottom } < places.last().bottom - 20)
    }

    @Test
    fun `the cover of a series hops for its second language too`() {
        val places = land(onShelf("Wide", substring = true) and hasClickAction() and hasContentDescription("Japanese", substring = true), covers = true)
        assertTrue("$places", places.minOf { it.top } < places.last().top - 20)
    }
}
