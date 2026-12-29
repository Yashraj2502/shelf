package app.shelf.books.backup

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.TestApplication
import app.shelf.books.coverPicture
import app.shelf.books.domain.Book
import app.shelf.books.domain.BookDraft
import app.shelf.books.domain.Looks
import app.shelf.books.domain.Volume
import app.shelf.books.domain.arrangeShelves
import app.shelf.books.ui.shelf.shelfItems
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackupsTest {
    private val app = ApplicationProvider.getApplicationContext<TestApplication>()
    private val container = app.container
    private val backups = container.backups
    private val picture = coverPicture()
    private val file = File(app.cacheDir, "out.zip")

    private fun library() = runBlocking { container.books.books.first() }.sortedBy { it.id }

    /** Covers get new names, so they are compared by what is in them. */
    private fun List<Book>.withoutCovers() = map { it.copy(coverPath = null) }

    private fun covers() = File(app.filesDir, "covers").list().orEmpty().toSet()

    @Before
    fun fill() = runBlocking<Unit> {
        File(app.filesDir, "covers").mkdirs()
        File(app.filesDir, "covers/a-1.jpg").writeBytes(picture)
        val all = Book(
            title = "漫画 \"x\"", author = "Å", category = "Manga", subCategory = "Old", language = "Japanese", isSeries = true, volumesOut = 9,
            why = "line\nline 😀", opinion = "o", rating = 5, link = "https://a.example/?a=b&c", coverPath = "covers/a-1.jpg",
            spineColor = -1, spineTextColor = -16777216,
            volumes = listOf(Volume(1, true, "9780141439587"), Volume(3, false)),
        )
        container.books.add(all)
        container.books.add(Book(title = "Mine", owned = true, isbn = "9780141439587", pageCount = 300, coverPath = "covers/gone.jpg"))
        container.books.add(Book(title = "Gift", isGift = true))
    }

    private fun save() = runBlocking { backups.save(Uri.fromFile(file)) }

    private fun restore() = runBlocking { backups.replace(backups.read(Uri.fromFile(file))) }

    @Test
    fun `everything comes back, with the pictures`() = runBlocking {
        val before = library()
        assertNull(container.preferences.lastBackup.first())
        save()
        assertTrue(container.preferences.lastBackup.first()!! > 0)
        for (book in library().take(20)) container.books.remove(book)
        container.books.add(Book(title = "Later"))
        File(app.filesDir, "covers/a-1.jpg").delete()
        container.drafts.put(BookDraft.of(library().first()))
        restore()
        assertEquals(before.withoutCovers(), library().withoutCovers())
        val manga = library().single { it.isSeries }
        assertArrayEquals(picture, File(app.filesDir, manga.coverPath!!).readBytes())
        assertNull("its picture was gone already", library().single { it.title == "Mine" }.coverPath)
        assertEquals("nothing is left lying around", emptyList<String>(), app.cacheDir.list()!!.filter { it.startsWith("restore-") || it.startsWith("backup-") })
        // A new book must not take the place of an old one.
        assertTrue(container.books.add(Book(title = "Next")).id > before.maxOf { it.id })
    }

    @Test
    fun `I can go back to before the restore, and forth again`() = runBlocking {
        save()
        val old = library()
        container.books.add(Book(title = "Later"))
        val new = library()
        assertFalse(backups.hasSafetyCopy)
        restore()
        assertEquals(old.withoutCovers(), library().withoutCovers())
        backups.replace(backups.readSafetyCopy())
        assertEquals(new.withoutCovers(), library().withoutCovers())
        backups.replace(backups.readSafetyCopy())
        assertEquals(old.withoutCovers(), library().withoutCovers())
        assertArrayEquals(picture, File(app.filesDir, library().single { it.isSeries }.coverPath!!).readBytes())
    }

    private fun refuses(fault: Fault) {
        val before = library()
        val covers = covers()
        try {
            restore()
            fail("It should have been refused: $fault")
        } catch (e: BadBackup) {
            assertEquals(fault, e.fault)
        }
        assertEquals(before, library())
        assertEquals(covers, covers())
        assertFalse("nothing was replaced", backups.hasSafetyCopy)
        assertFalse(app.cacheDir.list()!!.any { it.startsWith("restore-") })
    }

    /** Writes the saved backup again, with changes. */
    private fun rewrite(more: Map<String, ByteArray> = emptyMap(), without: String? = null, list: (JSONObject) -> Unit = {}) {
        val content = ZipFile(file).use { zip -> zip.entries().toList().associate { it.name to zip.getInputStream(it).readBytes() } }
        val json = JSONObject(content.getValue("shelf.json").decodeToString()).also(list).toString().toByteArray()
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((name, bytes) in content + ("shelf.json" to json) + more - setOfNotNull(without)) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    private fun JSONObject.book(title: String) = getJSONArray("books").let { all ->
        (0..<all.length()).map(all::getJSONObject).single { it.getString("title") == title }
    }

    @Test
    fun `other files are refused`() {
        file.writeText("not a zip")
        refuses(Fault.NotABackup)
        file.writeBytes(ByteArray(0))
        refuses(Fault.NotABackup)
        ZipOutputStream(file.outputStream()).use { it.putNextEntry(ZipEntry("photo.jpg")) }
        refuses(Fault.NotABackup)
    }

    @Test
    fun `damaged files are refused`() {
        save()
        val whole = file.readBytes()
        file.writeBytes(whole.copyOf(whole.size / 2))
        refuses(Fault.Damaged)
        // One wrong byte, at many places.
        for (place in 60..<whole.size - 400 step maxOf(1, whole.size / 40)) {
            file.writeBytes(whole.clone().also { it[place] = (it[place].toInt() xor 0x55).toByte() })
            val before = library()
            try {
                restore()
                fail("Byte $place was changed, and nobody noticed")
            } catch (_: BadBackup) {
                assertEquals(before, library())
            }
        }
    }

    @Test
    fun `unsafe names are refused`() {
        for (name in listOf("../shelf.db", "covers/../../databases/shelf.db", "/etc/x.jpg", "covers/a/b.jpg", "covers/x.sh", "covers\\x.jpg")) {
            save()
            rewrite(more = mapOf(name to picture))
            refuses(Fault.Damaged)
        }
    }

    @Test
    fun `absurd sizes are refused`() {
        save()
        rewrite(more = mapOf("shelf.json" to ByteArray(20_000_000) { ' '.code.toByte() }))
        refuses(Fault.TooBig)
        save()
        rewrite(more = mapOf("covers/big.jpg" to ByteArray(11_000_000)))
        refuses(Fault.TooBig)
    }

    @Test
    fun `strange content is refused`() {
        val changes = listOf<(JSONObject) -> Unit>(
            { it.book("Mine").put("rating", 9) },
            { it.book("Mine").put("title", " ") },
            { it.book("Mine").put("id", 0) },
            { it.book("Mine").put("title", "\n\u2028") },
            { it.book("Mine").put("title", "x".repeat(2_001)) },
            // The database could store this, but never read it back, and the app would not open again.
            { it.book("Mine").put("why", "x".repeat(3_000_000)) },
            { it.book("Mine").put("isbn", "9".repeat(3_000_000)) },
            { it.book("Mine").put("id", it.book("Gift").getLong("id")) },
            { it.book("Mine").put("cover", "../../databases/shelf.db") },
            { it.book("Mine").remove("owned") },
            { it.book("Gift").put("owned", true) },
            { it.book("漫画 \"x\"").getJSONArray("volumes").getJSONObject(1).put("number", 1) },
            { it.book("漫画 \"x\"").put("volumesOut", 2_000_000_000) },
            // The shelf could not draw a row this wide, and the app would not open again.
            { it.book("漫画 \"x\"").put("volumesOut", 1_000) },
            { it.remove("books") },
            { it.put("format", 0) },
        )
        for (change in changes) {
            save()
            rewrite(list = change)
            refuses(Fault.Damaged)
        }
        save()
        rewrite(without = "covers/a-1.jpg")
        refuses(Fault.Damaged)
        save()
        rewrite(more = mapOf("covers/a-1.jpg" to "<html>".toByteArray()))
        refuses(Fault.Damaged)
        save()
        rewrite { it.put("format", 2) }
        refuses(Fault.TooNew)
    }

    @Test
    fun `after a backup with absurdly high ids everything still works`() = runBlocking<Unit> {
        for (high in listOf(1_000_000_000_000L, Long.MAX_VALUE)) {
            save()
            rewrite { it.book("Mine").put("id", high) }
            restore()
            assertEquals(1, library().count { it.title == "Mine" })
            container.books.remove(container.books.add(Book(title = "Next")))
            container.books.add(Book(title = "One more"))
            val before = library().map { it.title }.sorted()
            save()
            restore()
            assertEquals(before, library().map { it.title }.sorted())
        }
    }

    @Test
    fun `endless nesting is refused`() {
        save()
        rewrite(more = mapOf("shelf.json" to ("{\"books\":" + "[".repeat(1_000_000)).toByteArray()))
        refuses(Fault.Damaged)
    }

    /** This text must never change. It is what version 0.13 wrote. */
    @Test
    fun `a file of the first format can be read, also with fields from the future`() = runBlocking {
        val list = """{"format":1,"app":"0.13","savedAt":1798480000000,"later":1,"books":[{"id":7,"title":"Akira","author":"Otomo",
            "category":"Manga","subCategory":"","language":"English","isSeries":true,"volumesOut":6,"owned":false,"isGift":false,
            "why":"w","opinion":"","rating":4,"link":"","createdAt":5,"updatedAt":6,"volumes":[{"number":2,"owned":true,"isbn":"9"}]}]}"""
        ZipOutputStream(file.outputStream()).use {
            it.putNextEntry(ZipEntry("shelf.json"))
            it.write(list.toByteArray())
        }
        restore()
        val akira = Book(
            id = 7, title = "Akira", author = "Otomo", category = "Manga", language = "English", isSeries = true, volumesOut = 6,
            why = "w", rating = 4, createdAt = 5, updatedAt = 6, volumes = listOf(Volume(2, true, "9")),
        )
        assertEquals(listOf(akira), library())
    }

    @Test
    fun `damaged covers do not stop a backup or a restore`() {
        File(app.filesDir, "covers/empty.jpg").writeBytes(ByteArray(0))
        File(app.filesDir, "covers/nonsense.jpg").writeText("<html>")
        for (name in listOf("empty", "nonsense")) runBlocking { container.books.add(Book(title = name, coverPath = "covers/$name.jpg")) }
        val before = library()
        save()
        restore()
        assertEquals(before.withoutCovers(), library().withoutCovers())
        assertEquals("only the whole picture came along", 1, library().count { it.coverPath != null })
    }

    @Test
    fun `line breaks in names are taken out, so that two shelves cannot be mistaken for one`() {
        save()
        rewrite {
            it.book("Mine").put("category", "Manga\nx").put("subCategory", "y")
            it.book("Gift").put("category", "Manga").put("subCategory", "x\r\ny")
        }
        restore()
        assertEquals("Manga x", library().single { it.title == "Mine" }.category)
        assertEquals("x y", library().single { it.title == "Gift" }.subCategory)
        val keys = shelfItems(arrangeShelves(library()), emptySet(), coversPerRow = null).map { it.key }
        assertEquals(keys.distinct(), keys)
    }

    @Test
    fun `if storing fails halfway, nothing has changed`() = runBlocking {
        save()
        val before = library()
        val covers = covers()
        val backup = backups.read(Uri.fromFile(file))
        try {
            // The database refuses the same id twice, after it has already emptied the table.
            backups.replace(Backup(backup.books + backup.books.first(), backup.savedAt, backup.folder))
            fail("It should have failed")
        } catch (_: android.database.SQLException) {
            assertEquals(before, library())
            assertEquals(covers, covers())
        }
    }

    @Test
    fun `if going back fails, the copy I wanted to go back to is still there`() = runBlocking {
        save()
        container.books.add(Book(title = "Precious"))
        restore()
        val old = backups.readSafetyCopy()
        try {
            backups.replace(Backup(old.books + old.books.first(), old.savedAt, old.folder))
            fail("It should have failed")
        } catch (_: android.database.SQLException) {
            assertTrue(backups.readSafetyCopy().books.any { it.title == "Precious" })
        }
        assertEquals(listOf("before-restore.zip"), File(app.filesDir, "safety").list()!!.toList())
    }

    @Test
    fun `the right copy is kept if the app was closed during a restore`() = runBlocking {
        val safety = File(app.filesDir, "safety")
        save()
        container.books.add(Book(title = "Precious"))
        restore()
        // Closed before the library was replaced: the next copy is only what I still have.
        save()
        file.copyTo(File(safety, "next.zip"))
        // A cover that arrived since then is no change of mine.
        container.books.attachCover(library().single { it.title == "Gift" }, Looks("covers/x.jpg", 1, 2))
        backups.finish()
        assertTrue(backups.readSafetyCopy().books.any { it.title == "Precious" })
        assertFalse(File(safety, "next.zip").exists())
        // Closed after it was replaced: the next copy is the only place with my former library.
        file.copyTo(File(safety, "next.zip"))
        container.books.replaceAll { listOf(Book(id = 1, title = "New")) }
        backups.finish()
        assertFalse(backups.readSafetyCopy().books.any { it.title == "Precious" })
        assertTrue(backups.readSafetyCopy().books.any { it.title == "Mine" })
        assertFalse(File(safety, "next.zip").exists())
    }

    @Test
    fun `a backup that cannot be written does not count`() = runBlocking {
        try {
            backups.save(Uri.fromFile(File(app.cacheDir, "no/such/folder/x.zip")))
            fail("It should have failed")
        } catch (_: java.io.IOException) {
            assertNull(container.preferences.lastBackup.first())
        }
    }

    @Test
    fun `after a restore an Undo does not find another book with the same id`() = runBlocking {
        val gift = library().single { it.title == "Gift" }
        assertEquals(gift, container.books.get(gift.copy(title = "Before I changed it")))
        container.books.replaceAll { listOf(Book(id = gift.id, title = "Other", createdAt = gift.createdAt - 1)) }
        assertNull(container.books.get(gift))
    }

    @Test
    fun `a cover that arrives after a restore does not go to another book`() = runBlocking {
        val gift = library().single { it.title == "Gift" }
        container.books.replaceAll { listOf(Book(id = gift.id, title = "Other", createdAt = gift.createdAt - 1)) }
        container.books.attachCover(gift, Looks("covers/x.jpg", 1, 2))
        assertNull(library().single().coverPath)
    }

    @Test
    fun `a book added while a restore runs is not lost`() = runBlocking<Unit> {
        save()
        val backup = backups.read(Uri.fromFile(file))
        // Many covers make the work between the safety copy and the replacement take a while.
        repeat(200) {
            File(app.filesDir, "covers/c-$it.jpg").writeBytes(picture)
            container.books.add(Book(title = "Old $it", coverPath = "covers/c-$it.jpg"))
        }
        val restoring = async(Dispatchers.IO) { backups.replace(backup) }
        // My library was read already, and its copy is being written.
        while (app.cacheDir.listFiles()!!.none { File(it, "before.zip").length() > 20_000 }) delay(1)
        container.books.add(Book(title = "Added meanwhile"))
        restoring.await()
        assertTrue(library().any { it.title == "Added meanwhile" })
        assertFalse(library().any { it.title == "Old 1" })
        assertTrue(backups.readSafetyCopy().books.any { it.title == "Old 1" })
    }
}
