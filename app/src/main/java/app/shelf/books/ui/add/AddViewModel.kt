package app.shelf.books.ui.add

import android.database.sqlite.SQLiteFullException
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.shelf.books.R
import app.shelf.books.ShelfApplication
import app.shelf.books.data.BookRepository
import app.shelf.books.data.DraftStore
import app.shelf.books.data.ShelfPreferences
import app.shelf.books.domain.Book
import app.shelf.books.domain.Found
import app.shelf.books.domain.Match
import app.shelf.books.domain.NewBook
import app.shelf.books.domain.NewBookCheck
import app.shelf.books.domain.check
import app.shelf.books.domain.isTelling
import app.shelf.books.domain.isUnsorted
import app.shelf.books.domain.markOwned
import app.shelf.books.domain.notMarked
import app.shelf.books.domain.readShared
import app.shelf.books.domain.shelvesOf
import app.shelf.books.domain.toBook
import app.shelf.books.lookup.Covers
import app.shelf.books.lookup.OpenLibrary
import app.shelf.books.ui.Lookup
import app.shelf.books.ui.Notices
import app.shelf.books.ui.book.Landing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class AddViewModel(
    private val books: BookRepository,
    private val drafts: DraftStore,
    private val preferences: ShelfPreferences,
    private val notices: Notices,
    private val openLibrary: OpenLibrary,
    private val covers: Covers,
) : ViewModel() {
    val form = AddForm()

    /** What my library says about the form. It follows a moment after each letter. */
    var check by mutableStateOf(NewBookCheck())
        private set

    var saving by mutableStateOf(false)
        private set

    @get:StringRes
    var problem by mutableStateOf<Int?>(null)
        private set

    /** The book that was just saved, for the shelf to show. */
    var added by mutableStateOf<Landing?>(null)
        private set

    var lookup by mutableStateOf<Lookup>(Lookup.Off)
        private set

    /** Put there by the app, so there is no need to ask about it. */
    private var knownTitle = ""

    /** What I typed last time is back in the form. */
    private val ready = CompletableDeferred<Unit>()

    init {
        viewModelScope.launch { snapshotFlow { form.title.text.toString() }.collectLatest(::lookUp) }
        viewModelScope.launch {
            drafts.readNew()?.let(::giveBack)
            ready.complete(Unit)
            combine(snapshotFlow { form.draft() }, books.books, ::Pair).collectLatest { (draft, library) ->
                drafts.putNew(draft.takeUnless { it.isEmpty })
                problem = null
                val now = withContext(Dispatchers.Default) { draft.check(library) }
                check = now
                form.fill(now.filled)
            }
        }
    }

    /** Waits until I pause, then asks for books with this title. */
    private suspend fun lookUp(title: String) {
        lookup = Lookup.Off
        val typed = title.trim()
        if (typed == knownTitle || !isTelling(typed)) return
        delay(PAUSE)
        // A book I already have needs no suggestions.
        if (check.match != null) return
        lookup = Lookup.Asking
        lookup = Lookup.of { openLibrary.search(typed) }
    }

    fun pick(suggestion: Found) {
        knownTitle = suggestion.title.trim()
        lookup = Lookup.Off
        form.pick(suggestion)
    }

    /** Stores the book. The form is cleared only after that. */
    fun save() {
        if (saving) return
        saving = true
        problem = null
        val draft = form.draft()
        viewModelScope.launch {
            try {
                // The check on screen may be a letter behind.
                val now = draft.check(books.books.first())
                check = now
                if (now.canSave) store(draft, now)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "The book was not added", e)
                problem = if (e is SQLiteFullException) R.string.phone_is_full else R.string.add_not_saved
            } finally {
                saving = false
            }
        }
    }

    private suspend fun store(draft: NewBook, now: NewBookCheck) {
        val listed = (now.match as? Match.ToBuy)?.book?.takeUnless { now.isGift }
        val stored = if (listed != null) books.save(draft.markOwned(listed)) else books.add(draft.toBook(now))
        val undo = {
            takeBack {
                if (listed == null) books.remove(stored) else books.get(stored.id)?.let { books.save(it.notMarked(listed, stored)) }
                giveBack(draft)
            }
        }
        form.show(NewBook())
        draft.details?.coverId?.let { if (stored.coverPath == null) covers.fetchFor(stored, it) }
        openShelvesOf(stored)
        added = Landing(stored.id, stored.updatedAt)
        // Last, so that whoever reads it finds the shelf ready.
        when {
            listed != null -> notices.show(R.string.add_yours_now, stored.title, undo = undo)
            now.newShelf != null -> notices.show(R.string.add_saved_new_shelf, stored.category, undo = undo)
            isUnsorted(stored.category) -> notices.show(R.string.add_saved_unsorted, undo = undo)
            else -> notices.show(R.string.add_saved_to, stored.category, undo = undo)
        }
    }

    private suspend fun openShelvesOf(book: Book) {
        try {
            preferences.changeClosed { it - shelvesOf(book) }
        } catch (e: IOException) {
            // The book is stored. It only stands on a closed shelf.
            Log.w(TAG, "The shelf could not be opened", e)
        }
    }

    /** Empties the form. What I typed can be brought back for a moment. */
    fun cancel() {
        val typed = form.draft()
        form.show(NewBook())
        notices.show(R.string.add_cleared) { giveBack(typed) }
    }

    /** Starts with a title from Search. What I had begun here before is worth more, so that stays. */
    fun start(title: String) = start(NewBook(title = title.trim()))

    /** Starts with what is known about a book I scanned. */
    fun start(book: NewBook, @StringRes busy: Int = R.string.add_unfinished) {
        // Another scan without a title is nothing I wrote.
        if (!form.draft().copy(isbn = null, owned = false).isEmpty) {
            notices.show(busy)
            return
        }
        if (book.found != null) knownTitle = book.title
        form.show(book)
    }

    /** Starts with a link or text from another app. */
    fun share(text: String) {
        val book = readShared(text) ?: return
        viewModelScope.launch {
            ready.await()
            // The same link once more changes nothing.
            if (book.link.isEmpty() || form.link.text.toString() != book.link) start(book, R.string.add_share_again)
        }
    }

    /** Never overwrites something I have started typing since. */
    private fun giveBack(draft: NewBook) {
        if (!form.draft().isEmpty) return
        knownTitle = draft.title.trim()
        form.show(draft)
    }

    private fun takeBack(action: suspend () -> Unit) {
        // What I typed for that book would have no place to go back to. The offer stays.
        if (!form.draft().isEmpty) {
            notices.show(R.string.add_unfinished) { takeBack(action) }
            return
        }
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "The book was not taken back", e)
                notices.show(R.string.undo_failed)
            }
        }
    }

    fun landed() {
        added = null
    }

    companion object {
        private const val TAG = "Shelf"
        private const val PAUSE = 700L

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as ShelfApplication).container
                AddViewModel(
                    container.books,
                    container.drafts,
                    container.preferences,
                    container.notices,
                    container.openLibrary,
                    container.covers,
                )
            }
        }
    }
}
