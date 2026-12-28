package app.shelf.books.domain

/** One title in one language. Two languages of a series are two books with the same title. */
data class Book(
    /** 0 until the book has been stored. */
    val id: Long = 0,
    val title: String,
    val author: String = "",
    /** Empty means "Unsorted". */
    val category: String = "",
    val subCategory: String = "",
    val language: String = "",
    val isSeries: Boolean = false,
    /** Series only: how many volumes are out so far. */
    val volumesOut: Int = 0,
    /** Single books only. Use [isOwned] to ask whether I have it. */
    val owned: Boolean = false,
    /** A copy to buy for someone else. */
    val isGift: Boolean = false,
    val why: String = "",
    val opinion: String = "",
    /** 0 is unrated, otherwise 1 to 5. */
    val rating: Int = 0,
    val link: String = "",
    /** Single books only. The volumes of a series have their own. */
    val isbn: String? = null,
    val coverPath: String? = null,
    val spinePath: String? = null,
    val spineColor: Int? = null,
    val spineTextColor: Int? = null,
    val pageCount: Int? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val volumes: List<Volume> = emptyList(),
) {
    val ownedVolumes: List<Int> get() = volumes.filter { it.owned }.map { it.number }.sorted()

    val looks: Looks get() = Looks(coverPath, spineColor, spineTextColor)

    fun withLooks(looks: Looks) =
        copy(coverPath = looks.coverPath, spineColor = looks.spineColor, spineTextColor = looks.spineTextColor)

    /** A series is owned when I have at least one volume. */
    val isOwned: Boolean get() = if (isSeries) volumes.any { it.owned } else owned
}

/** How a book looks when it has a cover. */
data class Looks(val coverPath: String? = null, val spineColor: Int? = null, val spineTextColor: Int? = null)

data class Volume(
    val number: Int,
    val owned: Boolean,
    val isbn: String? = null,
    val spinePath: String? = null,
)
