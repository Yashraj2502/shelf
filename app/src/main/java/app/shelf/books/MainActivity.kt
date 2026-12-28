package app.shelf.books

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.shelf.books.ui.ShelfApp
import app.shelf.books.ui.theme.ShelfTheme

class MainActivity : ComponentActivity() {
    /** Text from another app that Add has not taken yet. */
    private var shared by mutableStateOf<String?>(null)

    /** I tapped the reminder, and Settings is not open yet. */
    private var toSettings by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Android hands over the same text again after turning the phone, or when I reopen the app from the recent ones.
        val isRepeat = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!isRepeat) take(intent)
        val container = (application as ShelfApplication).container
        container.start()
        setContent {
            ShelfTheme {
                ShelfApp(
                    notices = container.notices,
                    shared = shared,
                    onSharedTaken = { shared = null },
                    toSettings = toSettings,
                    onSettingsOpened = { toSettings = false },
                )
            }
        }
    }

    /** The page redraws itself for light or dark. Only the clock and battery need to be told. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enableEdgeToEdge()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        take(intent)
    }

    private fun take(intent: Intent) {
        sharedText(intent)?.let { shared = it }
        if (intent.action == OPEN_SETTINGS) toSettings = true
    }

    private fun sharedText(intent: Intent): String? {
        if (intent.action != Intent.ACTION_SEND || intent.type?.startsWith("text/") != true) return null
        return intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
    }

    companion object {
        const val OPEN_SETTINGS = "app.shelf.books.OPEN_SETTINGS"
    }
}
