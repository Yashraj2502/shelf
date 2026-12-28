package app.shelf.books.ui.add

import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.shelf.books.MainActivity
import app.shelf.books.TestApplication
import app.shelf.books.domain.NewBook
import app.shelf.books.ui.savePicture
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class ShareTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<TestApplication>()
    private lateinit var scenario: ActivityScenario<MainActivity>

    private fun sharing(text: String, type: String = "text/plain") = Intent(Intent.ACTION_SEND)
        .setClass(app as Context, MainActivity::class.java)
        .setType(type)
        .putExtra(Intent.EXTRA_TEXT, text)

    private fun shareAgain(text: String) {
        scenario.onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, sharing(text)) }
        compose.waitForIdle()
    }

    private fun field(label: String) = compose.onNode(hasContentDescription(label) and hasSetTextAction())

    /** Without the hint that an empty field shows. */
    private fun typedIn(label: String) = field(label).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun waitForField(label: String, text: String) = compose.waitUntil(5_000) {
        compose.waitForIdle()
        typedIn(label) == text
    }

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @After
    fun close() = scenario.close()

    @Test
    fun `a shared link opens Add, and only once`() {
        scenario = ActivityScenario.launch(sharing("https://a.example/reel"))
        waitForField("Reel or post link", "https://a.example/reel")
        compose.onNode(hasText("Add") and hasClickAction()).assertIsSelected()
        assertEquals("", typedIn("Title"))
        compose.savePicture("add-shared")
        compose.onNodeWithText("Cancel").performClick()
        waitForField("Reel or post link", "")
        scenario.recreate()
        compose.waitForIdle()
        assertEquals("", typedIn("Reel or post link"))
    }

    @Test
    fun `what I had begun is kept, also after the app was closed`() {
        val begun = NewBook(title = "Red Mars", why = "Mars")
        runBlocking { app.container.drafts.putNew(begun) }
        scenario = ActivityScenario.launch(sharing("https://a.example/reel"))
        waitForText("Finish or cancel this book first, then share again")
        waitForField("Title", "Red Mars")
        assertEquals("", typedIn("Reel or post link"))
        assertEquals("Red Mars" to "Mars", runBlocking { app.container.drafts.readNew() }?.let { it.title to it.why })
    }

    @Test
    fun `sharing while the app is open, even with the scan page on top`() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText("My books")
        compose.onNode(hasText("Add") and hasClickAction()).performClick()
        compose.onNodeWithText("Scan barcode").performScrollTo().performClick()
        waitForText("Scan books")
        shareAgain("Sad books https://a.example/1")
        waitForField("Reel or post link", "https://a.example/1")
        waitForField("Why this book?", "Sad books")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Scan books")).fetchSemanticsNodes().isEmpty() }
        field("Title").performScrollTo().performTextReplacement("Red Mars")
        shareAgain("https://a.example/2")
        waitForText("Finish or cancel this book first, then share again")
        waitForField("Reel or post link", "https://a.example/1")
    }
}
