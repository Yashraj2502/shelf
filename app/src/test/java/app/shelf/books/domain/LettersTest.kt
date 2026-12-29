package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LettersTest {
    @Test
    fun `letters show by themselves past 15 shelves, unless I decided`() {
        assertFalse(showsLetters(null, 15))
        assertTrue(showsLetters(null, 16))
        assertFalse(showsLetters(false, 40))
        assertTrue(showsLetters(true, 1))
        assertEquals("on and off again is as before", null, lettersChoice(false, 5))
        assertEquals(true, lettersChoice(true, 5))
        assertEquals(false, lettersChoice(false, 16))
    }

    @Test
    fun `the first letter of any script`() {
        assertEquals(listOf("M", "É", "漫", "𠮷", ""), listOf("manga", " époque", "漫画", "𠮷野", " ").map(::firstLetter))
    }

    @Test
    fun `a leading The does not count, as in the order of the shelves`() {
        assertEquals(listOf("A", "T", "T", "T"), listOf("The Arts", "the  travels", "Theatre", "The").map(::firstLetter))
    }
}
