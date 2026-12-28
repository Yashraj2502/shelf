package app.shelf.books.lookup

import android.os.SystemClock
import app.shelf.books.BuildConfig
import app.shelf.books.domain.Edition
import app.shelf.books.domain.Found
import app.shelf.books.domain.isManga
import app.shelf.books.domain.languageName
import app.shelf.books.domain.languageOfIsbn
import app.shelf.books.domain.matchKey
import app.shelf.books.domain.volumeTitle
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.FileNotFoundException
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Asks openlibrary.org about a book. It gets the words I typed, an ISBN, or the number of a cover, and nothing else.
 *
 * Its rules (https://openlibrary.org/developers/api): say who is asking, keep the answers, and at most
 * one question a second, or three with a contact address.
 */
class OpenLibrary(
    private val http: Http,
    private val contact: String = BuildConfig.OPEN_LIBRARY_CONTACT,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) {
    private val userAgent = "Shelf/${BuildConfig.VERSION_NAME}" + if (contact.isEmpty()) "" else " ($contact)"
    private val gap = if (contact.isEmpty()) 1_100L else 400L
    private val turn = Mutex()
    private var nextAt = 0L

    @Volatile
    private var closedUntil = 0L

    private val answers = object : LinkedHashMap<String, List<Found>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, List<Found>>) = size > 50
    }

    /** Books for a title, best first. Throws an [IOException] when there is no answer. */
    suspend fun search(title: String): List<Found> {
        // Signs such as ":" and "*" are commands in this search.
        val words = title.replace(Regex("""[^\p{L}\p{M}\p{N}]+"""), " ").trim().lowercase()
        if (words.isEmpty()) return emptyList()
        synchronized(answers) { answers[words] }?.let { return it }
        val address = "https://openlibrary.org/search.json?q=${URLEncoder.encode(words, "UTF-8")}&lang=en&limit=10&fields=$FIELDS"
        val found = try {
            read(JSONObject(get(address, maxBytes = 2_000_000).decodeToString()))
        } catch (e: JSONException) {
            throw IOException("The answer could not be understood", e)
        }
        synchronized(answers) { answers[words] = found }
        return found
    }

    private val editions = ConcurrentHashMap<String, Edition>()

    /** The book with this ISBN, or null if it is not known there. Throws an [IOException] when there is no answer. */
    suspend fun byIsbn(isbn: String): Edition? {
        editions[isbn]?.let { return it }
        val work = json("https://openlibrary.org/search.json?q=isbn:$isbn&limit=1&fields=$FIELDS")
            ?.optJSONArray("docs").objects().firstOrNull()
        // The search only knows the original title. This knows the book in my hand.
        val edition = json("https://openlibrary.org/isbn/$isbn.json")
        return readEdition(isbn, work ?: JSONObject(), edition ?: JSONObject())?.also { editions[isbn] = it }
    }

    /** Null when there is no such page. */
    private suspend fun json(address: String): JSONObject? = try {
        JSONObject(get(address, maxBytes = 2_000_000).decodeToString())
    } catch (_: FileNotFoundException) {
        null
    } catch (e: JSONException) {
        throw IOException("The answer could not be understood", e)
    }

    private fun readEdition(isbn: String, work: JSONObject, edition: JSONObject): Edition? {
        val original = work.text("title")?.let(::tidyTitle)
        val title = edition.text("title")?.let(::tidyTitle) ?: original ?: return null
        val subjects = work.optJSONArray("subject").texts().take(MAX_SUBJECTS)
        val isComic = isManga(subjects)
        val volume = volumeTitle(title, isComic)
        val number = volume?.number ?: original?.let { volumeTitle(it, isComic) }?.number
        val code = edition.optJSONArray("languages").objects().firstNotNullOfOrNull { it.text("key") }?.substringAfterLast('/')
        val covers = edition.optJSONArray("covers")
        return Edition(
            isbn = isbn,
            found = Found(
                title = (volume?.series ?: title).take(MAX_TEXT).ifBlank { return null },
                author = work.optJSONArray("author_name").texts().firstOrNull().orEmpty().take(MAX_TEXT),
                year = work.optInt("first_publish_year").takeIf { it != 0 },
                isSeries = number != null,
                subjects = subjects,
                coverId = listOf(covers?.optLong(0) ?: 0, work.optLong("cover_i")).firstOrNull { it > 0 },
                pageCount = listOf(edition.optInt("number_of_pages"), work.optInt("number_of_pages_median"))
                    .firstOrNull { it > 0 && number == null },
            ),
            volume = number,
            language = code?.let(::languageName) ?: languageOfIsbn(isbn),
        )
    }

    /** The picture of a cover. Throws a [FileNotFoundException] when there is none. */
    suspend fun cover(id: Long): ByteArray =
        get("https://covers.openlibrary.org/b/id/$id-L.jpg?default=false", maxBytes = 5_000_000)

    private suspend fun get(address: String, maxBytes: Int): ByteArray {
        turn.withLock {
            if (now() < closedUntil) throw IOException("Open Library asked for a pause")
            delay(nextAt - now())
            nextAt = now() + gap
        }
        val answer = http.get(address, userAgent, maxBytes)
        return when (answer.status) {
            200 -> answer.body
            404 -> throw FileNotFoundException(address)
            else -> {
                if (answer.status in PAUSE) {
                    val seconds = answer.retryAfter?.trim()?.toLongOrNull()?.coerceIn(1, 3_600) ?: 300
                    closedUntil = now() + seconds * 1_000
                }
                throw IOException("Open Library answered ${answer.status}")
            }
        }
    }

    private fun read(answer: JSONObject): List<Found> {
        val books = answer.optJSONArray("docs").objects().mapNotNull(::readBook)
        // The volumes of a series become one suggestion.
        return books.distinctBy { Triple(matchKey(it.title), matchKey(it.author), it.isSeries) }.take(SHOWN)
    }

    private fun readBook(work: JSONObject): Found? {
        // The work often has its original title. The edition is the one that matches what I typed.
        val edition = work.optJSONObject("editions")?.optJSONArray("docs").objects().firstOrNull()
        val title = tidyTitle(edition?.text("title") ?: work.text("title") ?: return null)
        val subjects = work.optJSONArray("subject").texts().take(MAX_SUBJECTS)
        val volume = volumeTitle(title, isComic = isManga(subjects))
        return Found(
            title = (volume?.series ?: title).take(MAX_TEXT).ifBlank { return null },
            author = work.optJSONArray("author_name").texts().firstOrNull().orEmpty().take(MAX_TEXT),
            year = work.optInt("first_publish_year").takeIf { it != 0 },
            isSeries = volume != null,
            subjects = subjects,
            coverId = listOfNotNull(edition, work).map { it.optLong("cover_i") }.firstOrNull { it > 0 },
            pageCount = work.optInt("number_of_pages_median").takeIf { it > 0 && volume == null },
        )
    }

    /** Takes off notes for librarians, such as "(light novel)" or a full stop at the end. */
    private fun tidyTitle(title: String): String =
        title.replace(Regex("""\s*[(\[][^)\]]*[)\]]\s*$"""), "").trim().trimEnd('.', ',', ':', ';', '/', ' ').ifEmpty { title }

    private fun JSONObject.text(name: String): String? = optString(name).trim().takeIf { it.isNotEmpty() && !isNull(name) }

    private fun JSONArray?.objects() = if (this == null) emptyList() else (0..<length()).mapNotNull(::optJSONObject)

    private fun JSONArray?.texts() =
        if (this == null) emptyList() else (0..<length()).map { optString(it).trim() }.filter { it.isNotEmpty() }

    private companion object {
        const val FIELDS = "title,author_name,first_publish_year,cover_i,number_of_pages_median,subject," +
            "editions,editions.title,editions.cover_i"
        const val SHOWN = 4
        const val MAX_SUBJECTS = 100
        const val MAX_TEXT = 200

        /** Too many questions, or closed for now. */
        val PAUSE = setOf(403, 429, 503)
    }
}
