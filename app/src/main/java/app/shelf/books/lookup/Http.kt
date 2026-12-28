package app.shelf.books.lookup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resumeWithException

class Answer(val status: Int, val body: ByteArray = ByteArray(0), val retryAfter: String? = null)

/** The one place where the app goes online. Tests put their own answers here. */
fun interface Http {
    /** Throws an [IOException] when there is no answer, or one of more than [maxBytes]. */
    suspend fun get(address: String, userAgent: String, maxBytes: Int): Answer
}

object Internet : Http {
    private const val TIMEOUT = 15_000

    override suspend fun get(address: String, userAgent: String, maxBytes: Int): Answer {
        require(address.startsWith("https://")) { "Only encrypted connections" }
        return suspendCancellableCoroutine { waiting ->
            val threads = Dispatchers.IO.asExecutor()
            val connection = URL(address).openConnection() as HttpURLConnection
            // Typing on ends the old question at once.
            waiting.invokeOnCancellation { threads.execute(connection::disconnect) }
            threads.execute {
                try {
                    val answer = connection.read(userAgent, maxBytes)
                    waiting.resume(answer) { _, _, _ -> }
                } catch (e: IOException) {
                    waiting.resumeWithException(e)
                } catch (e: RuntimeException) {
                    // Android's connection throws these when it is closed while in use.
                    waiting.resumeWithException(IOException(e))
                } finally {
                    connection.disconnect()
                }
            }
        }
    }

    private fun HttpURLConnection.read(userAgent: String, maxBytes: Int): Answer {
        connectTimeout = TIMEOUT
        readTimeout = TIMEOUT
        setRequestProperty("User-Agent", userAgent)
        val status = responseCode
        if (status != HttpURLConnection.HTTP_OK) return Answer(status, retryAfter = getHeaderField("Retry-After"))
        val body = inputStream.use { it.readNBytes(maxBytes + 1) }
        if (body.size > maxBytes) throw IOException("The answer is too large")
        return Answer(status, body)
    }
}
