package app.shelf.books.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class ShelfPreferencesTest {
    private val fullPhone = object : DataStore<Preferences> {
        override val data = flowOf(emptyPreferences())
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
            transform(emptyPreferences())
            throw IOException("No space left")
        }
    }

    @Test
    fun `on a full phone the shelf stays as it is, but a backup date is never lost without a word`() = runBlocking {
        val preferences = ShelfPreferences(fullPhone)
        preferences.setCovers(true)
        preferences.changeClosed { it + "manga" }
        preferences.setLetters(true)
        preferences.setScrollPlace(ScrollPlace(3, 4))
        assertEquals(ShelfLook(), preferences.look.first())
        assertNull(preferences.letters.first())
        assertTrue(runCatching { preferences.setLastBackup(1) }.exceptionOrNull() is IOException)
        assertTrue(runCatching { preferences.setReminder(true) }.exceptionOrNull() is IOException)
    }
}
