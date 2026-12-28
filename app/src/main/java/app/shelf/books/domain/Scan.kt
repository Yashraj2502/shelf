package app.shelf.books.domain

/** The very book I hold in my hand, as Open Library describes it. */
data class Edition(
    val isbn: String,
    val found: Found,
    /** Null for a single book. */
    val volume: Int? = null,
    val language: String? = null,
)

/** What my library says about a scanned book. */
sealed interface ScanMatch {
    /** I have it already. [volume] is null for a single book. */
    data class Owned(val book: Book, val volume: Int?) : ScanMatch

    /** A single book on my list to buy. */
    data class ToBuy(val book: Book) : ScanMatch

    /** The next piece of a series I collect. */
    data class Missing(val book: Book, val volume: Int) : ScanMatch

    /** [joins] is the same series in another language. */
    data class New(val joins: Book? = null) : ScanMatch
}

/** A book I scanned before is known by its number, so nobody has to be asked about it. */
fun findIsbn(isbn: String, library: List<Book>): ScanMatch? {
    for (book in library.filter { !it.isGift }) {
        if (book.isSeries) {
            val volume = book.volumes.find { it.isbn == isbn } ?: continue
            return if (volume.owned) ScanMatch.Owned(book, volume.number) else ScanMatch.Missing(book, volume.number)
        }
        if (book.isbn == isbn) return if (book.owned) ScanMatch.Owned(book, null) else ScanMatch.ToBuy(book)
    }
    return null
}

fun Edition.check(library: List<Book>): ScanMatch {
    val same = ShelfOrder.sort(library.filter { !it.isGift && it.isSeries == (volume != null) && sameTitle(it.title, found.title) })
    // A book without a language could be in any.
    val fitting = same.filter { language != null && shelfKey(it.language) == shelfKey(language) }
        .ifEmpty { same.filter { it.language.isEmpty() || language == null } }
    if (volume == null) {
        val book = fitting.find { it.owned } ?: fitting.firstOrNull() ?: return ScanMatch.New()
        return if (book.owned) ScanMatch.Owned(book, null) else ScanMatch.ToBuy(book)
    }
    val book = fitting.firstOrNull() ?: return ScanMatch.New(joins = same.firstOrNull())
    return if (volume in book.ownedVolumes) ScanMatch.Owned(book, volume) else ScanMatch.Missing(book, volume)
}

/** Where a new book goes: beside its other language, or on the shelf that its subjects suggest. */
fun Edition.shelf(match: ScanMatch.New, library: List<Book>): ShelfName =
    match.joins?.let { ShelfName(it.category, it.subCategory) } ?: shelfFor(found.subjects, library) ?: ShelfName("")

/** The new book to store. It is mine, because I hold it in my hand. */
fun Edition.toBook(shelf: ShelfName) = Book(
    title = found.title,
    author = found.author,
    category = shelf.category,
    subCategory = shelf.subCategory,
    // Only a series can stand in one row in two languages.
    language = if (volume != null) language.orEmpty() else "",
    isSeries = volume != null,
    volumesOut = volume ?: 0,
    owned = volume == null,
    isbn = isbn.takeIf { volume == null },
    pageCount = found.pageCount.takeIf { volume == null },
    volumes = listOfNotNull(volume?.let { Volume(it, owned = true, isbn = isbn) }),
)

/** The same as a form on Add, to correct something first. */
fun Edition.toNewBook() = NewBook(
    title = found.title,
    series = volume != null,
    owned = volume == null,
    volumesOwned = volume?.toString().orEmpty(),
    language = if (volume != null) language.orEmpty() else "",
    found = found.copy(isSeries = volume != null),
    isbn = isbn,
)

fun Book.withVolume(number: Int, isbn: String? = null) = copy(
    volumes = volumes.withOwned(ownedVolumes.toSet() + number)
        .map { if (it.number == number && isbn != null) it.copy(isbn = isbn) else it },
)

/** Undoes [withVolume], and nothing else that changed since. [stored] is the book right after it, [before] right before. */
fun Book.takeBack(number: Int, before: Book, stored: Book) = copy(
    volumes = volumes.filter { it.number != number } + listOfNotNull(before.volumes.find { it.number == number }),
    // A volume that nobody had heard of also raised how many are out.
    volumesOut = if (volumesOut == stored.volumesOut) before.volumesOut else volumesOut,
)
