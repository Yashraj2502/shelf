package app.shelf.books.ui.settings

import android.app.UiModeManager
import android.net.Uri
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.MainActivity
import app.shelf.books.TestApplication
import app.shelf.books.domain.Book
import app.shelf.books.ui.savePicture
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class SettingsPageTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = compose.activity.application as TestApplication

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.waitForIdle()
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForGone(text: String) = compose.waitUntil(5_000) {
        compose.waitForIdle()
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty()
    }

    private fun books() = runBlocking { app.container.books.books.first() }

    private fun switch(name: String) = compose.onNode(hasText(name) and isToggleable())

    @Before
    fun openSettings() {
        waitForText("My books")
        compose.onNode(hasContentDescription("Settings")).performClick()
        waitForText("Dark mode")
    }

    @Test
    fun `the letters can be switched on, and back closes the page`() {
        compose.savePicture("settings")
        switch("Letters down the side").assertIsOff().performClick()
        compose.waitUntil(5_000) { runCatching { switch("Letters down the side").assertIsOn() }.isSuccess }
        compose.activityRule.scenario.recreate()
        waitForText("Dark mode")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Dark mode")).fetchSemanticsNodes().isEmpty() }
        compose.onNode(hasContentDescription("Jump to N")).assertExists()
    }

    @Test
    fun `saves a backup, and asks before it restores one`() {
        val model = ViewModelProvider(compose.activity)[SettingsViewModel::class]
        val file = Uri.fromFile(File(app.cacheDir, "out.zip"))
        compose.onNodeWithText("None yet").assertExists()
        compose.runOnUiThread { model.save(file) }
        waitForText("Backup saved")
        waitForGone("None yet")
        runBlocking { app.container.books.add(Book(title = "Later", owned = true)) }

        compose.runOnUiThread { model.read(file) }
        waitForText("Replace all books on this phone?")
        waitForText("On this phone now: 27 books, 1 of them yours.")
        waitForGone("Backup saved")
        compose.savePicture("settings-restore")
        compose.onNodeWithText("Cancel").performScrollTo().performClick()
        waitForText("Restore from a file")
        assertEquals(27, books().size)

        compose.runOnUiThread { model.read(file) }
        waitForText("Replace my books")
        compose.onNodeWithText("Replace my books").performScrollTo().performClick()
        waitForText("Your books are back")
        assertEquals(26, books().size)
        compose.onNodeWithText("Go back to before the last restore").performScrollTo()
        compose.savePicture("settings-restored")
        compose.onNodeWithText("Go back to before the last restore").performClick()
        waitForText("Replace my books")
        compose.onNodeWithText("Replace my books").performScrollTo().performClick()
        compose.waitUntil(5_000) { books().size == 27 }
    }

    @Test
    fun `says why a file was refused`() {
        val model = ViewModelProvider(compose.activity)[SettingsViewModel::class]
        val file = File(app.cacheDir, "photo.jpg").apply { writeText("hello") }
        compose.runOnUiThread { model.read(Uri.fromFile(file)) }
        waitForText("That file is not a Shelf backup. Nothing was changed.")
    }

    @Test
    fun `dark mode is asked of Android, which remembers it`() {
        switch("Dark mode").assertIsOff().performClick()
        compose.waitForIdle()
        val modes = app.getSystemService(UiModeManager::class.java)
        assertEquals(UiModeManager.MODE_NIGHT_YES, shadowOf(modes).applicationNightMode)
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-night-xhdpi")
    fun `the switch shows what the phone does`() {
        switch("Dark mode").assertIsOn()
        compose.onNodeWithText("Dark mode").performClick()
        val modes = app.getSystemService(UiModeManager::class.java)
        assertEquals(UiModeManager.MODE_NIGHT_NO, shadowOf(modes).applicationNightMode)
        compose.savePicture("settings-dark")
    }
}
