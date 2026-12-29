package app.shelf.books.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.MainActivity
import app.shelf.books.TestApplication
import app.shelf.books.data.starterBooks
import app.shelf.books.domain.Book
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The phone lies on its side, and the keyboard takes half of what is left. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w844dp-h390dp-land-xhdpi")
class SidewaysTest {
    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule(order = 0)
    val noStarterCovers = object : ExternalResource() {
        override fun before() = runBlocking {
            val app = ApplicationProvider.getApplicationContext<TestApplication>()
            starterBooks.forEach { app.container.preferences.addStarterCover(it.title) }
        }
    }

    private val container get() = (compose.activity.application as TestApplication).container

    private fun isThere(what: SemanticsMatcher) = compose.onAllNodes(what).fetchSemanticsNodes().isNotEmpty()

    private fun until(condition: () -> Boolean) = compose.waitUntil(5_000) {
        compose.waitForIdle()
        condition()
    }

    private fun press(text: String) {
        until { isThere(hasText(text) and hasClickAction()) }
        compose.onNode(hasText(text) and hasClickAction()).performClick()
        compose.waitForIdle()
    }

    private fun openKeyboard() = keyboard(200)

    private fun closeKeyboard() = keyboard(0)

    private fun keyboard(height: Int) {
        compose.runOnUiThread {
            val px = (height * compose.activity.resources.displayMetrics.density).toInt()
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, px))
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 48, 0, 0))
                .setVisible(WindowInsetsCompat.Type.ime(), height > 0)
                .build()
            ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets)
        }
        compose.waitForIdle()
    }

    private val letter = SemanticsMatcher("a letter") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it.startsWith("Jump to ") }
    }

    @Test
    fun `typing works with the letters on`() {
        press("Shelf")
        runBlocking { container.preferences.setLetters(true) }
        until { isThere(letter) }
        press("Search")
        openKeyboard()
        compose.savePicture("sideways-search")
        press("Search")
    }

    @Test
    fun `letters too small to read are left out`() {
        press("Shelf")
        runBlocking {
            container.preferences.setLetters(true)
            for (c in 'A'..'C') container.books.add(Book(title = "Book $c", category = "$c shelf"))
        }
        until { compose.onAllNodes(letter).fetchSemanticsNodes().size == 7 }
        runBlocking { for (c in 'D'..'Z') container.books.add(Book(title = "Book $c", category = "$c shelf")) }
        until { !isThere(letter) }
        assertEquals(0, compose.onAllNodes(letter).fetchSemanticsNodes().size)
    }

    private fun heightOf(field: String): Float {
        val node = compose.onNode(hasContentDescription(field) and hasSetTextAction()).fetchSemanticsNode()
        return node.boundsInRoot.height / compose.density.density
    }

    @Test
    fun `the field I type in stays in sight on Add`() {
        press("Add")
        openKeyboard()
        compose.onNode(hasContentDescription("Title") and hasSetTextAction()).performClick()
        compose.onNode(hasContentDescription("Title") and hasSetTextAction()).performTextInput("Solaris")
        compose.waitForIdle()
        compose.savePicture("sideways-add")
        assertTrue("${heightOf("Title")} dp", heightOf("Title") >= 50f)
        closeKeyboard()
        compose.onNodeWithText("Save book").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsDisplayed()
    }

    @Test
    fun `the field I type in stays in sight on the page of a book`() {
        press("Shelf")
        until { isThere(onShelf("The Gallic War, Julius Caesar, to buy")) }
        compose.onNode(onShelf("The Gallic War, Julius Caesar, to buy")).performClick()
        until { isThere(hasText("Remove")) }
        openKeyboard()
        compose.onNode(hasContentDescription("Reel or post link") and hasSetTextAction()).performScrollTo().performClick()
        compose.onNode(hasContentDescription("Reel or post link") and hasSetTextAction()).performTextInput("a.example")
        compose.waitForIdle()
        compose.savePicture("sideways-book")
        assertTrue("${heightOf("Reel or post link")} dp", heightOf("Reel or post link") >= 50f)
        closeKeyboard()
        compose.onNodeWithText("Save changes").assertIsDisplayed()
    }

    @Test
    fun `the pill does not cover the question in Search`() {
        press("Search")
        openKeyboard()
        val field = compose.onNode(hasContentDescription("Do I have it?") and hasSetTextAction()).fetchSemanticsNode().boundsInRoot
        val pill = compose.onNode(hasText("Search") and hasClickAction()).fetchSemanticsNode().boundsInRoot
        assertFalse(field.overlaps(pill))
    }
}
