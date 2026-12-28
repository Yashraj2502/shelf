package app.shelf.books.ui.search

import android.database.sqlite.SQLiteFullException
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.shelf.books.R
import app.shelf.books.ShelfApplication
import app.shelf.books.data.BookRepository
import app.shelf.books.domain.SearchResult
import app.shelf.books.domain.search
import app.shelf.books.domain.withOwned
import app.shelf.books.ui.Notices
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SearchViewModel(
    private val books: BookRepository,
    private val notices: Notices,
    private val saved: SavedStateHandle,
) : ViewModel() {
    val query = TextFieldState(saved.get<String>(QUERY).orEmpty())

    /** Follows a moment after each letter, and by itself when my library changes. Null until it has been read. */
    var result by mutableStateOf<SearchResult?>(null)
        private set

    private var buying: Job? = null

    init {
        viewModelScope.launch {
            combine(snapshotFlow { query.text.toString() }, books.books, ::Pair).collectLatest { (typed, library) ->
                saved[QUERY] = typed
                result = withContext(Dispatchers.Default) { search(typed, library) }
            }
        }
    }

    /** "I got volume 6". Saves at once. */
    fun got(bookId: Long, number: Int) {
        if (buying?.isActive == true) return
        buying = change(R.string.search_not_saved) {
            // The answer on screen may be a moment old.
            val before = books.get(bookId) ?: return@change
            if (number in before.ownedVolumes) return@change
            val stored = books.save(before.copy(volumes = before.volumes.withOwned(before.ownedVolumes.toSet() + number)))
            notices.show(R.string.series_got_volume, stored.title, number) {
                change(R.string.undo_failed) {
                    val now = books.get(bookId) ?: return@change
                    val others = now.volumes.filter { it.number != number }
                    books.save(
                        now.copy(
                            volumes = others + listOfNotNull(before.volumes.find { it.number == number }),
                            // A volume that nobody had heard of also raised how many are out.
                            volumesOut = if (now.volumesOut == stored.volumesOut) before.volumesOut else now.volumesOut,
                        ),
                    )
                }
            }
        }
    }

    private fun change(@StringRes failed: Int, action: suspend () -> Unit) = viewModelScope.launch {
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Shelf", "The library was not changed", e)
            notices.show(if (e is SQLiteFullException) R.string.phone_is_full else failed)
        }
    }

    companion object {
        private const val QUERY = "query"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as ShelfApplication).container
                SearchViewModel(container.books, container.notices, createSavedStateHandle())
            }
        }
    }
}
