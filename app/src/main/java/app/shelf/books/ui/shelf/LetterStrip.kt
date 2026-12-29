package app.shelf.books.ui.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import app.shelf.books.R
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType

/** The first letters of my categories. Tap one, or slide along them, to jump there. */
@Composable
fun LetterStrip(letters: List<String>, onJump: (letter: String) -> Unit, modifier: Modifier = Modifier) {
    val jump by rememberUpdatedState(onJump)
    val colors = ShelfTheme.colors
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // Many letters move closer together, so that all of them fit.
        val cell = minOf(27.dp, (maxHeight - 16.dp) / letters.size)
        // Too small to read or to hit, as with many shelves on a phone that lies sideways.
        if (cell < 13.dp) return@BoxWithConstraints
        // The letters fill their cells already, so they do not grow with the text size.
        val size = with(LocalDensity.current) { minOf(14.dp, cell * 0.72f).toSp() }
        Column(
            Modifier
                .width(26.dp)
                .background(colors.pill, RoundedCornerShape(13.dp))
                .pointerInput(letters) {
                    awaitEachGesture {
                        var last = -1
                        fun at(y: Float) {
                            val place = ((y - 8.dp.toPx()) / cell.toPx()).toInt().coerceIn(letters.indices)
                            if (place != last) jump(letters[place])
                            last = place
                        }
                        // Consumed, so that neither the list nor the tabs move with my finger.
                        val down = awaitFirstDown().also { it.consume() }
                        at(down.position.y)
                        drag(down.id) {
                            it.consume()
                            at(it.position.y)
                        }
                    }
                }
                .padding(vertical = 8.dp),
        ) {
            for (letter in letters) {
                val name = stringResource(R.string.shelf_jump, letter)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(cell)
                        .clearAndSetSemantics {
                            contentDescription = name
                            role = Role.Button
                            onClick {
                                jump(letter)
                                true
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(letter, style = ShelfType.Letter.copy(fontSize = size, lineHeight = size), color = colors.ink)
                }
            }
        }
    }
}
