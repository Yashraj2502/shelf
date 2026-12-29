package app.shelf.books.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class BookDao {
    @Transaction
    @Query("SELECT * FROM books")
    abstract fun watchAll(): Flow<List<BookWithVolumes>>

    @Transaction
    @Query("SELECT * FROM books WHERE id = :id")
    abstract suspend fun get(id: Long): BookWithVolumes?

    @Insert
    protected abstract suspend fun insertBook(book: BookEntity): Long

    @Insert
    protected abstract suspend fun insertVolumes(volumes: List<VolumeEntity>)

    @Update
    protected abstract suspend fun updateBook(book: BookEntity): Int

    @Query("DELETE FROM volumes WHERE bookId = :bookId")
    protected abstract suspend fun deleteVolumes(bookId: Long)

    @Query("DELETE FROM books WHERE id = :id AND createdAt = :createdAt")
    abstract suspend fun delete(id: Long, createdAt: Long): Int

    /** Leaves a cover alone that is already there. Returns 0 if there was one, or if the book is gone. */
    @Query(
        "UPDATE books SET coverPath = :path, spineColor = :color, spineTextColor = :textColor " +
            "WHERE id = :id AND createdAt = :createdAt AND coverPath IS NULL",
    )
    abstract suspend fun attachCover(id: Long, createdAt: Long, path: String?, color: Int?, textColor: Int?): Int

    /** Stores a new book and its volumes together, or nothing at all. Returns the book's id. */
    @Transaction
    open suspend fun insert(book: BookEntity, volumes: List<VolumeEntity>): Long {
        val id = insertBook(book)
        insertVolumes(volumes.map { it.copy(bookId = id) })
        return id
    }

    @Query("DELETE FROM books")
    protected abstract suspend fun deleteAll()

    /** Replaces the whole library, or changes nothing at all. */
    @Transaction
    open suspend fun replaceAll(books: List<BookEntity>, volumes: List<VolumeEntity>) {
        deleteAll()
        for (book in books) insertBook(book)
        insertVolumes(volumes)
    }

    /** Replaces a book and its volumes, and the rows of [others] without theirs. All of it, or nothing at all. */
    @Transaction
    open suspend fun update(book: BookEntity, volumes: List<VolumeEntity>, others: List<BookEntity>) {
        check(updateBook(book) == 1) { "There is no book with id ${book.id}" }
        deleteVolumes(book.id)
        insertVolumes(volumes)
        for (other in others) check(updateBook(other) == 1) { "There is no book with id ${other.id}" }
    }
}
