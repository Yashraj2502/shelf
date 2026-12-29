package app.shelf.books.backup

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import app.shelf.books.BuildConfig
import app.shelf.books.data.BookRepository
import app.shelf.books.data.DraftStore
import app.shelf.books.data.ShelfPreferences
import app.shelf.books.domain.Book
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Saves my library to one file, and brings it back from one. */
class Backups(
    private val files: File,
    private val cache: File,
    private val resolver: ContentResolver,
    private val books: BookRepository,
    private val drafts: DraftStore,
    private val preferences: ShelfPreferences,
    private val onSaved: suspend () -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val one = Mutex()

    /** My library as it was before the last restore. */
    private val safetyCopy = File(files, "safety/before-restore.zip")

    /** The next [safetyCopy]. It takes that place only once the library is replaced, so a failure costs neither of them. */
    private val nextCopy = File(files, "safety/next.zip")

    val hasSafetyCopy: Boolean get() = safetyCopy.isFile

    /** Returns once the backup is complete at [target]. It is made and checked on the phone first. */
    suspend fun save(target: Uri) = work { folder ->
        val time = now()
        val file = File(folder, "backup.zip")
        var started = false
        try {
            write(file, books.books.first(), time)
            readBackup(file, File(folder, "check"))
            val out = resolver.openOutputStream(target, "wt") ?: throw IOException("The place for the backup cannot be opened")
            started = true
            out.use { to -> file.inputStream().use { it.copyTo(to) } }
        } catch (e: Exception) {
            if (started || isEmpty(target)) removeHalf(target)
            throw e
        }
        preferences.setLastBackup(time)
        onSaved()
    }

    /** The place was made when I chose it. An older backup that I chose to replace is still whole, so that one must stay. */
    private fun isEmpty(target: Uri): Boolean = try {
        resolver.query(target, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { it.moveToFirst() && !it.isNull(0) && it.getLong(0) == 0L } == true
    } catch (e: Exception) {
        Log.w("Shelf", "The place for the backup cannot be looked at", e)
        false
    }

    /** Half a backup looks like a whole one in a list of files, so it is better gone. */
    private fun removeHalf(target: Uri) {
        try {
            DocumentsContract.deleteDocument(resolver, target)
        } catch (e: Exception) {
            // Each app that offers files fails in its own way here, and the first fault is the one that counts.
            Log.w("Shelf", "The unfinished backup is still there", e)
        }
    }

    /** Checks the whole file. Changes nothing. The result is for [replace], or for [forget]. */
    suspend fun read(source: Uri): Backup = read { resolver.openInputStream(source) ?: throw IOException("The file cannot be opened") }

    suspend fun readSafetyCopy(): Backup = read { safetyCopy.inputStream() }

    private suspend fun read(open: () -> InputStream): Backup = one.withLock {
        withContext(Dispatchers.IO) {
            val folder = newFolder("restore")
            try {
                val file = File(folder, "backup.zip")
                open().use { from -> file.outputStream().use { Limited(from, MAX_BACKUP).copyTo(it) } }
                val backup = readBackup(file, File(folder, "content"))
                file.delete()
                backup
            } catch (e: Throwable) {
                folder.deleteRecursively()
                throw e
            }
        }
    }

    fun forget(backup: Backup) {
        backup.folder.parentFile?.deleteRecursively()
    }

    /** Puts [backup] in the place of my library. Either all of it, or nothing changes. */
    suspend fun replace(backup: Backup) = work { folder ->
        settleCopies()
        val copy = File(folder, "before.zip")
        // New names, so that a cover in use is never written over.
        val names = backup.books.mapNotNull { it.coverPath }.distinct().associateWith { "covers/${UUID.randomUUID()}.jpg" }
        try {
            books.replaceAll { mine ->
                write(copy, mine, now())
                readBackup(copy, File(folder, "check"))
                moveInto(copy, nextCopy)
                for ((from, to) in names) moveInto(File(backup.folder, from), File(files, to))
                backup.books.map { it.copy(coverPath = names[it.coverPath]) }
            }
        } catch (e: Throwable) {
            names.values.forEach { File(files, it).delete() }
            nextCopy.delete()
            throw e
        }
        moveInto(nextCopy, safetyCopy)
        // It was about a book of the old library.
        drafts.put(null)
        forget(backup)
    }

    /** Each time the app starts, because it may have been closed in the middle of [replace]. */
    suspend fun finish() {
        try {
            if (nextCopy.exists()) work { settleCopies() }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w("Shelf", "The copy from before the restore has to wait for the next start", e)
        }
    }

    /** If the next copy is what I have now, nothing was replaced and the older copy is the one to keep. */
    private suspend fun settleCopies() {
        if (!nextCopy.exists()) return
        // Read first, because unpacking takes a while and I may change something in the meantime.
        val mine = books.books.first().comparable()
        val folder = newFolder("backup")
        val copied = try {
            readBackup(nextCopy, File(folder, "check")).books
        } catch (e: BadBackup) {
            Log.w("Shelf", "The next copy is not whole", e)
            null
        } finally {
            folder.deleteRecursively()
        }
        if (copied == null || copied.comparable() == mine) nextCopy.delete() else moveInto(nextCopy, safetyCopy)
    }

    /** A cover can have been left out of the copy, or have arrived since. */
    private fun List<Book>.comparable() = map { it.copy(coverPath = null, spineColor = null, spineTextColor = null, volumes = it.volumes.sortedBy { volume -> volume.number }) }.toSet()

    private fun write(file: File, library: List<Book>, time: Long) {
        file.outputStream().use { writeBackup(it, library, files, time, BuildConfig.VERSION_NAME) }
        // Really on the phone's storage, also if the battery dies in the next moment.
        FileOutputStream(file, true).use { it.fd.sync() }
    }

    private fun moveInto(from: File, to: File) {
        val folder = to.parentFile!!
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("There is no place for ${to.name}")
        if (!from.renameTo(to)) throw IOException("${to.name} could not be stored")
    }

    /** One at a time, and to the end, even if I leave the page. */
    private suspend fun <T> work(action: suspend (folder: File) -> T): T = withContext(NonCancellable + Dispatchers.IO) {
        one.withLock {
            val folder = newFolder("backup")
            try {
                action(folder)
            } finally {
                folder.deleteRecursively()
            }
        }
    }

    private fun newFolder(name: String): File {
        val folder = File(cache, "$name-${UUID.randomUUID()}")
        if (!folder.mkdirs()) throw IOException("There is no room to work in")
        return folder
    }

    /** After the app was closed in the middle of something. */
    fun tidyUp() {
        cache.listFiles { file -> file.name.startsWith("restore-") || file.name.startsWith("backup-") }?.forEach { it.deleteRecursively() }
    }
}
