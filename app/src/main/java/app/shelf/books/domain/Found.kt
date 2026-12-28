package app.shelf.books.domain

/** A suggestion from the online lookup. Nothing of it counts until I pick it. */
data class Found(
    /** For a series, the name without the volume. */
    val title: String,
    val author: String = "",
    val year: Int? = null,
    val isSeries: Boolean = false,
    /** Raw and messy. See [shelfFor]. */
    val subjects: List<String> = emptyList(),
    val coverId: Long? = null,
    /** Single books only. */
    val pageCount: Int? = null,
)

/** The name of a series and the volume, read from a title such as "Akira, Vol. 1". */
data class VolumeTitle(val series: String, val number: Int)

private val namedVolume = Regex("""^(.+?)[\s,:;(-]*\b(?:volume|vol\.?|tome|tomo|band)\s*#?([0-9]{1,3})\b.*$""", RegexOption.IGNORE_CASE)
private val bareVolume = Regex("""^(.+?)[\s,:;(#第-]+([0-9]{1,3})(?:\)|巻)?$""")

/** [isComic] also reads a bare number at the end. Elsewhere that belongs to the title, as in "Catch-22". */
fun volumeTitle(title: String, isComic: Boolean): VolumeTitle? {
    val match = namedVolume.matchEntire(title) ?: (if (isComic) bareVolume.matchEntire(title) else null) ?: return null
    val (series, number) = match.destructured
    if (series.lowercase().trimEnd('.') in setOf("volume", "vol")) return null
    return VolumeTitle(series, number.toInt()).takeIf { it.number > 0 }
}

data class ShelfName(val category: String, val subCategory: String = "")

/** Names for one shelf. The first is used, unless I already have a shelf with one of the others. */
private class Rule(val names: List<String>, words: String) {
    constructor(name: String, words: String) : this(listOf(name), words)

    private val pattern = Regex("""\b(?:$words)\b""")

    fun hits(subjects: List<String>) = subjects.count { pattern.containsMatchIn(it) }
}

private val lightNovels = Rule("Light novels", "light novels?")
private val manga = Rule("Manga", "manga")
private val comics = Rule(listOf("Comics", "Graphic novels"), "comics?|graphic novels?")
private val novels = Rule(listOf("Novels", "Fiction", "Literature"), "fiction|novels?")

private val facts = listOf(
    Rule("Philosophy", "philosophy|philosophers|ethics|metaphysics"),
    Rule("History", "history|historiography"),
    Rule("Science", "science|physics|biology|astronomy|cosmology|evolution|chemistry|optics"),
    Rule("Mathematics", "mathematics|algebra|geometry"),
    Rule("Technology", "computers?|programming|engineering|technology"),
    Rule("Psychology", "psychology"),
    Rule("Religion", "religion|theology|bible|buddhism"),
    Rule("Biography", "biography|autobiography|memoirs?"),
    Rule("Poetry", "poetry|poems"),
    Rule("Art", "art|painting|photography|architecture"),
    Rule("Business", "business|economics|management"),
    Rule("Cooking", "cooking|cookery|cookbooks?|recipes"),
    Rule("Travel", "travel"),
)

private val genres = listOf(
    Rule("Science fiction", "science[ -]fiction|sci-?fi"),
    Rule("Fantasy", "fantasy"),
    Rule("Gothic", "gothic"),
    Rule("Horror", "horror"),
    Rule("Crime", "mystery|detective|crime|thrillers?"),
    Rule("Classics", "classics?"),
    Rule("Romance", "romance"),
    Rule("Adventure", "adventure"),
)

/** Library lists that say nothing about the book itself. */
private val noise = listOf("nyt:", "reading level", "award:", "new york times")

fun isManga(subjects: List<String>): Boolean = tidy(subjects).let { manga.hits(it) + lightNovels.hits(it) > 0 }

private fun tidy(subjects: List<String>) =
    subjects.map(::shelfKey).filter { subject -> noise.none { subject.startsWith(it) } }

/** One clear category and at most one sub-category for messy [subjects]. Null when they say too little. */
fun shelfFor(subjects: List<String>, library: List<Book>): ShelfName? {
    val clean = tidy(subjects)
    val categories = library.map { it.category }
    val isFiction = novels.hits(clean) > 0
    // "Science fiction" is not science, and "Nonfiction" has no word of its own.
    val factual = clean.filter { novels.hits(listOf(it)) == 0 }
    val rule = when {
        lightNovels.hits(clean) > 0 -> lightNovels
        manga.hits(clean) > 0 -> manga
        comics.hits(clean) > 0 -> comics
        isFiction && novels.hits(clean) >= facts.maxOf { it.hits(factual) } -> novels
        else -> {
            // A shelf of my own, such as "Strategy", fits better than a general one.
            clean.firstNotNullOfOrNull { subject -> categories.find { it.isNotEmpty() && shelfKey(it) == subject } }
                ?.let { return ShelfName(it) }
            facts.maxBy { it.hits(factual) }.takeIf { it.hits(factual) > 0 } ?: return null
        }
    }
    val category = rule.pick(categories)
    if (rule in facts) return ShelfName(category)
    val subs = library.filter { shelfKey(it.category) == shelfKey(category) }.map { it.subCategory }.filter { it.isNotEmpty() }
    val best = genres.maxBy { it.hits(clean) }.takeIf { it.hits(clean) > 0 }
    val sub = best?.pick(subs) ?: clean.firstNotNullOfOrNull { subject -> subs.find { shelfKey(it) == subject } }
    return ShelfName(category, sub.orEmpty())
}

private fun Rule.pick(existing: List<String>): String =
    names.firstNotNullOfOrNull { name -> existing.find { shelfKey(it) == shelfKey(name) } } ?: names.first()
