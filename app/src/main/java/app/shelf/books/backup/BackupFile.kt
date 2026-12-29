package app.shelf.books.backup

import android.graphics.BitmapFactory
import app.shelf.books.domain.Book
import app.shelf.books.domain.MAX_VOLUME
import app.shelf.books.domain.Volume
import app.shelf.books.domain.fits
import app.shelf.books.domain.withCleanText
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.CheckedInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/*
 * A backup is a .zip with shelf.json, which holds every book, and the pictures in covers/.
 *
 * Changing what stands in shelf.json: a new field must be optional when reading, because older files
 * do not have it. Raise FORMAT only when an older app would misread the new file.
 */
private const val FORMAT = 1
private const val LIST = "shelf.json"
private const val COVERS = "covers"

/** Only these names are ever unpacked, so no file can end up in another place. */
private val coverName = Regex("""covers/[A-Za-z0-9-]{1,80}\.jpg""")

private const val MAX_FILES = 20_000
private const val MAX_LIST = 16_000_000L
private const val MAX_COVER = 10_000_000L
const val MAX_BACKUP = 1_000_000_000L
private const val MAX_BOOKS = 50_000

/** New books are numbered on from the highest one, so there must be room above it. A book above this gets a new number. */
private const val MAX_ID = 1_000_000_000_000L
private val coverSizes = 1..8_000

enum class Fault { NotABackup, Damaged, TooNew, TooBig }

/** A file that cannot be restored. Nothing was changed. */
class BadBackup(val fault: Fault, cause: Throwable? = null) : IOException(fault.name, cause)

/** A backup that was read and found whole. The covers wait in [folder], and [Book.coverPath] names them there. */
class Backup(val books: List<Book>, val savedAt: Long, val folder: File)

/** Writes [books] with their covers, which are found in [files]. */
fun writeBackup(out: OutputStream, books: List<Book>, files: File, savedAt: Long, appVersion: String) {
    ZipOutputStream(out).use { zip ->
        val covers = books.mapNotNull { it.coverPath }.distinct()
            .filter { coverName.matches(it) && isCover(File(files, it)) }.toSet()
        zip.putNextEntry(ZipEntry(LIST))
        val list = JSONObject()
            .put("format", FORMAT)
            .put("app", appVersion)
            .put("savedAt", savedAt)
            // A picture that is missing or damaged must not stop me from saving the rest.
            .put("books", JSONArray(books.map { it.toJson(cover = it.coverPath?.takeIf(covers::contains)) }))
        zip.write(list.toString().toByteArray())
        zip.closeEntry()
        for (cover in covers) {
            zip.putNextEntry(ZipEntry(cover))
            File(files, cover).inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
    }
}

/** Checks the whole of [file] and unpacks it into the empty [folder]. Throws [BadBackup] if anything is wrong. */
fun readBackup(file: File, folder: File): Backup {
    val zip = try {
        ZipFile(file)
    } catch (e: ZipException) {
        throw BadBackup(if (startsLikeZip(file)) Fault.Damaged else Fault.NotABackup, e)
    } catch (e: IllegalArgumentException) {
        throw BadBackup(Fault.Damaged, e)
    }
    try {
        return zip.use { read(it, folder) }
    } catch (e: ZipException) {
        throw BadBackup(Fault.Damaged, e)
    } catch (e: EOFException) {
        throw BadBackup(Fault.Damaged, e)
    } catch (e: JSONException) {
        throw BadBackup(Fault.Damaged, e)
    } catch (e: IllegalArgumentException) {
        throw BadBackup(Fault.Damaged, e)
    } catch (e: StackOverflowError) {
        // Lists in lists in lists, thousands of times. No backup of mine looks like that.
        throw BadBackup(Fault.Damaged, e)
    }
}

private fun startsLikeZip(file: File) = file.inputStream().use { it.read() == 'P'.code && it.read() == 'K'.code }

private fun read(zip: ZipFile, folder: File): Backup {
    if (zip.size() > MAX_FILES) throw BadBackup(Fault.TooBig)
    val entries = zip.entries().toList()
    val list = zip.getEntry(LIST) ?: throw BadBackup(Fault.NotABackup)
    val names = entries.map { it.name }
    if (names.distinct().size != names.size) throw BadBackup(Fault.Damaged)
    if (names.any { it != LIST && !coverName.matches(it) }) throw BadBackup(Fault.Damaged)

    val json = JSONObject(zip.checked(list, MAX_LIST) { it.readBytes() }.decodeToString())
    val format = json.getInt("format")
    if (format > FORMAT) throw BadBackup(Fault.TooNew)
    require(format >= 1)
    val rows = json.getJSONArray("books")
    if (rows.length() > MAX_BOOKS) throw BadBackup(Fault.TooBig)
    val books = (0..<rows.length()).map { bookFromJson(rows.getJSONObject(it)) }
    require(books.distinctBy { it.id }.size == books.size)
    require(books.all { it.coverPath == null || it.coverPath in names })
    val numbered = if (books.all { it.id <= MAX_ID }) books else books.sortedBy { it.id }.mapIndexed { at, book -> book.copy(id = at + 1L) }

    if (!File(folder, COVERS).mkdirs()) throw IOException("There is no room to unpack")
    var room = MAX_BACKUP
    for (cover in entries.filter { it.name != LIST }) {
        val target = File(folder, cover.name)
        room -= zip.checked(cover, minOf(MAX_COVER, room)) { from -> target.outputStream().use { from.copyTo(it) } }
        require(isCover(target))
    }
    return Backup(numbered, json.getLong("savedAt"), folder)
}

private fun isCover(file: File): Boolean {
    if (!file.isFile || file.length() !in 1..MAX_COVER) return false
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, size)
    return size.outWidth in coverSizes && size.outHeight in coverSizes
}

