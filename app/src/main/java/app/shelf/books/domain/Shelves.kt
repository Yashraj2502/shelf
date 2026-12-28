package app.shelf.books.domain

/** A category, with its books A to Z. An empty [name] means "Unsorted". */
data class ShelfCategory(val key: String, val name: String, val books: List<Book>, val subs: List<SubShelf>)

/** Part of a category. [name] is null when the category has no sub-categories, and empty for "Other". */
data class SubShelf(val key: String, val name: String?, val books: List<Book>)

/** Sorts the whole library into categories and sub-categories, as they stand on the shelf. */
fun arrangeShelves(books: List<Book>): List<ShelfCategory> =
    group(ShelfOrder.sort(books), last = "unsorted") { it.category }.map { (key, name, inCategory) ->
        val subs = group(inCategory, last = "other") { it.subCategory }
        val usesSubs = subs.any { it.name.isNotEmpty() }
        ShelfCategory(
            key = key,
            name = name,
            books = inCategory,
            subs = subs.map { SubShelf("$key\n${it.key}", if (usesSubs) it.name else null, it.books) },
        )
    }

private data class Group(val key: String, val name: String, val books: List<Book>)

/** Groups without regard to case. A shelf typed as [last] joins the books that have none. */
private fun group(books: List<Book>, last: String, shelf: (Book) -> String): List<Group> {
    val groups = books
        .groupBy { book -> shelfKey(shelf(book)).let { if (it == last) "" else it } }
        .map { (key, inGroup) -> Group(key, if (key.isEmpty()) "" else shelf(inGroup.first()).trim(), inGroup) }
        .associateBy { it.name }
    return ShelfOrder.sortShelves(groups.keys).map { groups.getValue(it) }
}
