package app.shelf.books.ui.scan

import android.database.sqlite.SQLiteFullException
import android.os.SystemClock
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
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
import app.shelf.books.R
import app.shelf.books.ShelfApplication
import app.shelf.books.data.BookRepository
import app.shelf.books.domain.Book
import app.shelf.books.domain.Edition
import app.shelf.books.domain.ScanMatch
import app.shelf.books.domain.ShelfName
import app.shelf.books.domain.check
import app.shelf.books.domain.findIsbn
import app.shelf.books.domain.readIsbn
import app.shelf.books.domain.shelf
import app.shelf.books.domain.takeBack
import app.shelf.books.domain.toBook
import app.shelf.books.domain.withVolume
import app.shelf.books.lookup.Covers
import app.shelf.books.lookup.OpenLibrary
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What is known about the book in front of the camera. */
sealed interface Scan {
    val isbn: String

    data class Asking(override val isbn: String) : Scan

    /** [edition] is null when I scanned this book before, because then nobody was asked. */
    data class Known(
        override val isbn: String,
        val match: ScanMatch,
        val edition: Edition? = null,
        /** For a new book: where it will stand. */
        val shelf: ShelfName? = null,
    ) : Scan

    data class Unknown(override val isbn: String) : Scan

    data class NoAnswer(override val isbn: String) : Scan

    /** Stored. [undo] takes it back. */
    data class Added(override val isbn: String, val book: Book, val volume: Int?, val undo: suspend () -> Unit) : Scan
}

class ScanViewModel(
    private val books: BookRepository,
    private val openLibrary: OpenLibrary,
    private val covers: Covers,
    private val saved: SavedStateHandle,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) : ViewModel() {
    var isOpen by mutableStateOf(saved.get<Boolean>(OPEN) == true)
        private set

    var scan by mutableStateOf<Scan?>(null)
        private set

    /** Something else in the shop has a barcode too. */
    var notABook by mutableStateOf(false)
        private set

    @get:StringRes
    var problem by mutableStateOf<Int?>(null)
        private set

    /** To show the cover of a book, also when it arrives a little after the book was added. */
    val library = books.books.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val typed = TextFieldState()
    var typedWrong by mutableStateOf(false)
        private set

    private var asking: Job? = null
    private var storing: Job? = null

    /** Read once so far. One picture alone may be misread. */
    private var candidate: String? = null
    private var lastSeen: String? = null
    private var lastSeenAt = 0L

    fun open() {
        isOpen = true
        saved[OPEN] = true
    }

    fun close() {
        isOpen = false
        saved[OPEN] = false
        asking?.cancel()
        scan = null
        notABook = false
        problem = null
        typedWrong = false
        typed.clearText()
        candidate = null
        lastSeen = null
    }

    /** All barcodes in one picture of the camera, several times a second. */
    fun seen(texts: List<String>) {
        if (!isOpen || texts.isEmpty()) return
        val isbn = texts.firstNotNullOfOrNull(::readIsbn)
        if (isbn == null) {
            if (scan == null) notABook = true
            return
        }
        val before = candidate
        candidate = isbn
        if (isbn != before) return
        // The same book is still there. It counts again once it has been away for a moment.
        val isStillThere = isbn == lastSeen && now() - lastSeenAt < AWAY
        lastSeen = isbn
        lastSeenAt = now()
        if (!isStillThere && storing?.isActive != true && (scan?.isbn != isbn || scan is Scan.Added)) look(isbn)
    }

    fun lookUpTyped() {
        val isbn = readIsbn(typed.text.toString())
        typedWrong = isbn == null
        if (isbn == null) return
        typed.clearText()
        look(isbn)
    }

    fun tryAgain() {
        scan?.isbn?.let(::look)
    }

    private fun look(isbn: String) {
        asking?.cancel()
        notABook = false
        problem = null
        typedWrong = false
        asking = viewModelScope.launch {
            scan = Scan.Asking(isbn)
            val known = findIsbn(isbn, books.books.first())
            scan = if (known != null) {
                Scan.Known(isbn, known)
            } else {
                try {
                    openLibrary.byIsbn(isbn)?.let { describe(it) } ?: Scan.Unknown(isbn)
                } catch (e: IOException) {
                    Log.w(TAG, "No answer about this ISBN", e)
                    Scan.NoAnswer(isbn)
                }
            }
        }
    }

    private suspend fun describe(edition: Edition): Scan.Known {
        val library = books.books.first()
        val match = edition.check(library)
        return Scan.Known(edition.isbn, match, edition, (match as? ScanMatch.New)?.let { edition.shelf(it, library) })
    }

    /** I confirmed what the sheet says. Nothing is stored before that. */
    fun add() {
        val shown = scan as? Scan.Known ?: return
        store {
            // My library may have changed since.
            val library = books.books.first()
            val match = shown.edition?.check(library) ?: findIsbn(shown.isbn, library)
            if (match == null || match::class != shown.match::class) {
                look(shown.isbn)
                return@store
            }
            scan = when (match) {
                is ScanMatch.Owned -> Scan.Known(shown.isbn, match, shown.edition)
                is ScanMatch.New -> {
                    val edition = shown.edition ?: return@store
                    val stored = books.add(edition.toBook(shown.shelf ?: edition.shelf(match, library)))
                    fetchCover(stored, edition)
                    Scan.Added(shown.isbn, stored, edition.volume) { books.remove(stored.id) }
                }
                is ScanMatch.ToBuy -> {
                    val stored = books.save(match.book.copy(owned = true, isbn = match.book.isbn ?: shown.isbn))
                    shown.edition?.let { fetchCover(stored, it) }
                    Scan.Added(shown.isbn, stored, null) {
                        books.get(stored.id)?.let { books.save(it.copy(owned = false, isbn = match.book.isbn)) }
                    }
                }
                is ScanMatch.Missing -> {
                    val stored = books.save(match.book.withVolume(match.volume, shown.isbn))
                    shown.edition?.let { fetchCover(stored, it) }
                    Scan.Added(shown.isbn, stored, match.volume) {
                        books.get(stored.id)?.let { books.save(it.takeBack(match.volume, match.book, stored)) }
                    }
                }
            }
        }
    }

    private fun fetchCover(book: Book, edition: Edition) {
        if (book.coverPath == null) edition.found.coverId?.let { covers.fetchFor(book.id, it) }
    }

    fun undo() {
        val added = scan as? Scan.Added ?: return
        store(R.string.undo_failed) {
            added.undo()
            scan = null
        }
    }

    private fun store(@StringRes failed: Int = R.string.search_not_saved, action: suspend () -> Unit) {
        if (storing?.isActive == true) return
        problem = null
        storing = viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "The library was not changed", e)
                problem = if (e is SQLiteFullException) R.string.phone_is_full else failed
            }
        }
    }

    companion object {
        private const val TAG = "Shelf"
        private const val OPEN = "scan_open"
        private const val AWAY = 2_500L

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as ShelfApplication).container
                ScanViewModel(container.books, container.openLibrary, container.covers, createSavedStateHandle())
            }
        }
    }
}
