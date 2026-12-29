package app.shelf.books.lookup

import android.database.SQLException
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.core.graphics.scale
import app.shelf.books.data.BookRepository
import app.shelf.books.data.DraftStore
import app.shelf.books.data.ShelfPreferences
import app.shelf.books.data.starterBooks
import app.shelf.books.domain.Book
import app.shelf.books.domain.Looks
import app.shelf.books.domain.mainColor
import app.shelf.books.domain.sameTitle
import app.shelf.books.domain.spineColors
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Fetches covers and keeps them in the app's private storage. */
class Covers(
    private val files: File,
    private val library: OpenLibrary,
    private val books: BookRepository,
    private val drafts: DraftStore,
    private val preferences: ShelfPreferences,
    private val scope: CoroutineScope,
) {
    private val started = AtomicBoolean()

    /** Fetches a cover and stores it. No book uses it until its [Looks] are saved. */
    suspend fun fetch(coverId: Long): Looks {
        val picture = library.cover(coverId)
        return withContext(Dispatchers.Default) { store(picture) }
    }

    /** Gives a new book its cover, in the background. Without a connection the book simply has none. */
    fun fetchFor(book: Book, coverId: Long) {
        scope.launch {
            try {
                books.attachCover(book, fetch(coverId))
            } catch (e: IOException) {
                Log.w(TAG, "No cover", e)
            } catch (e: SQLException) {
                Log.w(TAG, "The cover could not be stored", e)
            }
        }
    }

    /** Once after the app starts: throws away pictures nobody uses, then fetches missing starter covers. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            try {
                tidyUp()
                fetchStarterCovers()
            } catch (e: IOException) {
                Log.w(TAG, "The covers have to wait for the next start", e)
            } catch (e: SQLException) {
                Log.w(TAG, "The covers could not be stored", e)
            }
        }
    }

    private suspend fun tidyUp() {
        val used = books.books.first().mapNotNull { it.coverPath } + listOfNotNull(drafts.read()?.looks?.coverPath)
        val old = System.currentTimeMillis() - LEFT_ALONE
        File(files, FOLDER).listFiles().orEmpty()
            .filter { "$FOLDER/${it.name}" !in used && it.lastModified() < old }
            .forEach { it.delete() }
    }

    /** Each one is tried until it worked, or until Open Library no longer has it. */
    private suspend fun fetchStarterCovers() {
        val done = preferences.starterCovers()
        for (starter in starterBooks.filter { it.title !in done }) {
            val book = books.books.first().find {
                !it.isSeries && it.coverPath == null && sameTitle(it.title, starter.title) && it.author == starter.author
            }
            if (book != null) {
                try {
                    books.attachCover(book, fetch(starter.coverId))
                } catch (e: FileNotFoundException) {
                    Log.w(TAG, "There is no cover ${starter.coverId}", e)
                }
            }
            preferences.addStarterCover(starter.title)
        }
    }

    private fun store(picture: ByteArray): Looks {
        val cover = decode(picture)
        val small = cover.scale(48, 72)
        val pixels = IntArray(small.width * small.height)
        small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
        val colors = spineColors(mainColor(pixels))

        val folder = File(files, FOLDER)
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("There is no place for covers")
        val file = File(folder, "${UUID.randomUUID()}.jpg")
        // Under another name until it is complete, so that a book never gets half a cover.
        val unfinished = File(folder, "${file.name}.part")
        unfinished.outputStream().use {
            if (!cover.compress(Bitmap.CompressFormat.JPEG, 88, it)) throw IOException("The cover could not be stored")
            // Without this, a phone that dies now may keep the name of the file, but nothing in it.
            it.fd.sync()
        }
        if (!unfinished.renameTo(file)) throw IOException("The cover could not be stored")
        return Looks("$FOLDER/${file.name}", colors.background, colors.text)
    }

    /** Looks at the size first, so that a strange file cannot fill the memory. */
    private fun decode(picture: ByteArray): Bitmap {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(picture, 0, picture.size, size)
        if (size.outWidth !in SIZES || size.outHeight !in SIZES) throw IOException("This is not a cover")
        val options = BitmapFactory.Options().apply {
            inSampleSize = generateSequence(1) { it * 2 }.first { size.outWidth / it <= MAX_WIDTH && size.outHeight / it <= MAX_HEIGHT }
        }
        return BitmapFactory.decodeByteArray(picture, 0, picture.size, options) ?: throw IOException("This is not a picture")
    }

    private companion object {
        const val TAG = "Shelf"
        const val FOLDER = "covers"
        const val MAX_WIDTH = 800
        const val MAX_HEIGHT = 1_200
        const val LEFT_ALONE = 24 * 60 * 60 * 1_000L

        /** Open Library sends one tiny dot for some covers it does not have. */
        val SIZES = 40..8_000
    }
}
