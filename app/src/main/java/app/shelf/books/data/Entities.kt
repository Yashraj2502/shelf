package app.shelf.books.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Relation
import app.shelf.books.domain.Book
import app.shelf.books.domain.Volume

// Changing anything in this file changes the database. It then needs a new version number in
// ShelfDatabase and a tested migration, or existing libraries cannot be opened.

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val title: String,
    val author: String,
    val category: String,
    val subCategory: String,
    val language: String,
    val isSeries: Boolean,
    val volumesOut: Int,
    val owned: Boolean,
    val isGift: Boolean,
    val why: String,
    val opinion: String,
    val rating: Int,
    val link: String,
    val isbn: String?,
    val coverPath: String?,
    val spinePath: String?,
    val spineColor: Int?,
    val spineTextColor: Int?,
    val pageCount: Int?,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "volumes",
    primaryKeys = ["bookId", "number"],
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class VolumeEntity(
    val bookId: Long,
    val number: Int,
    val owned: Boolean,
    val isbn: String?,
    val spinePath: String?,
)

data class BookWithVolumes(
    @Embedded val book: BookEntity,
    @Relation(parentColumn = "id", entityColumn = "bookId") val volumes: List<VolumeEntity>,
)

fun BookWithVolumes.toBook() = with(book) {
    Book(
        id = id,
        title = title,
        author = author,
        category = category,
        subCategory = subCategory,
        language = language,
        isSeries = isSeries,
        volumesOut = volumesOut,
        owned = owned,
        isGift = isGift,
        why = why,
        opinion = opinion,
        rating = rating,
        link = link,
        isbn = isbn,
        coverPath = coverPath,
        spinePath = spinePath,
        spineColor = spineColor,
        spineTextColor = spineTextColor,
        pageCount = pageCount,
        createdAt = createdAt,
        updatedAt = updatedAt,
        volumes = volumes.sortedBy { it.number }.map { Volume(it.number, it.owned, it.isbn, it.spinePath) },
    )
}

fun Book.toEntity() = BookEntity(
    id = id,
    title = title,
    author = author,
    category = category,
    subCategory = subCategory,
    language = language,
    isSeries = isSeries,
    volumesOut = volumesOut,
    owned = owned,
    isGift = isGift,
    why = why,
    opinion = opinion,
    rating = rating,
    link = link,
    isbn = isbn,
    coverPath = coverPath,
    spinePath = spinePath,
    spineColor = spineColor,
    spineTextColor = spineTextColor,
    pageCount = pageCount,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Volume.toEntity(bookId: Long) = VolumeEntity(bookId, number, owned, isbn, spinePath)
