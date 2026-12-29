package app.shelf.books.data

import app.shelf.books.domain.Book
import app.shelf.books.domain.Looks
import app.shelf.books.domain.MAX_VOLUME
import app.shelf.books.domain.fits
import app.shelf.books.domain.joinShelf
import app.shelf.books.domain.sameTitle
import app.shelf.books.domain.shelfKey
import app.shelf.books.domain.withCleanText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The only way the app reads and changes my library.
 *
 * Each function returns after the change is stored, and throws if it could not be. So "Saved" may
 * only be shown once it has returned.
 */
class BookRepository(
    private val dao: BookDao,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** One change at a time. A change reads my library first, and nothing may happen in between. */
    private val lock = Mutex()

    val books: Flow<List<Book>> = dao.watchAll().map { rows -> rows.map { it.toBook() } }

    suspend fun get(id: Long): Book? = dao.get(id)?.toBook()

    /** This book as it is now. Null if it is gone, also when a restored backup has another book with its id. */
    suspend fun get(book: Book): Book? = get(book.id)?.takeIf { it.isStill(book) }

    /** Stores a new book and returns it with its id. */
    suspend fun add(book: Book): Book = lock.withLock {
        require(book.id == 0L) { "This book is already stored" }
        val time = now()
        val new = book.tidy().onExistingShelves(books.first()).copy(createdAt = time, updatedAt = time)
        new.copy(id = dao.insert(new.toEntity(), new.volumeRows()))
    }

    /**
     * Stores changes to a book. The languages of a series share a title and a shelf, so a new title,
     * category or sub-category goes to all of them. Otherwise they would no longer stand in one row.
     */
    suspend fun save(book: Book): Book = lock.withLock {
        val time = now()
        val all = books.first()
        val before = checkNotNull(all.find { it.isStill(book) }) { "The book with id ${book.id} is no longer there" }
        val languages = all.filter {
            before.isSeries && it.isSeries && it.id != before.id && sameTitle(it.title, before.title)
        }
        // With its new title it may be another language of a series I have. Then it goes to the shelf of that one,
        // unless I chose a shelf as well.
        val joined = all.filter {
            before.isSeries && it.isSeries && it.id != before.id && it !in languages && sameTitle(it.title, book.title)
        }
        val keptShelf = shelfKey(book.category) == shelfKey(before.category) && shelfKey(book.subCategory) == shelfKey(before.subCategory)
        val shelf = if (keptShelf) joined.firstOrNull() else null
        val ids = languages.map { it.id } + joined.map { it.id } + book.id
        // A cover may have arrived since the page was opened.
        val withCover = if (book.coverPath == null) book.withLooks(before.looks) else book
        val changed = withCover.copy(category = shelf?.category ?: book.category, subCategory = shelf?.subCategory ?: book.subCategory)
            .tidy().onExistingShelves(all.filter { it.id !in ids }).copy(updatedAt = time)
        val moved = languages.map {
            it.copy(
                title = if (changed.title != before.title) changed.title else it.title,
                category = if (changed.category != before.category) changed.category else it.category,
                subCategory = if (changed.subCategory != before.subCategory) changed.subCategory else it.subCategory,
            )
        }.filter { it !in languages }.map { it.copy(updatedAt = time) } +
            joined.map { it.copy(category = changed.category, subCategory = changed.subCategory) }
                .filter { it !in joined }.map { it.copy(updatedAt = time) }
        dao.update(changed.toEntity(), changed.volumeRows(), others = moved.map { it.toEntity() })
        changed
    }

    /**
     * Gives a book its first cover. This is not a change of mine, so the book does not count as edited.
     */
    suspend fun attachCover(book: Book, looks: Looks) = lock.withLock<Unit> {
        dao.attachCover(book.id, book.createdAt, looks.coverPath, looks.spineColor, looks.spineTextColor)
    }

    /** Returns the book as it was at that moment, for [putBack]. Null if it was gone already. */
    suspend fun remove(book: Book): Book? = lock.withLock {
        val stored = get(book)
        if (stored != null) dao.delete(book.id, book.createdAt)
        stored
    }

    /** Undoes [remove]: puts the book back exactly as it was, with the same id. */
    suspend fun putBack(book: Book) = lock.withLock<Unit> {
        require(book.id != 0L) { "This book was never stored" }
        dao.insert(book.toEntity(), book.volumeRows())
    }

    /**
     * Puts other books in the place of all of mine, with the ids they have. For restoring a backup.
     *
     * [prepare] gets my library as it is now and returns the new one. Until that is stored every other
     * change waits, so nothing can be added after [prepare] has copied the old library.
     */
    suspend fun replaceAll(prepare: suspend (now: List<Book>) -> List<Book>) = lock.withLock {
        val library = prepare(books.first())
        dao.replaceAll(library.map { it.toEntity() }, library.flatMap { it.volumeRows() })
    }

    /** After a restore another book can have the same id, but not the same time as well. */
    private fun Book.isStill(other: Book) = id == other.id && createdAt == other.createdAt

    /** Typing "manga" joins the "Manga" I already have. */
    private fun Book.onExistingShelves(others: List<Book>) = copy(
        category = joinShelf(category, others.map { it.category }),
        subCategory = joinShelf(subCategory, others.map { it.subCategory }),
    )

    private fun Book.volumeRows() = volumes.map { it.toEntity(id) }

    /** Trims what I typed and keeps the fields in line with the rules in docs/SPEC.md. */
    private fun Book.tidy(): Book {
        require(title.isNotBlank()) { "A book needs a title" }
        require(rating in 0..5) { "A rating is 0 to 5, not $rating" }
        require(volumes.all { it.number in 1..MAX_VOLUME } && volumesOut <= MAX_VOLUME) { "Volumes are numbered from 1 to $MAX_VOLUME" }
        require(isSeries || volumes.isEmpty()) { "Only a series has volumes" }
        val clean = withCleanText()
        require(clean.fits) { "A text is too long" }
        return clean.copy(
            // A gift is a copy to give away, so it is never mine.
            owned = owned && !isSeries && !isGift,
            isGift = isGift && !isSeries,
            isbn = isbn?.trim()?.takeIf { it.isNotEmpty() && !isSeries },
            // I cannot own a volume that is not out.
            volumesOut = if (isSeries) maxOf(volumesOut, volumes.maxOfOrNull { it.number } ?: 0) else 0,
        )
    }
}
