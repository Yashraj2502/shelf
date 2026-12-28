package app.shelf.books.data

import app.shelf.books.domain.Book
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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
    val books: Flow<List<Book>> = dao.watchAll().map { rows -> rows.map { it.toBook() } }

    suspend fun get(id: Long): Book? = dao.get(id)?.toBook()

    /** Stores a new book and returns it with its id. */
    suspend fun add(book: Book): Book {
        require(book.id == 0L) { "This book is already stored" }
        val time = now()
        val new = book.tidy().copy(createdAt = time, updatedAt = time)
        return new.copy(id = dao.insert(new.toEntity(), new.volumeRows()))
    }

    suspend fun save(book: Book): Book {
        val changed = book.tidy().copy(updatedAt = now())
        dao.update(changed.toEntity(), changed.volumeRows())
        return changed
    }

    suspend fun remove(id: Long) {
        dao.delete(id)
    }

    /** Undoes [remove]: puts the book back exactly as it was, with the same id. */
    suspend fun putBack(book: Book) {
        require(book.id != 0L) { "This book was never stored" }
        dao.insert(book.toEntity(), book.volumeRows())
    }

    private fun Book.volumeRows() = volumes.map { it.toEntity(id) }

    /** Trims what I typed and keeps the fields in line with the rules in docs/SPEC.md. */
    private fun Book.tidy(): Book {
        require(title.isNotBlank()) { "A book needs a title" }
        require(rating in 0..5) { "A rating is 0 to 5, not $rating" }
        require(volumes.all { it.number >= 1 }) { "Volumes are numbered from 1" }
        require(isSeries || volumes.isEmpty()) { "Only a series has volumes" }
        return copy(
            title = title.trim(),
            author = author.trim(),
            category = category.trim(),
            subCategory = subCategory.trim(),
            language = language.trim(),
            why = why.trim(),
            opinion = opinion.trim(),
            link = link.trim(),
            owned = owned && !isSeries,
            isbn = isbn?.trim()?.takeIf { it.isNotEmpty() && !isSeries },
            // I cannot own a volume that is not out.
            volumesOut = if (isSeries) maxOf(volumesOut, volumes.maxOfOrNull { it.number } ?: 0) else 0,
        )
    }
}
