package app.shelf.books

import android.app.Application
import android.content.Context
import app.shelf.books.data.BookRepository
import app.shelf.books.data.DraftStore
import app.shelf.books.data.ShelfDatabase
import app.shelf.books.data.ShelfPreferences
import app.shelf.books.ui.Notices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class ShelfApplication : Application() {
    val container by lazy { AppContainer(this) }
}

/** Makes the parts that the whole app shares, once each and only when first needed. */
class AppContainer(context: Context) {
    private val database by lazy { ShelfDatabase.open(context) }

    val books by lazy { BookRepository(database.books()) }
    val preferences by lazy { ShelfPreferences(context) }
    val drafts by lazy { DraftStore(context, background) }
    val notices = Notices()

    /** For small writes that must finish even when a screen closes. */
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
