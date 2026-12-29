package app.shelf.books

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LicencesTest {
    private val inApp = File("src/main/assets/licences")

    @Test
    fun `the app contains the licences of everything in it`() {
        assertEquals(File("../LICENSE").readText(), File(inApp, "Apache-2.0.txt").readText())
        val others = File(inApp, "Other-libraries.txt").readText()
        for (holder in listOf("Google Inc.", "The LibYuv Project Authors", "gitlost", "Bjoern Hoehrmann", "the Checker Framework developers")) {
            assertTrue(holder, holder in others)
        }
    }
}
