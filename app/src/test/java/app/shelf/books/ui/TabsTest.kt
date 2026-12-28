package app.shelf.books.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class TabsTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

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
    fun `draws in light`() = picture("tabs-light")

    @Test
    @Config(qualifiers = "+night")
    fun `draws in dark`() = picture("tabs-dark")

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `labels fit a small phone at 200 percent text`() {
        listOf("Shelf", "Add", "Search").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        picture("tabs-large-text")
    }

    /** Saves what was drawn in app/build/pictures, to look at by eye. */
    private fun picture(name: String) {
        val file = File("build/pictures/$name.png").apply { parentFile!!.mkdirs() }
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
