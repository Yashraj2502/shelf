package app.shelf.books.ui.shelf

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.shelf.books.domain.Book
import app.shelf.books.ui.book.Landing
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** The small jump of a book that was just saved. */
class Hop {
    var bookId by mutableStateOf<Long?>(null)
        private set
    private val lift = Animatable(0f)

    /** From 0 on the shelf to 1 at the top of the jump. */
    fun heightOf(id: Long): Float = if (id == bookId) lift.value else 0f

    suspend fun run(id: Long) {
        try {
            bookId = id
            // A book further along a wide row first slides into view.
            delay(120)
            lift.animateTo(1f, tween(140))
            lift.animateTo(0f, tween(180))
        } finally {
            bookId = null
        }
    }
}

fun Modifier.hopping(hop: Hop, bookId: Long) = graphicsLayer {
    translationY = -14.dp.toPx() * hop.heightOf(bookId)
}

/** Whether the item at [index] is on screen, whole and clear of the pill. */
fun LazyListState.shows(index: Int): Boolean {
    val info = layoutInfo
    val item = info.visibleItemsInfo.find { it.index == index } ?: return false
    return item.offset >= 0 && item.offset + item.size <= info.viewportEndOffset - info.afterContentPadding
}

private fun List<ShelfItem>.placeOf(landing: Landing): Int = indexOfFirst { item ->
    val books: List<Book> = when (item) {
        is ShelfItem.Spines -> item.books
        is ShelfItem.Volumes -> item.series.languages
        is ShelfItem.Strip -> item.books
        is ShelfItem.Covers -> item.covers.flatMap {
            when (it) {
                is Cover.Single -> listOf(it.book)
                is Cover.Series -> it.series.languages
            }
        }
        is ShelfItem.CategoryHeading, is ShelfItem.SubHeading, is ShelfItem.SeriesHeading -> emptyList()
    }
    books.any { it.id == landing.bookId && it.updatedAt >= landing.savedAt }
}

/** After a save: scrolls to the book only if it is off screen, then lets it hop once. */
@Composable
fun LandOnShelf(landing: Landing?, onLanded: () -> Unit, items: List<ShelfItem>, list: LazyListState, hop: Hop) {
    val shelf by rememberUpdatedState(items)
    val space = with(LocalDensity.current) { 110.dp.roundToPx() }
    LaunchedEffect(landing) {
        if (landing == null) return@LaunchedEffect
        // The shelf hears about the change a moment after it is stored.
        val place = withTimeoutOrNull(2_000) { snapshotFlow { shelf.placeOf(landing) }.first { it >= 0 } }
        if (place != null) {
            if (!list.shows(place)) list.animateScrollToItem(place, scrollOffset = -space)
            hop.run(landing.bookId)
        }
        onLanded()
    }
}
