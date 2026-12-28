package app.shelf.books.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The colours of a book without a cover: the spine and its text, and the picture of a sun over waves. */
@Immutable
data class BookTone(
    val background: Color,
    val text: Color,
    val wave: Color,
    val sun: Color,
    val deepWave: Color,
)

private val dark = FixedColors.DarkText
private val light = FixedColors.LightText

private val lightTones = listOf(
    BookTone(Color(0xFF2F4A9E), light, wave = Color(0xFF6480CF), sun = Color(0xFFE3B04B), deepWave = Color(0xFF16265C)),
    BookTone(Color(0xFFE3B04B), dark, wave = Color(0xFFC96F45), sun = Color(0xFFF4D692), deepWave = Color(0xFF7A3B1D)),
    BookTone(Color(0xFFB24B35), light, wave = Color(0xFFD98259), sun = Color(0xFFEEC15F), deepWave = Color(0xFF6E2416)),
    BookTone(Color(0xFFB5CCE3), dark, wave = Color(0xFF6C93BD), sun = Color(0xFFFFFFFF), deepWave = Color(0xFF24466E)),
    BookTone(Color(0xFF2B2B31), light, wave = Color(0xFF5B6B8C), sun = Color(0xFFE4B3BA), deepWave = Color(0xFF0E0E12)),
    BookTone(Color(0xFFE4B3BA), dark, wave = Color(0xFFC67785), sun = Color(0xFFFFFFFF), deepWave = Color(0xFF7A2F40)),
    BookTone(Color(0xFF37664F), light, wave = Color(0xFF6FA088), sun = Color(0xFFE3B04B), deepWave = Color(0xFF173A2B)),
    BookTone(Color(0xFFD9D5CC), dark, wave = Color(0xFFA39C8C), sun = Color(0xFFFFFFFF), deepWave = Color(0xFF4B4639)),
)

/** In dark mode the black book is lighter, or it would vanish into the background. */
private val darkTones = lightTones.map {
    if (it.background == Color(0xFF2B2B31)) it.copy(background = Color(0xFF45454D)) else it
}

fun bookTones(isDark: Boolean): List<BookTone> = if (isDark) darkTones else lightTones
