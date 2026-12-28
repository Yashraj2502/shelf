package app.shelf.books.ui

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The smallest text the app shows. It counts in dp, so with large text switched on, a label may
 * shrink back to what everyone else sees, but no further.
 */
@Composable
fun smallestText(): TextUnit = with(LocalDensity.current) { 12.dp.toSp() }

/** Shrinks text, if it must, until no word is broken in the middle. */
data class WholeWords(val largest: TextUnit, val smallest: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        var size = largest.value
        while (size > smallest.value) {
            if (!performLayout(constraints, text, size.sp).breaksAWord()) return size.sp
            size -= 1f
        }
        return minOf(smallest.value, largest.value).sp
    }

    private fun TextLayoutResult.breaksAWord(): Boolean {
        val text = layoutInput.text.text
        return (0..<lineCount - 1).any { line ->
            val end = getLineEnd(line)
            end in 1..<text.length && text[end - 1].joinsWords() && text[end].joinsWords()
        }
    }

    /** Scripts without spaces, such as Japanese, may break anywhere. */
    private fun Char.joinsWords() = isLetterOrDigit() && when (Character.UnicodeScript.of(code)) {
        Character.UnicodeScript.HAN,
        Character.UnicodeScript.HIRAGANA,
        Character.UnicodeScript.KATAKANA,
        Character.UnicodeScript.THAI,
        -> false
        else -> true
    }
}
