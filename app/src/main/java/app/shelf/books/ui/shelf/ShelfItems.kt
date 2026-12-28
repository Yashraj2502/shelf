package app.shelf.books.ui.shelf

import app.shelf.books.domain.Book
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

    /** One row of spines, with the shelf it stands on. */
    data class Spines(override val key: String, val books: List<Book>) : ShelfItem

    /** One row of covers. [last] is true for the bottom row of a shelf. */
    data class Covers(override val key: String, val books: List<Book>, val last: Boolean) : ShelfItem

    /** A closed shelf: a thin strip in the colours of its books. */
    data class Strip(override val key: String, val books: List<Book>) : ShelfItem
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
                coversPerRow != null -> {
                    val rows = sub.books.chunked(coversPerRow)
                    rows.forEachIndexed { row, books ->
                        add(ShelfItem.Covers("covers\n${sub.key}\n$row", books, last = row == rows.lastIndex))
                    }
                }
                else -> add(ShelfItem.Spines("spines\n${sub.key}", sub.books))
            }
        }
    }
}
