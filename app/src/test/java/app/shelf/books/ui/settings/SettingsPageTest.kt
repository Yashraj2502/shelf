package app.shelf.books.ui.settings

import android.app.UiModeManager
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.MainActivity
import app.shelf.books.TestApplication
import app.shelf.books.ui.savePicture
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
