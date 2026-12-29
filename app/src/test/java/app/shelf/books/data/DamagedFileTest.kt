package app.shelf.books.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.domain.Book
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class DamagedFileTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file = context.getDatabasePath(NAME)

    private fun <T> library(action: suspend BookRepository.() -> T): T {
        val database = ShelfDatabase.open(context, NAME)
        try {
            return runBlocking { BookRepository(database.books()).action() }
        } finally {
            database.close()
        }
    }

    private fun titles() = library { books.first().map { it.title } }

    private fun putAside() = file.parentFile!!.listFiles()!!.filter { it.isDirectory && it.name.startsWith("$NAME-damaged-") }

    private fun damage(from: Int, bytes: Int) =
        file.writeBytes(file.readBytes().also { it.fill(0x55, from, minOf(from + bytes, it.size)) })

    @Test
    fun `a library that cannot be opened is put aside, not deleted`() {
        library { add(Book(title = "Precious", owned = true)) }
        damage(0, 100)
        val damaged = file.readBytes()
        assertEquals("no starter books, which would hide the loss", emptyList<String>(), titles())
        assertArrayEquals(damaged, File(putAside().single(), NAME).readBytes())
        assertTrue(ShelfDatabase.wasDamaged(context, NAME))
        // From here on it is a normal library.
        library { add(Book(title = "New")) }
        assertEquals(listOf("New"), titles())
        assertEquals(1, putAside().size)
    }

    @Test
    fun `a library that breaks while it is used is put aside at the next start`() {
        library { add(Book(title = "Precious", owned = true)) }
        // Only the page where the list of books begins, so the library still opens.
        val (page, size) = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            fun number(sql: String) = db.rawQuery(sql, null).use { it.moveToFirst(); it.getInt(0) }
            number("SELECT rootpage FROM sqlite_master WHERE name = 'books'") to number("PRAGMA page_size")
        }
        damage((page - 1) * size, size)
        assertTrue(runCatching { titles() }.exceptionOrNull() is SQLiteException)
        assertEquals("nothing happens to it while it is open", emptyList<File>(), putAside())
        val damaged = file.readBytes()
        assertEquals(emptyList<String>(), titles())
        assertArrayEquals(damaged, File(putAside().single(), NAME).readBytes())
    }

    @Test
    fun `changes whose library is empty or gone are put aside`() {
        for (end in listOf<(File) -> Unit>({ it.writeBytes(ByteArray(0)) }, { it.delete() })) {
            putAside().forEach { it.deleteRecursively() }
            library { add(Book(title = "Precious", owned = true)) }
            end(file)
            val changes = "the newest changes".toByteArray()
            File(file.path + "-wal").writeBytes(changes)
            assertEquals("no starter books, which would hide the loss", emptyList<String>(), titles())
            assertArrayEquals(changes, File(putAside().single(), "$NAME-wal").readBytes())
        }
    }

    @Test
    fun `a false alarm changes nothing`() {
        library { add(Book(title = "Precious", owned = true)) }
        File(file.path + "-suspect").createNewFile()
        assertEquals(27, titles().size)
        assertFalse(File(file.path + "-suspect").exists())
        assertFalse(ShelfDatabase.wasDamaged(context, NAME))
    }

    private companion object {
        const val NAME = "x.db"
    }
}
