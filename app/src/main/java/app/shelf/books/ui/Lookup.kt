package app.shelf.books.ui

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.shelf.books.R
import app.shelf.books.domain.Found
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType
import java.io.IOException

/** How far a question to Open Library has come. */
sealed interface Lookup {
    data object Off : Lookup
    data object Asking : Lookup
    data object Nothing : Lookup
    data object Failed : Lookup
    data object NoCover : Lookup
    data object CoverFailed : Lookup
    data class Books(val found: List<Found>) : Lookup

    companion object {
        suspend fun of(ask: suspend () -> List<Found>): Lookup = try {
            ask().let { if (it.isEmpty()) Nothing else Books(it) }
        } catch (e: IOException) {
            Log.w("Shelf", "No answer to the lookup", e)
            Failed
        }
    }
}

/** One Latin letter or two could be anything. In Japanese, two characters can be a whole title. */
fun isWorthAsking(title: String): Boolean {
    val letters = title.filter { it.isLetterOrDigit() }
    return letters.length >= if (letters.any { it.code > 0x2E7F }) 2 else 3
}

/** What the lookup found. I always choose, nothing is taken over by itself. */
@Composable
fun Suggestions(lookup: Lookup, onPick: (Found) -> Unit) {
    when (lookup) {
        Lookup.Off -> Unit
        Lookup.Asking -> Note(stringResource(R.string.lookup_asking))
        Lookup.Nothing -> Note(stringResource(R.string.lookup_nothing))
        Lookup.Failed -> Note(stringResource(R.string.lookup_failed))
        Lookup.NoCover -> Note(stringResource(R.string.lookup_no_cover))
        Lookup.CoverFailed -> Note(stringResource(R.string.lookup_cover_failed))
        is Lookup.Books -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (book in lookup.found) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(FieldShape)
                        .background(ShelfTheme.colors.field)
                        .clickable(role = Role.Button) { onPick(book) }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = book.title,
                        style = ShelfType.TextButton,
                        color = ShelfTheme.colors.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val series = if (book.isSeries) stringResource(R.string.lookup_series) else null
                    val about = listOfNotNull(book.author.ifEmpty { null }, series ?: book.year?.toString())
                    if (about.isNotEmpty()) {
                        Text(about.joinToString(", "), style = ShelfType.FieldNote, color = ShelfTheme.colors.secondary)
                    }
                }
            }
        }
    }
}

/** A quiet line of explanation, also read out by TalkBack. */
@Composable
fun Note(text: String) {
    Text(
        text = text,
        style = ShelfType.FieldNote,
        color = ShelfTheme.colors.secondary,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}
