package app.shelf.books.domain

import java.text.Normalizer
import java.util.Locale

/** What the Search tab shows for the text I typed. */
data class SearchResult(
    /** More than one when the name fits several series equally well. */
    val answers: List<VolumeAnswer> = emptyList(),
    val books: List<Book> = emptyList(),
    /** I asked for everything I still have to buy. */
    val isToBuy: Boolean = false,
)

/** Whether I have one volume of a series, in each of its languages. */
data class VolumeAnswer(val number: Int, val series: List<Book>) {
    val have: List<Book> get() = series.filter { number in it.ownedVolumes }
    val lack: List<Book> get() = series.filter { number !in it.ownedVolumes }
}

private val accents = Regex("[\\u0300-\\u036F]")
private val betweenWords = Regex("""[^\p{L}\p{M}\p{N}]+""")

/** Lower case and without accents, so that "otomo" finds "Ōtomo". Marks of other scripts stay. */
private fun plain(text: String): String {
    val simple = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
    val bare = Normalizer.normalize(simple, Normalizer.Form.NFD).replace(accents, "")
    return Normalizer.normalize(bare, Normalizer.Form.NFC).trim()
}

private fun words(text: String): List<String> = plain(text).split(betweenWords).filter { it.isNotEmpty() }

/** The words to look for. A leading "the" says nothing, unless it is all there is. */
private fun wanted(text: String): List<String> = words(text).let { if (it.size > 1 && it.first() == "the") it.drop(1) else it }

private fun key(text: String): String = wanted(text).joinToString("")

/** "lantern 6", "lantern vol 6", "lantern #6", and in Japanese also "6巻" and "第6巻", with or without a space. */
private val volumeQuestion = Regex(
    """^(.+?)(?:[\s,]+(?:vol(?:ume)?\b\.?\s*)?#?\s*|\s*#\s*|\s*第\s*|(?<=[\u3040-\u30FF\u4E00-\u9FFF]))([0-9]{1,3})\s*巻?$""",
)

private val toBuy = Regex("""to b(?:uy?)?|tobuy""")

/** More series than this fit the name, so the question is too vague to answer. */
private const val MOST_ANSWERS = 3

/** Finds [typed] in my library. An empty text finds every book. */
fun search(typed: String, library: List<Book>): SearchResult {
    val text = plain(typed)
    if (toBuy.matches(text)) {
        val books = library.filter { it.isToBuy || it.titleHas(words(text)) }
        return SearchResult(books = ShelfOrder.sort(books), isToBuy = true)
    }
    val whole = wanted(text)
    if (whole.isEmpty()) {
        // Titles such as "?!" have no letters to compare.
        return SearchResult(books = ShelfOrder.sort(library.filter { text in plain(it.title) }))
    }
    val question = volumeQuestion.matchEntire(text)
    val name = question?.groupValues?.get(1).orEmpty()
    val number = question?.groupValues?.get(2)?.toInt() ?: 0
    val asked = if (number > 0) seriesNamed(name, number, library) else emptyList()

    val byName = if (asked.isEmpty()) emptyList() else wanted(name)
    val found = library.filter { it.has(whole) || (byName.isNotEmpty() && it.has(byName)) }
    val (byTitle, others) = found.partition { it.titleHas(whole) || (byName.isNotEmpty() && it.titleHas(byName)) }
    return SearchResult(
        answers = asked.takeIf { it.size <= MOST_ANSWERS }.orEmpty().map { VolumeAnswer(number, it) },
        books = ShelfOrder.sort(byTitle) + ShelfOrder.sort(others),
    )
}

/** A book, a gift, or a series with volumes still to get. */
private val Book.isToBuy: Boolean
    get() = !isOwned || (isSeries && Volumes.next(ownedVolumes, volumesOut) != null)

private fun Book.titleHas(words: List<String>): Boolean = plain(title).let { title ->
    val joined = title.replace(betweenWords, "")
    words.all { it in joined }
}

/** Each word may be in another field, as in "manga japanese". */
private fun Book.has(words: List<String>): Boolean {
    val fields = listOf(title, author, category, subCategory, language).map { plain(it).replace(betweenWords, "") }
    return words.all { word -> fields.any { word in it } }
}

/** The series that a volume question is about, each in all its languages. Only the best matches count. */
private fun seriesNamed(name: String, number: Int, library: List<Book>): List<List<Book>> {
    val asked = wanted(name)
    val askedKey = asked.joinToString("")
    if (askedKey.isEmpty()) return emptyList()
    val ranked = library.filter { it.isSeries && it.titleHas(asked) }
        // In "mob psycho 100" the number belongs to the title.
        .filter { book -> words(book.title).none { it == "$number" } || "$number" in asked }
        .groupBy { matchKey(it.title) }.values
        .groupBy { languages ->
            val title = key(languages.first().title)
            when {
                title == askedKey -> 0
                title.startsWith(askedKey) -> 1
                else -> 2
            }
        }
    val best = ranked.keys.minOrNull() ?: return emptyList()
    // One or two letters fit too many titles to mean one of them.
    if (best > 0 && !isTelling(name)) return emptyList()
    return ranked.getValue(best).map(ShelfOrder::sort).sortedBy { key(it.first().title) }
}
