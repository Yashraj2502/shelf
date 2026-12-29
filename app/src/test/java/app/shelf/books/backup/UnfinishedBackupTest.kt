package app.shelf.books.backup

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.shelf.books.TestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.io.File
import java.io.FileNotFoundException

/** The app that offers the place for a backup fails in the middle. */
@RunWith(AndroidJUnit4::class)
class UnfinishedBackupTest {
    private val app = ApplicationProvider.getApplicationContext<TestApplication>()
    private val place = Robolectric.buildContentProvider(Place::class.java).create(ProviderInfo().apply { authority = "a.place" }).get()
    private val target = DocumentsContract.buildDocumentUri("a.place", "backup.zip")

    private fun fails() = runBlocking {
        assertTrue(runCatching { app.container.backups.save(target) }.isFailure)
        assertNull(app.container.preferences.lastBackup.first())
    }

    @Test
    fun `an empty file is not left behind`() {
        fails()
        assertEquals(1, place.deleted)
    }

    @Test
    fun `an older backup that was not touched stays`() {
        place.size = 1_000
        fails()
        assertEquals(0, place.deleted)
    }

    @Test
    fun `half a backup is not left behind`() {
        place.size = 1_000
        // It can be opened, but not written to.
        place.opens = File(app.cacheDir, "readable").apply { writeText("x") }
        fails()
        assertEquals(1, place.deleted)
    }

    class Place : ContentProvider() {
        var size = 0L
        var opens: File? = null
        var deleted = 0

        override fun onCreate() = true
        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
            opens?.let { ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY) } ?: throw FileNotFoundException("full")

        override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
            if (method == "android:deleteDocument") deleted++
            return null
        }

        override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?) =
            MatrixCursor(arrayOf(OpenableColumns.SIZE)).apply { addRow(arrayOf<Any>(size)) }

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0
    }
}
