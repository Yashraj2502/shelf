package app.shelf.books.ui.shelf

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.shelf.books.ShelfApplication
import app.shelf.books.data.BookRepository
import app.shelf.books.data.ScrollPlace
import app.shelf.books.data.ShelfPreferences
import app.shelf.books.domain.ShelfCategory
import app.shelf.books.domain.arrangeShelves
import app.shelf.books.domain.showsLetters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShelfState(
    val shelves: List<ShelfCategory>,
    val closed: Set<String>,
    val covers: Boolean,
    val letters: Boolean = false,
    /** My library could not be read and was put aside, and nothing has taken its place yet. */
    val lost: Boolean = false,
    /** Where to start when the shelf is first drawn. */
    val start: ScrollPlace = ScrollPlace(),
) {
    val anyOpen: Boolean get() = shelves.any { it.key !in closed }
}

class ShelfViewModel(
    books: BookRepository,
    private val preferences: ShelfPreferences,
    private val wasDamaged: () -> Boolean,
) : ViewModel() {
    private val shelves = books.books.map(::arrangeShelves)

    /** Null until the library has been read. */
    val state: StateFlow<ShelfState?> = combine(shelves, preferences.look, preferences.letters) { shelves, look, letters ->
        ShelfState(
            shelves = shelves,
            closed = look.closed,
            covers = look.covers,
            letters = showsLetters(letters, shelves.size),
            lost = shelves.isEmpty() && wasDamaged(),
            start = preferences.scrollPlace(),
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun toggle(key: String) {
        viewModelScope.launch {
            preferences.changeClosed { if (key in it) it - key else it + key }
        }
    }

    /** Closes every category, or opens everything when all are closed. */
    fun toggleAll() {
        val now = state.value ?: return
        viewModelScope.launch {
            preferences.changeClosed { if (now.anyOpen) now.shelves.map { it.key }.toSet() else emptySet() }
        }
    }

    fun toggleCovers() {
        val covers = state.value?.covers ?: return
        viewModelScope.launch { preferences.setCovers(!covers) }
    }

    fun rememberPlace(place: ScrollPlace) {
        viewModelScope.launch { preferences.setScrollPlace(place) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as ShelfApplication).container
                ShelfViewModel(container.books, container.preferences) { container.libraryWasDamaged }
            }
        }
    }
}