/** Reads one file to its end, but never more than [most] bytes, and makes sure that no byte has changed. */
private fun <T> ZipFile.checked(entry: ZipEntry, most: Long, read: (InputStream) -> T): T {
    val sum = CRC32()
    val result = getInputStream(entry).use { read(Limited(CheckedInputStream(it, sum), most)) }
    if (sum.value != entry.crc) throw BadBackup(Fault.Damaged)
    return result
}

/** What a file says about its own size can be a lie, so the bytes are counted as they come. */
class Limited(private val from: InputStream, private var left: Long) : InputStream() {
    override fun read(): Int = from.read().also { if (it >= 0) count(1) }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        from.read(buffer, offset, length).also { if (it > 0) count(it) }

    override fun close() = from.close()

    private fun count(bytes: Int) {
        left -= bytes
        if (left < 0) throw BadBackup(Fault.TooBig)
    }
}

private fun Book.toJson(cover: String?) = JSONObject()
    .put("id", id)
    .put("title", title)
    .put("author", author)
    .put("category", category)
    .put("subCategory", subCategory)
    .put("language", language)
    .put("isSeries", isSeries)
    .put("volumesOut", volumesOut)
    .put("owned", owned)
    .put("isGift", isGift)
    .put("why", why)
    .put("opinion", opinion)
    .put("rating", rating)
    .put("link", link)
    .putOpt("isbn", isbn)
    .putOpt("cover", cover)
    .putOpt("spineColor", spineColor)
    .putOpt("spineTextColor", spineTextColor)
    .putOpt("pageCount", pageCount)
    .put("createdAt", createdAt)
    .put("updatedAt", updatedAt)
    .put(
        "volumes",
        JSONArray(volumes.map { JSONObject().put("number", it.number).put("owned", it.owned).putOpt("isbn", it.isbn) }),
    )

private fun bookFromJson(json: JSONObject): Book = with(json) {
    val rows = getJSONArray("volumes")
    val volumes = (0..<rows.length()).map(rows::getJSONObject).map {
        Volume(it.getInt("number"), it.getBoolean("owned"), it.text("isbn"))
    }
    val book = Book(
        id = getLong("id"),
        title = getString("title"),
        author = getString("author"),
        category = getString("category"),
        subCategory = getString("subCategory"),
        language = getString("language"),
        isSeries = getBoolean("isSeries"),
        volumesOut = getInt("volumesOut"),
        owned = getBoolean("owned"),
        isGift = getBoolean("isGift"),
        why = getString("why"),
        opinion = getString("opinion"),
        rating = getInt("rating"),
        link = getString("link"),
        isbn = text("isbn"),
        coverPath = text("cover"),
        spineColor = number("spineColor"),
        spineTextColor = number("spineTextColor"),
        pageCount = number("pageCount"),
        createdAt = getLong("createdAt"),
        updatedAt = getLong("updatedAt"),
        volumes = volumes,
    ).withCleanText()
    // The same rules as for a book that I save by hand.
    require(book.id >= 1 && book.title.isNotBlank() && book.rating in 0..5 && book.fits)
    require(volumes.all { it.number in 1..MAX_VOLUME } && volumes.distinctBy { it.number }.size == volumes.size)
    require(book.volumesOut in (volumes.maxOfOrNull { it.number } ?: 0)..MAX_VOLUME)
    require(if (book.isSeries) !book.owned && !book.isGift else volumes.isEmpty() && book.volumesOut == 0)
    require(!(book.owned && book.isGift))
    book
}

private fun JSONObject.text(name: String): String? = if (has(name)) getString(name) else null

private fun JSONObject.number(name: String): Int? = if (has(name)) getInt(name) else null
