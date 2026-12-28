package app.shelf.books.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import app.shelf.books.domain.BookDraft
import app.shelf.books.domain.Filled
import app.shelf.books.domain.Found
import app.shelf.books.domain.Looks
import app.shelf.books.domain.NewBook
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** Keeps what I typed on a book page and on Add but did not save, so that it survives the app being closed. */
class DraftStore(private val store: DataStore<Preferences>, scope: CoroutineScope) {
    constructor(context: Context, scope: CoroutineScope) : this(
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { context.preferencesDataStoreFile("drafts") },
        ),
        scope,
    )

    private val book = Slot("book", BookDraft::toJson, ::bookDraftFromJson, scope)
    private val newBook = Slot("new_book", NewBook::toJson, ::newBookFromJson, scope)

    /** The changes on an open page, or null when there are none. */
    suspend fun read(): BookDraft? = book.read()

    /** Stores [draft] in the background. Null means that there is nothing unfinished. */
    fun put(draft: BookDraft?) = book.put(draft)

    /** What I typed on Add, or null when that is empty. */
    suspend fun readNew(): NewBook? = newBook.read()

    fun putNew(draft: NewBook?) = newBook.put(draft)

    private inner class Slot<T : Any>(
        name: String,
        private val write: (T) -> String,
        private val read: (String) -> T,
        scope: CoroutineScope,
    ) {
        private val key = stringPreferencesKey(name)

        // While I type, only the newest text is worth writing.
        private val newest = Channel<T?>(Channel.CONFLATED)

        init {
            scope.launch {
                for (draft in newest) {
                    try {
                        store.edit { if (draft == null) it.remove(key) else it[key] = write(draft) }
                    } catch (e: IOException) {
                        // The text is still on the screen, and the next letter tries again.
                        Log.w("Shelf", "The draft could not be stored", e)
                    }
                }
            }
        }

        suspend fun read(): T? = try {
            store.data.first()[key]?.let(read)
        } catch (e: IOException) {
            Log.w("Shelf", "The draft could not be read", e)
            null
        } catch (e: JSONException) {
            Log.w("Shelf", "The draft could not be understood", e)
            null
        }

        fun put(draft: T?) {
            newest.trySend(draft)
        }
    }
}

private fun BookDraft.toJson(): String = JSONObject()
    .put("bookId", bookId)
    .put("title", title)
    .put("author", author)
    .put("category", category)
    .put("subCategory", subCategory)
    .put("language", language)
    .put("why", why)
    .put("opinion", opinion)
    .put("rating", rating)
    .put("link", link)
    .put("volumesOut", volumesOut)
    .put("ownedVolumes", JSONArray(ownedVolumes.sorted()))
    .putOpt("pageCount", pageCount)
    .putOpt("coverPath", looks.coverPath)
    .putOpt("spineColor", looks.spineColor)
    .putOpt("spineTextColor", looks.spineTextColor)
    .toString()

private fun bookDraftFromJson(text: String): BookDraft = with(JSONObject(text)) {
    val volumes = getJSONArray("ownedVolumes")
    BookDraft(
        bookId = getLong("bookId"),
        title = getString("title"),
        author = getString("author"),
        category = getString("category"),
        subCategory = getString("subCategory"),
        language = getString("language"),
        why = getString("why"),
        opinion = getString("opinion"),
        rating = getInt("rating"),
        link = getString("link"),
        volumesOut = getInt("volumesOut"),
        ownedVolumes = (0..<volumes.length()).map(volumes::getInt).toSet(),
        // Missing in drafts from before v0.7.
        pageCount = number("pageCount"),
        looks = Looks(text("coverPath"), number("spineColor"), number("spineTextColor")),
    )
}

private fun NewBook.toJson(): String = JSONObject()
    .put("title", title)
    .put("author", author)
    // Leaves the key out when I have not touched the switch.
    .putOpt("series", series)
    .put("owned", owned)
    .put("gift", gift)
    .put("volumesOwned", volumesOwned)
    .put("volumesOut", volumesOut)
    .put("why", why)
    .put("link", link)
    .put("category", category)
    .put("subCategory", subCategory)
    .put("language", language)
    .put("filledAuthor", filled.author)
    .put("filledCategory", filled.category)
    .put("filledSubCategory", filled.subCategory)
    .putOpt("found", found?.toJson())
    .putOpt("isbn", isbn)
    .toString()

private fun newBookFromJson(text: String): NewBook = with(JSONObject(text)) {
    NewBook(
        title = getString("title"),
        author = getString("author"),
        series = if (has("series")) getBoolean("series") else null,
        owned = getBoolean("owned"),
        gift = getBoolean("gift"),
        volumesOwned = getString("volumesOwned"),
        volumesOut = getString("volumesOut"),
        why = getString("why"),
        link = getString("link"),
        category = getString("category"),
        subCategory = getString("subCategory"),
        language = getString("language"),
        filled = Filled(getString("filledAuthor"), getString("filledCategory"), getString("filledSubCategory")),
        found = optJSONObject("found")?.let(::foundFromJson),
        isbn = text("isbn"),
    )
}

private fun Found.toJson() = JSONObject()
    .put("title", title)
    .put("author", author)
    .putOpt("year", year)
    .put("isSeries", isSeries)
    .put("subjects", JSONArray(subjects))
    .putOpt("coverId", coverId)
    .putOpt("pageCount", pageCount)

private fun foundFromJson(json: JSONObject) = with(json) {
    val subjects = getJSONArray("subjects")
    Found(
        title = getString("title"),
        author = getString("author"),
        year = number("year"),
        isSeries = getBoolean("isSeries"),
        subjects = (0..<subjects.length()).map(subjects::getString),
        coverId = if (has("coverId")) getLong("coverId") else null,
        pageCount = number("pageCount"),
    )
}

private fun JSONObject.number(name: String): Int? = if (has(name)) getInt(name) else null

private fun JSONObject.text(name: String): String? = if (has(name)) getString(name) else null
