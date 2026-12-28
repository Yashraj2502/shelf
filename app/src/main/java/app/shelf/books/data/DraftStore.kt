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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** Keeps the unfinished draft of a book page, so that it survives the app being closed. */
class DraftStore(private val store: DataStore<Preferences>, scope: CoroutineScope) {
    constructor(context: Context, scope: CoroutineScope) : this(
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { context.preferencesDataStoreFile("drafts") },
        ),
        scope,
    )

    // While I type, only the newest text is worth writing.
    private val newest = Channel<BookDraft?>(Channel.CONFLATED)

    init {
        scope.launch {
            for (draft in newest) {
                try {
                    store.edit { if (draft == null) it.remove(BOOK) else it[BOOK] = draft.toJson() }
                } catch (e: IOException) {
                    // The text is still on the screen, and the next letter tries again.
                    Log.w("Shelf", "The draft could not be stored", e)
                }
            }
        }
    }

    /** Null when there is no draft. */
    suspend fun read(): BookDraft? = try {
        store.data.first()[BOOK]?.let(::draftFromJson)
    } catch (e: IOException) {
        Log.w("Shelf", "The draft could not be read", e)
        null
    }

    /** Stores [draft] in the background. Null means that there is nothing unfinished. */
    fun put(draft: BookDraft?) {
        newest.trySend(draft)
    }

    private companion object {
        val BOOK = stringPreferencesKey("book")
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
    .toString()

private fun draftFromJson(text: String): BookDraft? = try {
    with(JSONObject(text)) {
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
        )
    }
} catch (e: JSONException) {
    Log.w("Shelf", "The draft could not be understood", e)
    null
}
