package app.shelf.books.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.shelf.books.ShelfApplication
import app.shelf.books.data.BookRepository
import app.shelf.books.data.ShelfPreferences
import app.shelf.books.domain.arrangeShelves
import app.shelf.books.domain.lettersChoice
import app.shelf.books.domain.showsLetters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val books: BookRepository,
    private val preferences: ShelfPreferences,
    private val saved: SavedStateHandle,
) : ViewModel() {
    var isOpen by mutableStateOf(saved.get<Boolean>(OPEN) == true)
        private set

    val letters = combine(books.books, preferences.letters) { books, choice -> showsLetters(choice, arrangeShelves(books).size) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun open() {
        isOpen = true
        saved[OPEN] = true
    }

    fun close() {
        isOpen = false
        saved[OPEN] = false
    }

    fun toggleLetters() {
        val shown = !letters.value
        viewModelScope.launch {
            preferences.setLetters(lettersChoice(shown, arrangeShelves(books.books.first()).size))
        }
    }

    companion object {
        private const val OPEN = "settings_open"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as ShelfApplication).container
                SettingsViewModel(container.books, container.preferences, createSavedStateHandle())
            }
        }
    }
}
