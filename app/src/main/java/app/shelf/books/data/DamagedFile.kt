package app.shelf.books.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File
import java.io.IOException

/**
 * Android deletes a database file that it cannot read, and starts a new one. This puts the file aside
 * instead, so that nothing is ever deleted that may still hold my books.
 */
class DamagedFile(context: Context, name: String) : SupportSQLiteOpenHelper.Factory {
    private val file: File = context.getDatabasePath(name)

    /** Stands there from the moment something was wrong until the file has been looked at. */
    private val suspicion = File(file.path + "-suspect")

    /** Whether a library was ever put aside. */
    val exists: Boolean get() = file.parentFile?.list().orEmpty().any { it.startsWith("${file.name}-damaged-") }

    override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper {
        // The newest changes without the library they belong to. SQLite would throw them away.
        if (file.length() == 0L && File(file.path + "-wal").length() > 0) putAside()
        // It broke while the app was using it. A second look, because the file may be fine after all.
        if (suspicion.exists()) {
            if (isDamaged()) putAside() else suspicion.delete()
        }
        val marked = SupportSQLiteOpenHelper.Configuration.builder(configuration.context)
            .name(configuration.name)
            .callback(Marking(configuration.callback))
            .build()
        return Helper(FrameworkSQLiteOpenHelperFactory().create(marked))
    }

    private fun isDamaged(): Boolean = file.exists() && try {
        // The same way as Room does, so that looking changes nothing.
        val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING
        SQLiteDatabase.openDatabase(file.path, null, flags) { }.use { db ->
            db.rawQuery("PRAGMA quick_check", null).use { !it.moveToFirst() || it.getString(0) != "ok" }
        }
    } catch (_: SQLiteDatabaseCorruptException) {
        true
    } catch (e: SQLiteException) {
        Log.w("Shelf", "The library could not be checked", e)
        false
    }

    /** With the files beside it, which hold the newest changes. */
    private fun putAside() {
        val folder = File("${file.path}-damaged-${System.currentTimeMillis()}")
        if (!folder.mkdirs()) throw IOException("There is no place for the damaged library")
        // The library itself goes last. If this stops halfway, the next start finds it and goes on.
        for (end in listOf("-wal", "-shm", "-journal", "")) {
            val part = File(file.path + end)
            if (part.exists() && !part.renameTo(File(folder, part.name))) throw IOException("${part.name} could not be put aside")
        }
        suspicion.delete()
        Log.e("Shelf", "The library was damaged. It is now in ${folder.name}")
    }

    private inner class Helper(private val real: SupportSQLiteOpenHelper) : SupportSQLiteOpenHelper by real {
        override val writableDatabase: SupportSQLiteDatabase get() = open { real.writableDatabase }
        override val readableDatabase: SupportSQLiteDatabase get() = open { real.readableDatabase }

        private fun open(open: () -> SupportSQLiteDatabase): SupportSQLiteDatabase = try {
            open()
        } catch (e: SQLiteDatabaseCorruptException) {
            Log.e("Shelf", "The library cannot be opened", e)
            synchronized(this@DamagedFile) {
                real.close()
                if (isDamaged()) putAside()
            }
            open()
        }
    }

    /** Does all that Room wants, except for deleting the file. */
    private inner class Marking(private val room: SupportSQLiteOpenHelper.Callback) : SupportSQLiteOpenHelper.Callback(room.version) {
        override fun onConfigure(db: SupportSQLiteDatabase) = room.onConfigure(db)
        override fun onCreate(db: SupportSQLiteDatabase) = room.onCreate(db)
        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = room.onUpgrade(db, oldVersion, newVersion)
        override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = room.onDowngrade(db, oldVersion, newVersion)
        override fun onOpen(db: SupportSQLiteDatabase) = room.onOpen(db)

        override fun onCorruption(db: SupportSQLiteDatabase) {
            try {
                suspicion.createNewFile()
            } catch (e: IOException) {
                Log.w("Shelf", "The damage could not be noted", e)
            }
        }
    }
}
