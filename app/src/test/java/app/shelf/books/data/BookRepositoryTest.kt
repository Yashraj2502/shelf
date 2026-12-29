package app.shelf.books.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.domain.Book
import app.shelf.books.domain.BookDraft
import app.shelf.books.domain.Filled
import app.shelf.books.domain.Found
import app.shelf.books.domain.Looks
import app.shelf.books.domain.MAX_LINE
import app.shelf.books.domain.MAX_TEXT
import app.shelf.books.domain.NewBook
import app.shelf.books.domain.Volume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class BookRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: ShelfDatabase
    private lateinit var books: BookRepository
    private var time = 1_000L

    @Before
    fun open() {
        database = ShelfDatabase.open(context)
        books = BookRepository(database.books(), now = { time })
    }

    @After
    fun close() = database.close()

    private fun reopen() {
        close()
        open()
    }

    private suspend fun all() = books.books.first()

    private val series = Book(
        title = "Akira",
        isSeries = true,
        volumesOut = 6,
        volumes = listOf(Volume(1, owned = true, isbn = "978"), Volume(3, owned = true), Volume(4, owned = false)),
    )

    @Test
    fun `a fresh install has 26 books, all to buy`() = runBlocking {
        val shelf = all()
        assertEquals(26, shelf.size)
        assertEquals(
            mapOf("History" to 2, "Novels" to 12, "Philosophy" to 6, "Science" to 4, "Strategy" to 2),
            shelf.groupingBy { it.category }.eachCount(),
        )
        for (book in shelf) {
            assertFalse(book.title, book.isOwned)
            assertEquals(book.title, 0, book.rating)
            assertEquals(book.title, "", book.why)
            assertTrue(book.title, book.author.isNotEmpty())
        }
    }

    @Test
    fun `a deleted starter book never comes back`() = runBlocking {
        books.remove(all().single { it.title == "Emma" })
        reopen()
        assertEquals(25, all().size)
        all().forEach { books.remove(it) }
        reopen()
        assertEquals(emptyList<Book>(), all())
    }

    @Test
    fun `a book comes back from storage as it went in`() = runBlocking {
        val single = Book(
            title = "ノルウェイの森", author = "村上春樹", category = "Novels", subCategory = "Modern", language = "Japanese",
            owned = true, why = "A reel", opinion = "Good", rating = 4, link = "https://example.com/r",
            isbn = "9784062748681", coverPath = "covers/1", spinePath = "spines/1", spineColor = -1,
            spineTextColor = 5, pageCount = 300,
        )
        val storedSingle = books.add(single)
        val storedSeries = books.add(series)
        reopen()
        assertEquals(storedSingle, books.get(storedSingle.id))
        assertEquals(storedSeries, books.get(storedSeries.id))
        assertEquals(single.copy(id = storedSingle.id, createdAt = 1_000, updatedAt = 1_000), storedSingle)
    }

    @Test
    fun `saving changes only that book and keeps when it was made`() = runBlocking {
        val book = books.add(series)
        val others = all() - book
        time = 2_000
        books.save(book.copy(why = " For the art ", volumes = book.volumes + Volume(9, owned = true)))
        val saved = books.get(book.id)!!
        assertEquals("For the art", saved.why)
        assertEquals(listOf(1, 3, 9), saved.ownedVolumes)
        assertEquals("978", saved.volumes.first().isbn)
        assertEquals("a volume I own must be out", 9, saved.volumesOut)
        assertEquals(1_000, saved.createdAt)
        assertEquals(2_000, saved.updatedAt)
        assertEquals(others, all() - saved)
    }

    @Test
    fun `undoing a removal brings everything back`() = runBlocking {
        val book = books.add(series)
        books.remove(book)
        assertNull(books.get(book.id))
        books.putBack(book)
        assertEquals(book, books.get(book.id))
    }

    @Test
    fun `a save that fails changes nothing`() = runBlocking {
        val book = books.add(series)
        val twice = book.copy(why = "changed", volumes = listOf(Volume(1, true), Volume(1, false)))
        assertTrue(runCatching { books.save(twice) }.isFailure)
        assertEquals(book, books.get(book.id))

        val before = all()
        assertTrue(runCatching { books.add(twice.copy(id = 0)) }.isFailure)
        assertEquals(before, all())
    }

    @Test
    fun `saving a book that is gone is an error, not a silent loss`() = runBlocking {
        val book = books.add(series)
        books.remove(book)
        assertTrue(runCatching { books.save(book) }.isFailure)
        assertNull(books.get(book.id))
    }

    @Test
    fun `a book without a title is refused`() = runBlocking {
        assertTrue(runCatching { books.add(Book(title = "  ")) }.isFailure)
        assertEquals(26, all().size)
    }

    /**
     * Makes a library the way version 1 of the database made it, then opens it with today's code.
     * This fails if the tables are changed without a new version and a migration.
     */
    @Test
    fun `a version 1 library still opens`() = runBlocking {
        val name = "old.db"
        // A frozen copy, because every build rewrites the one in app/schemas.
        val json = javaClass.getResource("/released-schemas/1.json")!!.readText()
        val schema = JSONObject(json).getJSONObject("database")
        val file = context.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            val tables = schema.getJSONArray("entities")
            for (i in 0..<tables.length()) {
                val table = tables.getJSONObject(i)
                old.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", table.getString("tableName")))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0..<setup.length()) old.execSQL(setup.getString(i))
            old.execSQL(
                """
                INSERT INTO books (id, title, author, category, subCategory, language, isSeries, volumesOut, owned,
                    isGift, why, opinion, rating, link, createdAt, updatedAt)
                VALUES (7, 'Akira', '', 'Manga', '', '', 1, 6, 0, 0, 'The bike', '', 5, '', 1, 2)
                """,
            )
            old.execSQL("INSERT INTO volumes (bookId, number, owned) VALUES (7, 2, 1)")
            old.version = 1
        }

        val opened = ShelfDatabase.open(context, name)
        try {
            val book = opened.books().watchAll().first().single().toBook()
            assertEquals("The bike", book.why)
            assertEquals(listOf(2), book.ownedVolumes)
        } finally {
            opened.close()
        }
    }

    @Test
    fun `a cover that arrives later is kept, and never replaces one`() = runBlocking {
        val emma = all().single { it.title == "Emma" }
        time = 9_000
        books.attachCover(emma, Looks("covers/a.jpg", 1, 2))
        val covered = books.get(emma.id)!!
        assertEquals(Looks("covers/a.jpg", 1, 2), covered.looks)
        assertEquals("not a change of mine", emma.updatedAt, covered.updatedAt)
        // The page was opened before the cover arrived.
        assertEquals(covered.looks, books.save(emma.copy(why = "x")).looks)
        books.attachCover(emma, Looks("covers/b.jpg", 3, 4))
        assertEquals("covers/a.jpg", books.get(emma.id)?.coverPath)
        assertEquals("covers/c.jpg", books.save(covered.withLooks(Looks("covers/c.jpg"))).coverPath)
        books.remove(emma)
        books.attachCover(emma, Looks("covers/d.jpg"))
        assertNull(books.get(emma.id))
    }

    @Test
    fun `a gift comes back as a gift, and is never mine`() = runBlocking {
        val gift = books.add(Book(title = "Emma", isGift = true, owned = true))
        reopen()
        assertEquals(gift, books.get(gift.id))
        assertTrue(gift.isGift)
        assertFalse(gift.isOwned)
        assertFalse("a series cannot be a gift", books.add(series.copy(isGift = true)).isGift)
    }

    @Test
    fun `typing a shelf in other letters joins the one I have`() = runBlocking {
        val added = books.add(Book(title = "New", category = " novels ", subCategory = "GOTHIC"))
        assertEquals("Novels" to "Gothic", added.category to added.subCategory)
        val moved = books.save(added.copy(category = "HISTORY", subCategory = ""))
        assertEquals("History", moved.category)
        val own = books.add(Book(title = "Alone", category = "manga"))
        assertEquals("I can still correct the only one", "Manga", books.save(own.copy(category = "Manga")).category)
    }

    @Test
    fun `the languages of a series keep one title and one shelf`() = runBlocking {
        val english = books.add(series.copy(category = "Manga", language = "English", why = "Art"))
        val japanese = books.add(series.copy(title = "AKIRA", category = "Manga", language = "Japanese"))
        val single = books.add(Book(title = "Akira", category = "Film books"))
        time = 2_000
        books.save(english.copy(why = "The art"))
        assertEquals("nothing they share has changed", japanese, books.get(japanese.id))

        books.save(english.copy(title = "Akira!", category = "Comics", subCategory = "Classics"))
        val other = books.get(japanese.id)!!
        assertEquals(listOf("Akira!", "Comics", "Classics", ""), with(other) { listOf(title, category, subCategory, why) })
        assertEquals("its volumes are untouched", japanese.volumes, other.volumes)
        assertEquals("a single book with that name is something else", single, books.get(single.id))
    }

    @Test
    fun `a draft comes back after a restart, and a damaged one is ignored`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val file = File(context.filesDir, "test-drafts.preferences_pb")
        val store = PreferenceDataStoreFactory.create(scope = scope) { file }
        val draft = BookDraft.of(series.copy(id = 7, title = "ア\"\n")).copy(ownedVolumes = setOf(1, 5), rating = 3, pageCount = 9, looks = Looks("covers/a.jpg", -5, 6))
        val drafts = DraftStore(store, scope)
        assertNull(drafts.read())
        drafts.put(draft)
        withTimeout(5_000) { store.data.first { it.asMap().isNotEmpty() } }
        assertEquals(draft, DraftStore(store, scope).read())

        val new = NewBook("ア\"\n", "A", false, true, true, "1-", "x", "W", "L", "C", "S", "J", Filled("a", "c", "s"),
            Found("T", "A", 1999, true, listOf("x", "y"), 7, 8), "9780141439587")
        for (typed in listOf(new, new.copy(series = null, found = Found("T")), NewBook(why = "Only this"))) {
            drafts.putNew(typed)
            withTimeout(5_000) { store.data.first { drafts.readNew() == typed } }
        }
        assertEquals("the other draft is untouched", draft, drafts.read())
        store.edit { it[stringPreferencesKey("new_book")] = "[]" }
        assertNull(drafts.readNew())

        val old = JSONObject(store.data.first()[stringPreferencesKey("book")]!!)
        for (added in listOf("pageCount", "coverPath", "spineColor", "spineTextColor")) old.remove(added)
        store.edit { it[stringPreferencesKey("book")] = old.toString() }
        assertEquals("one from before v0.7", draft.copy(pageCount = null, looks = Looks()), drafts.read())

        store.edit { it[stringPreferencesKey("book")] = "{\"bookId\": 7" }
        assertNull(drafts.read())
        scope.cancel()
    }

    @Test
    fun `the longest text that is allowed can be read back, and a longer one is refused`() = runBlocking {
        val name = "漢".repeat(MAX_LINE)
        val text = "漢".repeat(MAX_TEXT)
        val long = Book(title = name, author = name, category = name, subCategory = name, language = name, link = name, why = text, opinion = text)
        val stored = books.add(long)
        assertEquals(text, all().single { it.id == stored.id }.opinion)
        for (tooLong in listOf(long.copy(title = name + "x"), long.copy(link = name + "x"), long.copy(why = text + "x"))) {
            assertTrue(runCatching { books.add(tooLong) }.isFailure)
        }
        assertEquals("a b", books.add(Book(title = " a\r\nb\n")).title)
    }

    @Test
    fun `a removed book comes back as it was stored, not as a page last saw it`() = runBlocking {
        val seen = books.add(Book(title = "New"))
        books.attachCover(seen, Looks("covers/a.jpg", 1, 2))
        val removed = books.remove(seen)!!
        assertNull(books.remove(seen))
        books.putBack(removed)
        assertEquals("covers/a.jpg", books.get(seen.id)!!.coverPath)
    }

    @Test
    fun `a series that gets the title of another language joins its shelf`() = runBlocking {
        val english = books.add(series.copy(category = "Manga", subCategory = "Old", language = "English"))
        val typo = books.add(series.copy(title = "Akria", category = "Comics", language = "Japanese"))
        val second = books.add(series.copy(title = "Akria", category = "Comics", language = "German"))
        books.save(typo.copy(title = "Akira"))
        for (id in listOf(english.id, typo.id, second.id)) {
            assertEquals(listOf("Akira", "Manga", "Old"), books.get(id)!!.let { listOf(it.title, it.category, it.subCategory) })
        }
        assertEquals("not a change of mine", english, books.get(english.id))
    }

    @Test
    fun `a series that gets another title and another shelf takes the other languages along`() = runBlocking {
        val english = books.add(series.copy(category = "Manga", language = "English"))
        val typo = books.add(series.copy(title = "Akria", category = "Comics", language = "Japanese"))
        books.save(typo.copy(title = "Akira", category = "Classics"))
        assertEquals(listOf("Classics", "Classics"), listOf(english, typo).map { books.get(it.id)!!.category })
    }
}
