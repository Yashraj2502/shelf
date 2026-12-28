package app.shelf.books.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.MainActivity
import app.shelf.books.TestApplication
import app.shelf.books.domain.Book
import app.shelf.books.domain.Volume
import app.shelf.books.ui.book.BookViewModel
import app.shelf.books.ui.scan.ScanViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Everything to tap is large enough and has a name for TalkBack, on every page and on screens of every shape. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EveryPageTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val found = mutableListOf<String>()

    private val app get() = compose.activity.application as TestApplication

    private fun waitUntil(condition: () -> Boolean) = compose.waitUntil(5_000) {
        compose.waitForIdle()
        condition()
    }

    private fun waitFor(text: String) = waitUntil {
        compose.onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForGone(text: String) = waitUntil {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty()
    }

    private fun tap(text: String) = compose.onAllNodes((hasText(text) or hasContentDescription(text)) and hasClickAction()).onFirst().performClick()

    private fun check(shape: String, page: String) {
        compose.waitForIdle()
        compose.savePicture("every/$shape-$page")
        val density = compose.density.density
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        var looked = 0
        for (node in compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()) {
            val seen = node.boundsInRoot
            if (seen.width <= 0f || seen.height <= 0f || seen.right <= root.left || seen.left >= root.right) continue
            looked++
            val name = name(node)
            if (name.isBlank()) found += "$shape $page: no name at $seen"
            // The size as drawn. Android stretches small targets, but then neighbours share the room.
            // With the gap beside it, something 44 dp wide has 48 dp to hit.
            val width = node.size.width / density
            val height = node.size.height / density
            if (width < 44f || height < 44f) {
                found += "$shape $page: '$name' ${width.toInt()} x ${height.toInt()}"
            }
        }
        if (looked < 2) found += "$shape $page: only $looked things to tap, so this test sees nothing"
    }

    private fun name(node: SemanticsNode): String {
        val own = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            listOfNotNull(node.config.getOrNull(SemanticsActions.OnClick)?.label)
        return own.joinToString(" ")
    }

    private fun sweep(shape: String) {
        val series = runBlocking {
            app.container.books.add(
                Book(
                    title = "Lantern Street", category = "Manga", language = "English", isSeries = true, volumesOut = 9,
                    volumes = listOf(1, 2, 4, 5).map { Volume(it, true) },
                ),
            )
        }
        waitFor("My books")
        check(shape, "shelf")
        tap("Covers")
        waitFor("Spines")
        check(shape, "covers")
        tap("Settings")
        waitFor("Dark mode")
        check(shape, "settings")
        tap("Back")
        waitForGone("Dark mode")

        val pages = ViewModelProvider(compose.activity)[BookViewModel::class]
        val single = runBlocking { app.container.books.books.first() }.first { it.title == "Emma" }
        for ((page, id) in listOf("book" to single.id, "series" to series.id)) {
            compose.runOnUiThread { pages.open(id) }
            waitUntil { pages.page?.book?.id == id }
            check(shape, page)
            compose.runOnUiThread { pages.leave() }
            waitUntil { pages.page == null }
        }

        tap("Add")
        waitFor("Add a book")
        check(shape, "add")
        tap("Search")
        waitFor("Do I have it?")
        check(shape, "search")
        compose.runOnUiThread { ViewModelProvider(compose.activity)[ScanViewModel::class].open() }
        check(shape, "scan")
        assertEquals("", found.joinToString("\n"))
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xhdpi")
    fun `on a phone`() = sweep("phone")

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `on a small phone at 200 percent text`() = sweep("small200")

    @Test
    @Config(qualifiers = "w844dp-h390dp-land-xhdpi")
    fun `in landscape`() = sweep("landscape")

    @Test
    @Config(qualifiers = "w1000dp-h800dp-xhdpi")
    fun `on a large screen`() = sweep("tablet")
}
