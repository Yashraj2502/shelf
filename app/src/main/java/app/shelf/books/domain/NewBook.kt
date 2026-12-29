package app.shelf.books.domain

/** What I have typed on Add but not saved yet. */
data class NewBook(
    val title: String = "",
    val author: String = "",
    /** Null until I touch the switch. Until then the app decides. */
    val series: Boolean? = null,
    val owned: Boolean = false,
    /** I want this copy for someone else. Only counts while [NewBookCheck.canBeGift]. */
    val gift: Boolean = false,
    /** As typed, such as "1-5, 7". */
    val volumesOwned: String = "",
    val volumesOut: String = "",
    val why: String = "",
    val link: String = "",
    val category: String = "",
    val subCategory: String = "",
    val language: String = "",
    val filled: Filled = Filled(),
    /** The suggestion I picked. */
    val found: Found? = null,
    /** From the barcode, if I came here from scanning. */
    val isbn: String? = null,
) {
    /** The suggestion, as long as the title is still the one I picked. */
    val details: Found? get() = found?.takeIf { sameTitle(it.title, title) }

    val hasTitle: Boolean get() = title.isNotBlank()

    /** Nothing here is mine, so there is nothing to keep. */
    val isEmpty: Boolean get() = this == NewBook()
}

/** What the app filled in by itself. It may change that again, but never what I typed. */
data class Filled(val author: String = "", val category: String = "", val subCategory: String = "")

/** A book in my library that the new one repeats. */
sealed interface Match {
    data class Owned(val book: Book) : Match

    /** Already on my list to buy. */
    data class ToBuy(val book: Book) : Match

    /** A series I collect, in the language I typed, or in any if I typed none. */
    data class Collected(val series: List<Book>) : Match {
        val languages: List<String> get() = series.map { it.language }.filter { it.isNotEmpty() }
    }
}

/** What my library says about the book I am typing. */
data class NewBookCheck(
    val isSeries: Boolean = false,
    val match: Match? = null,
    /** What to fill in, from a book with the same title or else from the lookup. */
    val filled: Filled = Filled(),
    /** The same series in another language. The new one joins its shelf. */
    val joins: Book? = null,
    /** The category, if there is no such shelf yet. */
    val newShelf: String? = null,
    /** The volumes I have, or null when they cannot be read. */
    val volumes: List<Int>? = emptyList(),
    /** How many are out, or null when that cannot be read. */
    val out: Int? = 0,
    val isGift: Boolean = false,
    val canSave: Boolean = false,
) {
    /** Gifts are single books, and only a book that I have or already want needs to be marked as one. */
    val canBeGift: Boolean get() = match is Match.Owned || match is Match.ToBuy
}

private val seriesShelves = listOf("manga", "light novel")

/** Compares what I typed with my library. */
fun NewBook.check(library: List<Book>): NewBookCheck {
    // A gift says nothing about what I have myself.
    val sameTitle = if (hasTitle) library.filter { !it.isGift && sameTitle(it.title, title) } else emptyList()
    val isSeries = series ?: when {
        sameTitle.isNotEmpty() -> sameTitle.all { it.isSeries }
        details != null -> details!!.isSeries
        else -> seriesShelves.any { it in shelfKey(category) }
    }

    // "Emma" the novel and "Emma" the manga are different things.
    val sameKind = ShelfOrder.sort(sameTitle.filter { it.isSeries == isSeries })
    val sameLanguage = sameKind.filter { language.isBlank() || shelfKey(it.language) == shelfKey(language) }
    val match = when {
        sameLanguage.isEmpty() -> null
        isSeries -> Match.Collected(sameLanguage)
        else -> sameLanguage.find { it.owned }?.let(Match::Owned) ?: Match.ToBuy(sameLanguage.first())
    }
    val joins = sameKind.firstOrNull()?.takeIf { isSeries && match == null }
    val volumes = if (isSeries) Volumes.parse(volumesOwned) else emptyList()
    val out = if (isSeries) readOut(volumesOut) else 0
    val isGift = gift && (match is Match.Owned || match is Match.ToBuy)
    val allowed = when (match) {
        null -> true
        is Match.Owned -> isGift
        // "I already have it" then marks the one on my list as mine.
        is Match.ToBuy -> isGift || owned
        is Match.Collected -> false
    }
    return NewBookCheck(
        isSeries = isSeries,
        match = match,
        filled = sameKind.firstOrNull()?.let { Filled(it.author, it.category, it.subCategory) }
            ?: details?.let {
                val shelf = shelfFor(it.subjects, library)
                Filled(it.author, shelf?.category.orEmpty(), shelf?.subCategory.orEmpty())
            }
            ?: Filled(),
        joins = joins,
        newShelf = joinShelf(category, library.map { it.category }).takeIf { name ->
            joins == null && !isUnsorted(name) && library.none { it.category == name }
        },
        volumes = volumes,
        out = out,
        isGift = isGift,
        canSave = hasTitle && allowed && volumes != null && out != null,
    )
}

/** Empty means that I do not know, so the highest volume I have counts. */
private fun readOut(text: String): Int? {
    val typed = text.trim()
    if (typed.isEmpty()) return 0
    return typed.takeIf { it.length <= 3 && it.all { digit -> digit in '0'..'9' } }?.toInt()?.takeIf { it > 0 }
}

/** The new book to store. Only for a [check] that can be saved and marks no other book as mine. */
fun NewBook.toBook(check: NewBookCheck): Book = Book(
    title = title,
    author = author,
    category = check.joins?.category ?: category,
    subCategory = check.joins?.subCategory ?: subCategory,
    language = language,
    isSeries = check.isSeries,
    volumesOut = check.out ?: 0,
    owned = owned && !check.isSeries && !check.isGift,
    isGift = check.isGift,
    why = why,
    link = link,
    pageCount = details?.pageCount?.takeUnless { check.isSeries },
    isbn = isbn.takeUnless { check.isSeries || check.isGift },
    // I scanned one book, so the number belongs to a volume only if there is one.
    volumes = check.volumes.orEmpty().let { all -> all.map { Volume(it, owned = true, isbn = isbn.takeIf { all.size == 1 }) } },
)

/** Takes back what [markOwned] did, and nothing I changed since. [stored] is the book right after it, [before] right before. */
fun Book.notMarked(before: Book, stored: Book): Book =
    BookDraft.of(this).onto(from = stored, to = before).applyTo(this)
        .copy(owned = before.owned, isbn = if (isbn == stored.isbn) before.isbn else isbn)

/** The book from my list, now mine, with what I typed added to it. Nothing I wrote before is lost. */
fun NewBook.markOwned(saved: Book): Book {
    val newLink = link.trim()
    val spareLink = newLink.takeIf { saved.link.isNotBlank() && it != saved.link }
    return saved.copy(
        owned = true,
        isbn = saved.isbn ?: isbn,
        author = author.ifBlank { saved.author },
        category = category.ifBlank { saved.category },
        subCategory = subCategory.ifBlank { saved.subCategory },
        why = listOfNotNull(saved.why, why.trim().takeIf { it != saved.why }, spareLink)
            .filter { it.isNotBlank() }
            .joinToString("\n"),
        link = saved.link.ifBlank { newLink },
    )
}
