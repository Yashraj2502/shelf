package app.shelf.books.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** How I left the shelf: which view, which shelves are closed. */
data class ShelfLook(val covers: Boolean = false, val closed: Set<String> = emptySet())

/** The place in the list where I stopped scrolling. */
data class ScrollPlace(val index: Int = 0, val offset: Int = 0)

/** Small settings, kept apart from the library. If the file is damaged, they go back to normal. */
class ShelfPreferences(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { context.preferencesDataStoreFile("settings") },
        ),
    )

    val look: Flow<ShelfLook> = store.data
        .map { ShelfLook(covers = it[COVERS] ?: false, closed = it[CLOSED].orEmpty()) }
        .distinctUntilChanged()

    /** How the shelf looks is not worth a crash, so if this cannot be stored, everything simply stays as it is. */
    private suspend fun remember(change: (MutablePreferences) -> Unit) {
        try {
            store.edit { change(it) }
        } catch (e: IOException) {
            Log.w("Shelf", "The setting could not be stored", e)
        }
    }

    suspend fun setCovers(covers: Boolean) {
        remember { it[COVERS] = covers }
    }

    suspend fun changeClosed(change: (Set<String>) -> Set<String>) {
        remember { it[CLOSED] = change(it[CLOSED].orEmpty()) }
    }

    /** Letters down the side of the shelf. Null lets the number of categories decide. */
    val letters: Flow<Boolean?> = store.data.map { it[LETTERS] }.distinctUntilChanged()

    suspend fun setLetters(shown: Boolean?) {
        remember { if (shown == null) it.remove(LETTERS) else it[LETTERS] = shown }
    }

    /** When I last saved a backup, or null if I never did. */
    val lastBackup: Flow<Long?> = store.data.map { it[LAST_BACKUP] }.distinctUntilChanged()

    suspend fun setLastBackup(time: Long) {
        store.edit { it[LAST_BACKUP] = time }
    }

    /** Whether I want to be reminded to save a backup. */
    val reminder: Flow<Boolean> = store.data.map { it[REMINDER] ?: false }.distinctUntilChanged()

    suspend fun setReminder(on: Boolean) {
        store.edit { it[REMINDER] = on }
    }

    suspend fun scrollPlace(): ScrollPlace =
        store.data.first().let { ScrollPlace(it[SCROLL_INDEX] ?: 0, it[SCROLL_OFFSET] ?: 0) }

    suspend fun setScrollPlace(place: ScrollPlace) {
        remember {
            it[SCROLL_INDEX] = place.index
            it[SCROLL_OFFSET] = place.offset
        }
    }

    /** The titles of the starter books whose cover has been seen to. */
    suspend fun starterCovers(): Set<String> = store.data.first()[STARTER_COVERS].orEmpty()

    suspend fun addStarterCover(title: String) {
        store.edit { it[STARTER_COVERS] = it[STARTER_COVERS].orEmpty() + title }
    }

    private companion object {
        val STARTER_COVERS = stringSetPreferencesKey("starter_covers")
        val COVERS = booleanPreferencesKey("shelf_covers")
        val CLOSED = stringSetPreferencesKey("shelf_closed")
        val LETTERS = booleanPreferencesKey("shelf_letters")
        val LAST_BACKUP = longPreferencesKey("last_backup")
        val REMINDER = booleanPreferencesKey("backup_reminder")
        val SCROLL_INDEX = intPreferencesKey("shelf_scroll_index")
        val SCROLL_OFFSET = intPreferencesKey("shelf_scroll_offset")
    }
}
