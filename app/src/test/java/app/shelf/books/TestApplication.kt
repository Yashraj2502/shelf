package app.shelf.books

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.createBitmap
import app.shelf.books.lookup.Answer
import app.shelf.books.lookup.Http
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

class TestApplication : ShelfApplication() {
    val web = FakeWeb()
    override val http: Http get() = web
}

/** Stands in for the internet. There is no connection until a test sets [answer]. */
class FakeWeb : Http {
    val asked = CopyOnWriteArrayList<String>()
    val userAgents = CopyOnWriteArrayList<String>()

    @Volatile
    var answer: (address: String) -> Answer = { throw IOException("No connection") }

    override suspend fun get(address: String, userAgent: String, maxBytes: Int): Answer {
        asked += address
        userAgents += userAgent
        return answer(address)
    }
}

fun coverPicture(color: Int = Color.rgb(30, 60, 160), width: Int = 300, height: Int = 450): ByteArray {
    val bitmap = createBitmap(width, height).apply { eraseColor(color) }
    return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}
