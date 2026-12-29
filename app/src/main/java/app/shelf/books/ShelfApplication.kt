package app.shelf.books

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import app.shelf.books.backup.Backups
import app.shelf.books.backup.Reminder
import app.shelf.books.data.BookRepository
import app.shelf.books.data.DraftStore
import app.shelf.books.data.ShelfDatabase
import app.shelf.books.data.ShelfPreferences
import app.shelf.books.lookup.Covers
import app.shelf.books.lookup.Http
import app.shelf.books.lookup.Internet
import app.shelf.books.lookup.OpenLibrary
import app.shelf.books.ui.Notices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

open class ShelfApplication : Application(), Configuration.Provider {
    /** WorkManager asks for this when the reminder first needs it. */
    override val workManagerConfiguration get() = Configuration.Builder().build()

    /** Tests replace this, so that they never go online. */
    protected open val http: Http = Internet

    val container by lazy { AppContainer(this, http) }
}

/** Makes the parts that the whole app shares, once each and only when first needed. */
class AppContainer(private val context: Context, http: Http) {
    private val database by lazy { ShelfDatabase.open(context) }

    val books by lazy { BookRepository(database.books()) }
    val libraryWasDamaged: Boolean get() = ShelfDatabase.wasDamaged(context)
    val preferences by lazy { ShelfPreferences(context) }
    val drafts by lazy { DraftStore(context, background) }
    val notices = Notices()
    val openLibrary by lazy { OpenLibrary(http) }
    val covers by lazy { Covers(context.filesDir, openLibrary, books, drafts, preferences, background) }
    val reminder by lazy { Reminder(context, preferences) }
    val backups by lazy {
        Backups(context.filesDir, context.cacheDir, context.contentResolver, books, drafts, preferences, reminder::backupSaved).also { it.tidyUp() }
    }

    /** Each time the app opens. */
    fun start() {
        background.launch { reminder.keep() }
        background.launch {
            // First, because it compares my library with a copy, and the covers change my library.
            backups.finish()
            covers.start()
        }
    }

    /** For small writes that must finish even when a screen closes. */
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
