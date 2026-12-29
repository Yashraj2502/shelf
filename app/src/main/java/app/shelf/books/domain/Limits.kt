package app.shelf.books.domain

/** Far more than a title or a link needs. */
const val MAX_LINE = 2_000

/** About 20 printed pages. The database cannot read a book back whose text is many times longer. */
const val MAX_TEXT = 50_000

/** Volumes are read as up to three digits. A row of many thousands would be too wide to draw. */
const val MAX_VOLUME = 999

private val lineBreaks = Regex("""[\n\u000B\u000C\r\u0085\u2028\u2029]+""")

/** For names and links: a line break in them has no meaning, and would mix up the shelves. */
fun oneLine(text: String): String = text.replace(lineBreaks, " ").trim()

/** The text as it is stored. */
fun Book.withCleanText() = copy(
    title = oneLine(title),
    author = oneLine(author),
    category = oneLine(category),
    subCategory = oneLine(subCategory),
    language = oneLine(language),
    why = why.trim(),
    opinion = opinion.trim(),
    link = oneLine(link),
)

/** Whether the database can hold this book and read it back. */
val Book.fits: Boolean
    get() = listOf(title, author, category, subCategory, language, link, isbn.orEmpty()).all { it.length <= MAX_LINE } &&
        why.length <= MAX_TEXT && opinion.length <= MAX_TEXT &&
        volumes.all { it.isbn.orEmpty().length <= MAX_LINE }
