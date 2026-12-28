package app.shelf.books.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IsbnTest {
    @Test
    fun `reads both lengths, with or without dashes`() {
        for (text in listOf("9780141439587", "978-0-14-143958-7", " ISBN 978 0141439587 ", "ISBN: 9780141439587", "0141439580", "0-14-143958-0")) {
            assertEquals(text, "9780141439587", readIsbn(text))
        }
        assertEquals("one that ends in X", "9780804429573", readIsbn("080442957x"))
        assertEquals("9791032305690", readIsbn("9791032305690"))
    }

    @Test
    fun `refuses what is not the number of a book`() {
        assertNull("a wrong digit", readIsbn("9780141439588"))
        assertNull(readIsbn("0141439581"))
        assertNull("the price on a Japanese book", readIsbn("1929979004006"))
        assertNull("sheet music", readIsbn("9790060115615"))
        assertNull("something else in the shop", readIsbn("4006381333931"))
        for (text in listOf("", "978", "97801414395871", "abcdefghij", "X141439580", "９７８０１４１４３９５８７")) assertNull(text, readIsbn(text))
    }

    @Test
    fun `knows languages by their code and by the number`() {
        assertEquals("Japanese", languageName("jpn"))
        assertEquals("English", languageName("eng"))
        assertEquals("German", languageName("ger"))
        assertEquals("French", languageName("fre"))
        assertNull(languageName("und"))
        assertEquals("Japanese", languageOfIsbn("9784088725093"))
        assertEquals("Spanish", languageOfIsbn("9788467908015"))
        assertNull(languageOfIsbn("9786070000000"))
    }
}
