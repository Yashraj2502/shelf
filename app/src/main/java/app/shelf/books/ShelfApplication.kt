package app.shelf.books

import android.app.Application
import android.content.Context
import app.shelf.books.data.BookRepository
import app.shelf.books.data.ShelfDatabase
import app.shelf.books.data.ShelfPreferences

class ShelfApplication : Application() {
    val container by lazy { AppContainer(this) }
}

/** Makes the parts that the whole app shares, once each and only when first needed. */
class AppContainer(context: Context) {
    private val database by lazy { ShelfDatabase.open(context) }

    val books by lazy { BookRepository(database.books()) }
    val preferences by lazy { ShelfPreferences(context) }
}
