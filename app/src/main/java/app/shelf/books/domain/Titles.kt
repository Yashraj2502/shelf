package app.shelf.books.domain

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

private val leadingThe = Regex("""^the\s+""")

private fun simplify(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFKC).trim().lowercase(Locale.ROOT)

/**
 * What two titles are compared by: lower case, no leading "the", only letters and digits of any script.
 *
 * Marks that belong to a letter are kept, because in scripts such as Hindi they are the vowels.
 */
fun matchKey(title: String): String {
    val simple = simplify(title)
    val key = StringBuilder()
    simple.replace(leadingThe, "").codePoints().forEach { char ->
        val isMark = when (Character.getType(char).toByte()) {
            Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK -> true
            else -> false
        }
        if (Character.isLetterOrDigit(char) || isMark) key.appendCodePoint(char)
    }
    // A title made only of signs, such as "?!", would otherwise match every other one like it.
    return key.toString().ifEmpty { simple }
}

fun sameTitle(a: String, b: String): Boolean = matchKey(a) == matchKey(b)

/** One Latin letter or two could be anything. In Japanese, two characters can be a whole title. */
fun isTelling(title: String): Boolean {
    val letters = title.filter { it.isLetterOrDigit() }
    return letters.length >= if (letters.any { it.code > 0x2E7F }) 2 else 3
}

/** What category and sub-category names are compared by. Only case and outer spaces are ignored. */
fun shelfKey(name: String): String = simplify(name)

/** The name to store for a shelf: the one I already have if it differs only by case, otherwise what I typed. */
fun joinShelf(typed: String, existing: Iterable<String>): String {
    val name = typed.trim()
    return existing.firstOrNull { it.isNotEmpty() && shelfKey(it) == shelfKey(name) } ?: name
}

/** A to Z, ignoring a leading "The". Accents do not push a title past Z. */
object ShelfOrder {
    private fun collator() = Collator.getInstance(Locale.ROOT).apply { strength = Collator.SECONDARY }

    private fun withoutThe(title: String) = simplify(title).replace(leadingThe, "")

    /** Sorts by title, then language. The id settles a draw, so the order never changes by itself. */
    fun sort(books: List<Book>): List<Book> {
        val collator = collator()
        return books
            .map { withoutThe(it.title) to it }
            .sortedWith { (titleA, a), (titleB, b) ->
                collator.compare(titleA, titleB).takeIf { it != 0 }
                    ?: collator.compare(a.language, b.language).takeIf { it != 0 }
                    ?: a.id.compareTo(b.id)
            }
            .map { it.second }
    }

    /** Sorts category or sub-category names. The empty one, "Unsorted" or "Other", goes last. */
    fun sortShelves(names: Collection<String>): List<String> {
        val collator = collator()
        return names.sortedWith { a, b ->
            compareValues(a.isEmpty(), b.isEmpty()).takeIf { it != 0 }
                ?: collator.compare(withoutThe(a), withoutThe(b))
        }
    }
}
