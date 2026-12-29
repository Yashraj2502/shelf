package app.shelf.books.ui.shelf

import app.shelf.books.domain.Book
import app.shelf.books.domain.SeriesShelf
import app.shelf.books.domain.ShelfCategory
import app.shelf.books.domain.SubShelf

/** The shelf as a flat list, so that only the part on screen has to be drawn. */
sealed interface ShelfItem {
    val key: String

    data class CategoryHeading(val category: ShelfCategory, val open: Boolean, val first: Boolean) : ShelfItem {
        override val key = "category\n${category.key}"
    }

    data class SubHeading(val sub: SubShelf, val open: Boolean, val first: Boolean) : ShelfItem {
        override val key = "sub\n${sub.key}"
    }

    data class SeriesHeading(val series: SeriesShelf, val open: Boolean, val first: Boolean) : ShelfItem {
        override val key = "series\n${series.key}"
    }

    /** One row of spines, with the shelf it stands on. */
    data class Spines(override val key: String, val books: List<Book>) : ShelfItem

    /** The volumes of one series, with the shelf they stand on. */
    data class Volumes(override val key: String, val series: SeriesShelf) : ShelfItem

    /** One row of covers. [last] is true for the bottom row of a shelf. */
    data class Covers(override val key: String, val covers: List<Cover>, val last: Boolean) : ShelfItem

    /** A closed shelf: a thin strip in the colours of its books. */
    data class Strip(override val key: String, val books: List<Book>) : ShelfItem
}

/** The books in this part of the list. Empty for a heading. */
val ShelfItem.books: List<Book>
    get() = when (this) {
        is ShelfItem.Spines -> books
        is ShelfItem.Volumes -> series.languages
        is ShelfItem.Strip -> books
        is ShelfItem.Covers -> covers.flatMap {
            when (it) {
                is Cover.Single -> listOf(it.book)
                is Cover.Series -> it.series.languages
            }
        }
        is ShelfItem.CategoryHeading, is ShelfItem.SubHeading, is ShelfItem.SeriesHeading -> emptyList()
    }

/** A book, or a whole series, shown by its cover. */
sealed interface Cover {
    data class Single(val book: Book) : Cover
    data class Series(val series: SeriesShelf) : Cover
}

/** [coversPerRow] is null when the books stand as spines. */
fun shelfItems(
    shelves: List<ShelfCategory>,
    closed: Set<String>,
    coversPerRow: Int?,
): List<ShelfItem> = buildList {
    shelves.forEachIndexed { i, category ->
        val open = category.key !in closed
        add(ShelfItem.CategoryHeading(category, open, first = i == 0))
        if (!open) {
            add(ShelfItem.Strip("strip\n${category.key}", category.books))
            return@forEachIndexed
        }
        category.subs.forEachIndexed { j, sub ->
            // Without a heading there is nothing to open it with again, so it cannot be closed.
            val subOpen = sub.name == null || sub.key !in closed
            if (sub.name != null) add(ShelfItem.SubHeading(sub, subOpen, first = j == 0))
            when {
                !subOpen -> add(ShelfItem.Strip("strip\n${sub.key}", sub.books))
                coversPerRow != null -> addCovers(sub, coversPerRow)
                else -> addSpines(sub, closed)
            }
        }
    }
}

private fun MutableList<ShelfItem>.addSpines(sub: SubShelf, closed: Set<String>) {
    val singles = sub.singles
    if (singles.isNotEmpty()) add(ShelfItem.Spines("spines\n${sub.key}", singles))
    sub.series.forEachIndexed { i, series ->
        val open = series.key !in closed
        add(ShelfItem.SeriesHeading(series, open, first = i == 0 && singles.isEmpty()))
        add(
            if (open) {
                ShelfItem.Volumes("volumes\n${series.key}", series)
            } else {
                ShelfItem.Strip("strip\n${series.key}", series.languages)
            },
        )
    }
}

private fun MutableList<ShelfItem>.addCovers(sub: SubShelf, perRow: Int) {
    val series = sub.series.associateBy { it.languages.first().id }
    // Keeps single books and series in one A to Z order. A second language has no cover of its own.
    val covers = sub.books.mapNotNull { book ->
        if (book.isSeries) series[book.id]?.let { Cover.Series(it) } else Cover.Single(book)
    }
    val rows = covers.chunked(perRow)
    rows.forEachIndexed { row, inRow ->
        add(ShelfItem.Covers("covers\n${sub.key}\n$row", inRow, last = row == rows.lastIndex))
    }
}
