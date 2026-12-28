package app.shelf.books.domain

import java.util.Locale

private val codes: Map<String, String> by lazy {
    Locale.getISOLanguages().associateBy { Locale.forLanguageTag(it).getDisplayLanguage(Locale.ENGLISH).lowercase(Locale.ROOT) }
}

/** The short form of a language: "Japanese" is "JA", "German" is "DE". Unknown names keep their first two letters. */
fun languageCode(language: String): String {
    val name = language.trim()
    return (codes[name.lowercase(Locale.ROOT)] ?: name.take(2)).uppercase(Locale.ROOT)
}
