package app.shelf.books.domain

/** What I have typed on a book's page but not saved yet. */
data class BookDraft(
    val bookId: Long,
    val title: String,
    val author: String,
    val category: String,
    val subCategory: String,
    val language: String,
    val why: String,
    val opinion: String,
    val rating: Int,
    val link: String,
    val volumesOut: Int,
    val ownedVolumes: Set<Int>,
    val pageCount: Int? = null,
    val looks: Looks = Looks(),
) {
    /** Outer spaces are not a change, because they are never stored. */
    fun changes(book: Book): Boolean = copy(
        title = title.trim(),
        author = author.trim(),
        category = category.trim(),
        subCategory = subCategory.trim(),
        language = language.trim(),
        why = why.trim(),
        opinion = opinion.trim(),
        link = link.trim(),
    ) != of(book)

    /** The book as it will be once this is saved. Whatever the page does not show stays as it is. */
    fun applyTo(book: Book): Book = book.copy(
        title = title,
        author = author,
        category = category,
        subCategory = subCategory,
        language = language,
        why = why,
        opinion = opinion,
        rating = rating,
        link = link,
        volumesOut = volumesOut,
        volumes = if (book.isSeries) {
            // A volume that turned out not to be out must go, or it would raise volumesOut again.
            book.volumes.withOwned(ownedVolumes).filter { it.owned || it.number <= volumesOut }
        } else {
            book.volumes
        },
        pageCount = pageCount,
    ).withLooks(looks)

    /**
     * The same changes on a newer version of the book. What I changed since [from] stays, and
     * everything else is as it now stands in [to].
     */
    fun onto(from: Book, to: Book): BookDraft {
        val old = of(from)
        val new = of(to)
        fun <T> mine(field: (BookDraft) -> T): T = field(this).let { if (it == field(old)) field(new) else it }
        return BookDraft(
            bookId = bookId,
            title = mine { it.title },
            author = mine { it.author },
            category = mine { it.category },
            subCategory = mine { it.subCategory },
            language = mine { it.language },
            why = mine { it.why },
            opinion = mine { it.opinion },
            rating = mine { it.rating },
            link = mine { it.link },
            volumesOut = mine { it.volumesOut },
            // Each volume is a change of its own.
            ownedVolumes = new.ownedVolumes + (ownedVolumes - old.ownedVolumes) - (old.ownedVolumes - ownedVolumes),
            pageCount = mine { it.pageCount },
            looks = mine { it.looks },
        )
    }

    companion object {
        fun of(book: Book) = BookDraft(
            bookId = book.id,
            title = book.title,
            author = book.author,
            category = book.category,
            subCategory = book.subCategory,
            language = book.language,
            why = book.why,
            opinion = book.opinion,
            rating = book.rating,
            link = book.link,
            volumesOut = book.volumesOut,
            ownedVolumes = book.ownedVolumes.toSet(),
            pageCount = book.pageCount,
            looks = book.looks,
        )
    }
}

/** Ticks exactly [owned]. A volume I untick keeps its ISBN and spine photo, in case it was a mistake. */
fun List<Volume>.withOwned(owned: Set<Int>): List<Volume> {
    val known = associateBy { it.number }
    val kept = filter { it.number !in owned && (!it.owned || it.isbn != null || it.spinePath != null) }
        .map { it.copy(owned = false) }
    val ticked = owned.map { known[it]?.copy(owned = true) ?: Volume(it, owned = true) }
    return (kept + ticked).sortedBy { it.number }
}

/** The address to open for a link I pasted, or null if it is not a web address. */
fun webAddress(link: String): String? {
    val text = link.trim()
    if (text.isEmpty() || text.any { it.isWhitespace() }) return null
    val scheme = Regex("""^([a-zA-Z][a-zA-Z0-9+.-]*):(?!\d)""").find(text)?.groupValues?.get(1)
    return when {
        scheme == null -> if ('.' in text) "https://$text" else null
        scheme.lowercase() in setOf("http", "https") -> text
        // Anything else could start another app in ways I did not ask for.
        else -> null
    }
}
