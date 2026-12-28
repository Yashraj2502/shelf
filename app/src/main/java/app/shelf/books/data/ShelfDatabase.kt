package app.shelf.books.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * My library. Every change to the tables needs a higher version and a tested migration.
 * Never add a "destructive migration" here: it deletes the library.
 */
@Database(entities = [BookEntity::class, VolumeEntity::class], version = 1)
abstract class ShelfDatabase : RoomDatabase() {
    abstract fun books(): BookDao

    companion object {
        const val FILE_NAME = "shelf.db"

        fun open(context: Context, name: String = FILE_NAME): ShelfDatabase =
            Room.databaseBuilder(context, ShelfDatabase::class.java, name)
                .addCallback(AddStarterBooks)
                .build()
    }
}

/** Runs once, when the database file is first made. So a starter book I delete never comes back. */
private object AddStarterBooks : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()
        for (book in starterBooks) {
            db.execSQL(
                """
                INSERT INTO books (title, author, category, subCategory, language, isSeries, volumesOut, owned,
                    isGift, why, opinion, rating, link, createdAt, updatedAt)
                VALUES (?, ?, ?, ?, '', 0, 0, 0, 0, '', '', 0, '', ?, ?)
                """.trimIndent(),
                arrayOf<Any>(book.title, book.author, book.category, book.subCategory, now, now),
            )
        }
    }
}
