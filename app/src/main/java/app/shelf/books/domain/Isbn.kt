package app.shelf.books.domain

import java.util.Locale

/** Reads the number of a book from a barcode, or as I typed it. Returns 13 digits, or null if it is not one. */
fun readIsbn(text: String): String? {
    val number = text.filterNot { it == '-' || it == '–' || it.isWhitespace() }.uppercase(Locale.ROOT).removePrefix("ISBN").removePrefix(":")
    if (number.length == 10 && number.dropLast(1).all { it in '0'..'9' } && (number.last() in '0'..'9' || number.last() == 'X')) {
        val sum = number.mapIndexed { place, digit -> (10 - place) * if (digit == 'X') 10 else digit - '0' }.sum()
        if (sum % 11 != 0) return null
        val start = "978" + number.dropLast(1)
        return start + checkDigit(start)
    }
    if (number.length != 13 || number.any { it !in '0'..'9' }) return null
    // 979-0 is for sheet music. Japanese books have a second barcode with the price, which starts with 192.
    if (!number.startsWith("978") && !(number.startsWith("979") && number[3] != '0')) return null
    return number.takeIf { it.last() == checkDigit(it.dropLast(1)) }
}

private fun checkDigit(first12: String): Char {
    val sum = first12.mapIndexed { place, digit -> (digit - '0') * if (place % 2 == 0) 1 else 3 }.sum()
    return '0' + (10 - sum % 10) % 10
}

private val groups = mapOf(
    "9780" to "English", "9781" to "English", "9798" to "English",
    "9782" to "French", "97910" to "French",
    "9783" to "German",
    "9784" to "Japanese",
    "9785" to "Russian",
    "9787" to "Chinese",
    "97884" to "Spanish",
    "97888" to "Italian", "97912" to "Italian",
    "97889" to "Korean", "97911" to "Korean",
)

/** The language of the place a book was published in. Only a guess, for when nothing better is known. */
fun languageOfIsbn(isbn: String): String? = groups.entries.firstOrNull { isbn.startsWith(it.key) }?.value

/** Libraries have their own codes for some languages. */
private val libraryCodes = mapOf(
    "fre" to "fra", "ger" to "deu", "chi" to "zho", "dut" to "nld", "cze" to "ces", "gre" to "ell", "rum" to "ron", "per" to "fas", "ice" to "isl",
)

private val names: Map<String, String> by lazy {
    Locale.getISOLanguages().map(Locale::forLanguageTag).associate { it.isO3Language to it.getDisplayLanguage(Locale.ENGLISH) }
}

/** The name for a code with three letters: "jpn" is "Japanese". */
fun languageName(code: String): String? = names[libraryCodes[code] ?: code]
