package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpineColorTest {
    private fun color(hex: Long) = hex.toInt()

    @Test
    fun `text can be read on every colour`() {
        for (red in 0..255 step 15) for (green in 0..255 step 15) for (blue in 0..255 step 15) {
            val colors = spineColors(red shl 16 or (green shl 8) or blue)
            assertTrue("$red $green $blue", contrast(colors.background, colors.text) >= 4.5)
        }
        assertEquals(21.0, contrast(color(0xFF000000), color(0xFFFFFFFF)), 0.01)
    }

    @Test
    fun `the page's own text can be read on every faded colour`() {
        val themes = listOf(0xFFFFFFFF to 0xFF17171A, 0xFF131315 to 0xFFF2F2F4)
        for ((paper, ink) in themes) for (red in 0..255 step 15) for (green in 0..255 step 15) for (blue in 0..255 step 15) {
            val faded = faded(red shl 16 or (green shl 8) or blue, color(paper))
            assertTrue("$red $green $blue", contrast(faded, color(ink)) >= 4.5)
        }
        assertEquals("paper stays paper", color(0xFFFFFFFF), faded(color(0xFFFFFFFF), color(0xFFFFFFFF)))
    }

    @Test
    fun `a readable colour is kept as it is`() {
        assertEquals(color(0xFF2F4A9E), spineColors(color(0xFF2F4A9E)).background)
        assertEquals(color(0xFFE3B04B), spineColors(color(0xFFE3B04B)).background)
    }

    @Test
    fun `a strong colour counts more than the paper around it`() {
        val paper = IntArray(600) { color(0xFFFFFFFF) }
        val red = IntArray(400) { color(0xFFC02020) }
        assertEquals(color(0xFFC02020), mainColor(paper + red))
        assertEquals("a small red dot does not", color(0xFFFFFFFF), mainColor(paper + red.copyOf(20)))
        assertEquals(color(0xFF101010), mainColor(IntArray(9) { color(0xFF101010) }))
    }
}
