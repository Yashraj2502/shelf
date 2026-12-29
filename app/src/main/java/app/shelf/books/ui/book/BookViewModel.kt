package app.shelf.books.ui.book

import android.database.sqlite.SQLiteFullException
import android.util.Log
import androidx.annotation.StringRes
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
import app.shelf.books.data.DraftStore
import app.shelf.books.domain.Book
import app.shelf.books.domain.BookDraft
import app.shelf.books.domain.Found
import app.shelf.books.domain.ShelfOrder
import app.shelf.books.domain.Volumes
import app.shelf.books.domain.sameTitle
import app.shelf.books.domain.shelfFor
import app.shelf.books.domain.withOwned
import app.shelf.books.lookup.Covers
import app.shelf.books.lookup.OpenLibrary
import app.shelf.books.ui.Lookup
import app.shelf.books.ui.Notices
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.flow.combine

enum class SaveStep { Editing, Saving, Saved }

/** Where to go when I leave a page. */
sealed interface Leave {
    data object Close : Leave
    data class To(val bookId: Long) : Leave
}

/** An open book or series. [book] is what is stored, [form] is what the page shows. */
data class BookPage(
    val book: Book,
    val form: BookForm,
    /** The same series in every language I have, this one included. */
    val languages: List<Book>,
    val step: SaveStep = SaveStep.Editing,
    /** Set while the page asks what to do with unsaved changes. */
    val asking: Leave? = null,
    @param:StringRes val problem: Int? = null,
    val lookup: Lookup = Lookup.Off,
) {
    val draft: BookDraft get() = form.draft()

    val changed: Boolean get() = draft.changes(book)

    /** The book as it looks with my changes. */
    val shown: Book get() = draft.applyTo(book)

    val nextVolume: Int? get() = if (book.isSeries) Volumes.next(form.ownedVolumes, form.volumesOut) else null
}

/** A book that was just saved, for the shelf to show. */
data class Landing(val bookId: Long, val savedAt: Long)

