package app.shelf.books

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.shelf.books.ui.ShelfApp
import app.shelf.books.ui.theme.ShelfTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ShelfApplication).container
        container.covers.start()
        setContent {
            ShelfTheme { ShelfApp(container.notices) }
        }
    }
}
