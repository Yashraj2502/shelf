package app.shelf.books.domain

/** A category, with its books A to Z. An empty [name] means "Unsorted". */
data class ShelfCategory(val key: String, val name: String, val books: List<Book>, val subs: List<SubShelf>) {
    val count: Int get() = countTitles(books)
}

/** Part of a category. [name] is null when the category has no sub-categories, and empty for "Other". */
data class SubShelf(val key: String, val name: String?, val books: List<Book>) {
    val count: Int get() = countTitles(books)
    val singles: List<Book> get() = books.filterNot { it.isSeries }

    val series: List<SeriesShelf>
        get() = books.filter { it.isSeries }
            .groupBy { matchKey(it.title) }
            .map { (title, languages) -> SeriesShelf("$key\n$title", languages) }
}

/** A series, in every language I have it in. They share one row. */
data class SeriesShelf(val key: String, val languages: List<Book>) {
    val name: String get() = languages.first().title
    val why: String get() = languages.firstOrNull { it.why.isNotBlank() }?.why.orEmpty()
}

/** Two languages of a series count as one title. */
private fun countTitles(books: List<Book>): Int {
    val (series, singles) = books.partition { it.isSeries }
    return singles.size + series.distinctBy { matchKey(it.title) }.size
}

/** Sorts the whole library into categories and sub-categories, as they stand on the shelf. */
fun arrangeShelves(books: List<Book>): List<ShelfCategory> =
    group(ShelfOrder.sort(books), last = "unsorted") { it.category }.map { category ->
        val subs = group(category.books, last = "other") { it.subCategory }
        val usesSubs = subs.any { it.name.isNotEmpty() }
        ShelfCategory(
            key = category.key,
            name = category.name,
            books = category.books,
            subs = subs.map { SubShelf("${category.key}\n${it.key}", if (usesSubs) it.name else null, it.books) },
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
