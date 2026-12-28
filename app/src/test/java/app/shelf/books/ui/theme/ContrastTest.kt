package app.shelf.books.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Text must stand out from what is behind it by at least 4.5 to 1. */
class ContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun check(name: String, text: Color, behind: Color) {
        val ratio = contrast(text, behind)
        assertTrue("$name is only $ratio to 1", ratio >= 4.5f)
    }

    @Test
    fun `text is readable in light and dark`() {
        for (c in listOf(LightColors, DarkColors)) {
            val mode = if (c.isDark) "dark" else "light"
            for ((place, behind) in listOf("background" to c.background, "field" to c.field, "pill" to c.pill)) {
                check("$mode text on $place", c.ink, behind)
                check("$mode secondary text on $place", c.secondary, behind)
            }
            check("$mode error", c.error, c.background)
        }
    }

    @Test
    fun `text is readable on the fixed colours`() {
        check("mustard", FixedColors.DarkText, FixedColors.Mustard)
        check("sky", FixedColors.DarkText, FixedColors.Sky)
        check("brick", FixedColors.LightText, FixedColors.Brick)
        check("green", FixedColors.LightText, FixedColors.Green)
    }
}
