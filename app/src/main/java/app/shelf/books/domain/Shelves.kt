package app.shelf.books.domain

import java.util.Locale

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

private const val UNSORTED = "unsorted"
private const val OTHER = "other"

/** A shelf typed as [last] is the same as no shelf. */
private fun groupKey(name: String, last: String): String = shelfKey(name).let { if (it == last) "" else it }

fun isUnsorted(category: String): Boolean = groupKey(category, UNSORTED).isEmpty()

/** The keys of every shelf that has to be open for [book] to be seen. */
fun shelvesOf(book: Book): Set<String> {
    val category = groupKey(book.category, UNSORTED)
    val sub = "$category\n${groupKey(book.subCategory, OTHER)}"
    return setOfNotNull(category, sub, "$sub\n${matchKey(book.title)}".takeIf { book.isSeries })
}

/** With more categories than this, the letters down the side show by themselves. */
private const val MANY_CATEGORIES = 15

/** [choice] is what I set in Settings, or null if the app decides. */
fun showsLetters(choice: Boolean?, categories: Int): Boolean = choice ?: (categories > MANY_CATEGORIES)

/** What to remember after I used the switch: nothing, if it now says what would happen by itself. */
fun lettersChoice(shown: Boolean, categories: Int): Boolean? = shown.takeIf { it != showsLetters(null, categories) }

private val leadingThe = Regex("""^the\s+""", RegexOption.IGNORE_CASE)

/** What stands for a category in the strip of letters. "The Arts" stands under A, as on the shelf. */
fun firstLetter(name: String): String =
    name.trim().replace(leadingThe, "").let { if (it.isEmpty()) "" else String(Character.toChars(it.codePointAt(0))) }.uppercase(Locale.ROOT)

/** Sorts the whole library into categories and sub-categories, as they stand on the shelf. */
fun arrangeShelves(books: List<Book>): List<ShelfCategory> =
    group(ShelfOrder.sort(books), last = UNSORTED) { it.category }.map { category ->
        val subs = group(category.books, last = OTHER) { it.subCategory }
        val usesSubs = subs.any { it.name.isNotEmpty() }
        ShelfCategory(
            key = category.key,
            name = category.name,
            books = category.books,
            subs = subs.map { SubShelf("${category.key}\n${it.key}", if (usesSubs) it.name else null, it.books) },
        )
    }

private data class Group(val key: String, val name: String, val books: List<Book>)

/** Groups without regard to case. */
private fun group(books: List<Book>, last: String, shelf: (Book) -> String): List<Group> {
    val groups = books
        .groupBy { groupKey(shelf(it), last) }
        .map { (key, inGroup) -> Group(key, if (key.isEmpty()) "" else shelf(inGroup.first()).trim(), inGroup) }
        .associateBy { it.name }
    return ShelfOrder.sortShelves(groups.keys).map { groups.getValue(it) }
}
