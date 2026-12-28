package app.shelf.books.domain

private val address = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
private const val MAX_LINK = 2_000
private const val MAX_WORDS = 5_000

/**
 * Starts a book from what another app shared. The first link goes to the link field and other words
 * to the reason. Never to the title: a post seldom names the book, and a title is looked up online.
 */
fun readShared(text: String): NewBook? {
    val found = address.find(text)
    // In a sentence, the full stop after a link does not belong to it.
    val link = found?.value?.trimEnd('.', ',', ';', '!', '"', '\'', '”', '’', '>').orEmpty()
    val isLink = link.length <= MAX_LINK && webAddress(link) != null
    val words = if (isLink) text.replaceFirst(link, "") else text
    return NewBook(link = if (isLink) link else "", why = words.trim().take(MAX_WORDS)).takeUnless { it.isEmpty }
}