class BookViewModel(
    private val books: BookRepository,
    private val drafts: DraftStore,
    private val notices: Notices,
    private val saved: SavedStateHandle,
    private val openLibrary: OpenLibrary,
    private val covers: Covers,
) : ViewModel() {
    /** Null when no book is open. */
    var page by mutableStateOf<BookPage?>(null)
        private set

    var landing by mutableStateOf<Landing?>(null)
        private set

    private var watching: Job? = null
    private var following: Job? = null
    private var closing: Job? = null
    private var buying: Job? = null
    private var looking: Job? = null

    /** Opens the page again that I was on when the app was closed, with my unfinished draft. */
    private val restoring = viewModelScope.launch {
        val draft = drafts.read()
        val id = draft?.bookId ?: saved.get<Long>(OPEN_BOOK) ?: return@launch
        show(id, draft)
    }

    fun open(bookId: Long) {
        viewModelScope.launch {
            restoring.join()
            if (page == null) show(bookId)
        }
    }

    private suspend fun show(bookId: Long, draft: BookDraft? = null) {
        looking?.cancel()
        closing?.cancel()
        val all = books.books.first()
        val book = all.find { it.id == bookId } ?: return close()
        saved[OPEN_BOOK] = bookId
        val form = BookForm(draft ?: BookDraft.of(book))
        page = BookPage(book, form, languagesOf(book, all)).also(::keepDraft)
        watching?.cancel()
        watching = viewModelScope.launch { snapshotFlow { form.draft() }.drop(1).collect { edited() } }
        following?.cancel()
        following = viewModelScope.launch {
            // While it saves, save() decides what the page shows.
            combine(books.books, snapshotFlow { page?.step }, ::Pair).collect { (all, _) ->
                follow(all.find { it.id == book.id && it.createdAt == book.createdAt }, all)
            }
        }
    }

    /** Keeps the open page up to date with a change from elsewhere, such as an Undo or a cover that arrives. */
    private fun follow(stored: Book?, all: List<Book>) {
        val now = page ?: return
        when {
            // Removed, or a restored backup has put another book in its place.
            stored == null -> close()
            now.step != SaveStep.Editing -> Unit
            // What I just changed on this page can be newer than this news.
            stored.updatedAt >= now.book.updatedAt -> {
                if (stored != now.book) rebase(stored)
                page = page?.copy(languages = languagesOf(stored, all))
            }
        }
    }

    private fun languagesOf(book: Book, all: List<Book>): List<Book> =
        if (book.isSeries) ShelfOrder.sort(all.filter { it.isSeries && sameTitle(it.title, book.title) }) else listOf(book)

    private fun close() {
        looking?.cancel()
        watching?.cancel()
        following?.cancel()
        closing?.cancel()
        page = null
        saved.remove<Long>(OPEN_BOOK)
        drafts.put(null)
    }

    private fun keepDraft(page: BookPage) = drafts.put(page.draft.takeIf { page.changed })

    /** Runs after every change of the form, by me or by the app. */
    private fun edited() {
        val now = page ?: return
        keepDraft(now)
        when (now.step) {
            SaveStep.Editing -> page = now.copy(asking = null, problem = null)
            // save() looks at what I typed meanwhile.
            SaveStep.Saving -> Unit
            SaveStep.Saved -> if (now.changed) {
                closing?.cancel()
                page = now.copy(step = SaveStep.Editing)
            }
        }
    }

    /** Back, or another language. Asks first when something is not saved. */
    fun leave(where: Leave = Leave.Close) {
        val now = page ?: return
        when {
            now.step == SaveStep.Saving -> Unit
            now.changed -> page = now.copy(asking = where, problem = null)
            else -> go(where)
        }
    }

    private fun go(where: Leave) {
        when (where) {
            Leave.Close -> close()
            is Leave.To -> viewModelScope.launch { show(where.bookId) }
        }
    }

    fun discard() {
        val where = page?.asking ?: return
        go(where)
    }

    /** Stores the draft. The page says "Saved" only after that, and then closes by itself. */
    fun save() {
        val before = page ?: return
        if (before.step != SaveStep.Editing || !before.changed) return
        if (before.draft.title.isBlank()) {
            page = before.copy(asking = null, problem = R.string.book_needs_title)
            return
        }
        val draft = before.draft
        page = before.copy(step = SaveStep.Saving, problem = null)
        viewModelScope.launch {
            val stored = attempt(R.string.book_not_saved) { books.save(draft.applyTo(before.book)) } ?: return@launch
            landing = Landing(stored.id, stored.updatedAt)
            val now = page ?: return@launch
            if (now.draft != draft) {
                // I typed on while it was saving.
                page = now.copy(book = stored, step = SaveStep.Editing, asking = null).also(::keepDraft)
                return@launch
            }
            drafts.put(null)
            if (before.asking != null) {
                notices.show(R.string.book_changes_saved)
                go(before.asking)
                return@launch
            }
            now.form.show(BookDraft.of(stored))
            page = now.copy(book = stored, step = SaveStep.Saved)
            closing = viewModelScope.launch {
                delay(SAVED_SHOWN_FOR)
                // It must not cancel itself in close().
                closing = null
                close()
            }
        }
    }

    /** "I bought it". Saves at once. A gift is not for me, so it leaves the list instead. */
    fun bought() = buy { now ->
        if (now.book.isGift) {
            takeOff(now, R.string.book_gift_bought)
            return@buy
        }
        val stored = books.save(now.book.copy(owned = true))
        rebase(stored)
        notices.show(R.string.book_bought) {
            change(R.string.undo_failed) {
                val book = books.get(stored.id) ?: return@change
                rebase(books.save(book.copy(owned = false)))
            }
        }
    }

    /** "I don't have it", for a purchase I marked by mistake. My opinion and rating stay stored. */
    fun notMine() {
        val now = page ?: return
        if (!now.book.owned || now.step != SaveStep.Editing || buying?.isActive == true) return
        buying = viewModelScope.launch {
            attempt(R.string.book_not_saved) {
                val stored = books.save(now.book.copy(owned = false))
                rebase(stored)
                notices.show(R.string.book_not_mine) {
                    change(R.string.undo_failed) {
                        val book = books.get(stored.id) ?: return@change
                        rebase(books.save(book.copy(owned = true)))
                    }
                }
            }
            delay(DOUBLE_TAP)
        }
    }

    /** "I got volume 6". Saves at once. */
    fun gotNextVolume() = buy { now ->
        val number = now.nextVolume ?: return@buy
        val before = now.book.volumes.find { it.number == number }
        val volumes = now.book.volumes.withOwned(now.book.ownedVolumes.toSet() + number)
        val stored = books.save(now.book.copy(volumes = volumes))
        rebase(stored)
        notices.show(R.string.series_got_volume, stored.title, number) {
            change(R.string.undo_failed) {
                val book = books.get(stored.id) ?: return@change
                val others = book.volumes.filter { it.number != number }
                rebase(books.save(book.copy(volumes = others + listOfNotNull(before))))
            }
        }
    }

    private fun buy(action: suspend (BookPage) -> Unit) {
        val now = page ?: return
        if (now.changed || now.step != SaveStep.Editing || buying?.isActive == true) return
        buying = viewModelScope.launch {
            attempt(R.string.book_not_saved) { action(now) }
            // The button then offers the next volume. A double tap must not buy that one too.
            delay(DOUBLE_TAP)
        }
    }

    /** Puts what is now stored under the open page, and leaves my unsaved changes on top of it. */
    private fun rebase(stored: Book) {
        val now = page?.takeIf { it.book.id == stored.id } ?: return
        now.form.show(now.draft.onto(now.book, stored))
        page = now.copy(book = stored).also(::keepDraft)
    }

    fun remove() {
        val now = page ?: return
        if (now.step == SaveStep.Saving) return
        viewModelScope.launch {
            attempt(R.string.book_not_removed) {
                takeOff(now, if (now.book.isSeries) R.string.series_removed else R.string.book_removed)
            }
        }
    }

    /** Removes the open book and closes its page. */
    private suspend fun takeOff(now: BookPage, @StringRes notice: Int) {
        val unsaved = now.draft.takeIf { now.changed }
        // It may have got its cover a moment ago.
        val removed = books.remove(now.book)
        close()
        if (removed == null) return
        notices.show(notice) {
            change(R.string.undo_failed) {
                books.putBack(removed)
                landing = Landing(removed.id, removed.updatedAt)
                // Unsaved changes are not lost either.
                if (unsaved != null && page == null) show(removed.id, unsaved)
            }
        }
    }

    /** Asks for the cover and details again. What I pick is a change like any other, until I save it. */
    fun lookUp() {
        val now = page ?: return
        looking?.cancel()
        looking = viewModelScope.launch {
            page = page?.copy(lookup = Lookup.Asking)
            val answer = Lookup.of { openLibrary.search("${now.draft.title} ${now.draft.author}") }
            page = page?.copy(lookup = answer)
        }
    }

    /** Fills in what is empty, and takes the cover. */
    fun pick(suggestion: Found) {
        val now = page ?: return
        looking?.cancel()
        looking = viewModelScope.launch {
            now.form.fillGaps(suggestion, shelfFor(suggestion.subjects, books.books.first()))
            val coverId = suggestion.coverId
            if (coverId == null) {
                page = page?.copy(lookup = Lookup.NoCover)
                return@launch
            }
            page = page?.copy(lookup = Lookup.Asking)
            try {
                now.form.looks = covers.fetch(coverId)
                page = page?.copy(lookup = Lookup.Off)
            } catch (e: FileNotFoundException) {
                Log.w(TAG, "No cover", e)
                page = page?.copy(lookup = Lookup.NoCover)
            } catch (e: IOException) {
                Log.w(TAG, "The cover did not arrive", e)
                page = page?.copy(lookup = Lookup.CoverFailed)
            }
        }
    }

    fun landed() {
        landing = null
    }

    fun linkNotOpened() = notices.show(R.string.book_link_not_opened)

    /** Runs a change of the library that has no page to report to. */
    private fun change(@StringRes failed: Int, action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "The library was not changed", e)
                notices.show(failed)
            }
        }
    }

    /** Null when [action] failed. The page then stays open with my text, and says what happened. */
    private suspend fun <T : Any> attempt(@StringRes failed: Int, action: suspend () -> T): T? = try {
        action()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "The library was not changed", e)
        page = page?.copy(
            step = SaveStep.Editing,
            asking = null,
            problem = if (e is SQLiteFullException) R.string.phone_is_full else failed,
        )
        null
    }

    companion object {
        private const val TAG = "Shelf"
        private const val OPEN_BOOK = "open_book"
        private const val SAVED_SHOWN_FOR = 700L
        private const val DOUBLE_TAP = 500L

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as ShelfApplication).container
                BookViewModel(
                    container.books,
                    container.drafts,
                    container.notices,
                    createSavedStateHandle(),
                    container.openLibrary,
                    container.covers,
                )
            }
        }
    }
}
