package app.shelf.books.ui.shelf

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.shelf.books.R
import app.shelf.books.data.ScrollPlace
import app.shelf.books.domain.Book
import app.shelf.books.domain.SeriesRow
import app.shelf.books.domain.SeriesShelf
import app.shelf.books.domain.SpineRow
import app.shelf.books.domain.firstLetter
import app.shelf.books.domain.stripWidth
import app.shelf.books.ui.BookCover
import app.shelf.books.ui.BookSpine
import app.shelf.books.ui.StripPiece
import app.shelf.books.ui.VolumesArt
import app.shelf.books.ui.barsBelow
import app.shelf.books.ui.book.Landing
import app.shelf.books.ui.largeText
import app.shelf.books.ui.progress
import app.shelf.books.ui.spokenSeries
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType
import kotlinx.coroutines.launch

private val Side = 20.dp
private val RowHeight = 190.dp
private val VolumesHeight = 150.dp
private val CoverGap = 11.dp

/** Three on a phone. More on a wide screen, so that covers keep the shape of a book. */
private fun coversPerRow(shelfWidth: Dp) = ((shelfWidth + CoverGap) / 120.dp).toInt().coerceAtLeast(3)

@Composable
fun ShelfPage(
    onOpen: (bookId: Long) -> Unit,
    onSettings: () -> Unit,
    landing: Landing?,
    onLanded: () -> Unit,
    model: ShelfViewModel = viewModel(factory = ShelfViewModel.Factory),
) {
    val state by model.state.collectAsStateWithLifecycle()
    // Reading the library takes a moment. Until then only the background shows.
    val shelf = state ?: return
    val list = rememberLazyListState(shelf.start.index, shelf.start.offset)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        model.rememberPlace(ScrollPlace(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset))
    }
    ShelfContent(shelf, list, model::toggle, model::toggleAll, model::toggleCovers, onOpen, onSettings, landing, onLanded)
}

@Composable
fun ShelfContent(
    state: ShelfState,
    list: LazyListState,
    onToggle: (key: String) -> Unit,
    onToggleAll: () -> Unit,
    onToggleCovers: () -> Unit,
    onOpen: (bookId: Long) -> Unit = {},
    onSettings: () -> Unit = {},
    landing: Landing? = null,
    onLanded: () -> Unit = {},
) {
    val background = ShelfTheme.colors.background
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        // The strip has its own room, so that it never covers an arrow or a book.
        val strip = if (state.letters) 14.dp else 0.dp
        val shelfWidth = maxWidth - Side * 2 - strip
        val items = remember(state.shelves, state.closed, state.covers, shelfWidth) {
            shelfItems(state.shelves, state.closed, if (state.covers) coversPerRow(shelfWidth) else null)
        }
        KeepPlace(items, if (state.covers) coversPerRow(shelfWidth) else 0, list)
        val hop = remember { Hop() }
        LandOnShelf(landing, onLanded, items, list, hop)
        Column {
            ShelfHeader(state, onToggleAll, onToggleCovers, onSettings)
            Box {
                val bottom = barsBelow.asPaddingValues().calculateBottomPadding()
                LazyColumn(
                    state = list,
                    contentPadding = PaddingValues(top = 4.dp, bottom = 112.dp + bottom),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = strip),
                ) {
                    if (state.lost) {
                        item(key = "lost") {
                            Text(
                                text = stringResource(R.string.shelf_lost),
                                style = ShelfType.LongText,
                                color = ShelfTheme.colors.error,
                                modifier = Modifier
                                    .padding(horizontal = Side)
                                    .widthIn(max = 600.dp),
                            )
                        }
                    }
                    items(items, key = { it.key }, contentType = { it::class }) { item ->
                        Box(Modifier.animateItem()) { ShelfItemView(item, shelfWidth, strip, onToggle, onOpen, hop) }
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .background(Brush.verticalGradient(listOf(background, background.copy(alpha = 0f)))),
                )
                if (state.letters && state.shelves.isNotEmpty()) {
                    Letters(items, list, Modifier.align(Alignment.CenterEnd).padding(end = 1.dp, top = 14.dp, bottom = 112.dp + bottom))
                }
            }
        }
    }
}

/** On its side the phone has more covers in a row, so the same book is then in another row. */
@Composable
private fun KeepPlace(items: List<ShelfItem>, perRow: Int, list: LazyListState) {
    var topBook by rememberSaveable { mutableStateOf<Long?>(null) }
    var topPerRow by rememberSaveable { mutableIntStateOf(perRow) }
    LaunchedEffect(items, perRow) {
        if (perRow != topPerRow) {
            // From covers to spines the list starts anew.
            val place = if (perRow > 0 && topPerRow > 0) items.indexOfFirst { item -> item.books.any { it.id == topBook } } else -1
            if (place >= 0) list.scrollToItem(place)
            topPerRow = perRow
        }
        // A heading has no books, so then it is the first one below it.
        snapshotFlow { list.firstVisibleItemIndex }
            .collect { top -> topBook = items.drop(top).firstNotNullOfOrNull { it.books.firstOrNull()?.id } }
    }
}

@Composable
private fun Letters(items: List<ShelfItem>, list: LazyListState, modifier: Modifier) {
    val unsorted = stringResource(R.string.shelf_unsorted)
    // The first category with a letter wins.
    val places = remember(items, unsorted) {
        items.withIndex().filter { it.value is ShelfItem.CategoryHeading }
            .groupBy({ firstLetter((it.value as ShelfItem.CategoryHeading).category.name.ifEmpty { unsorted }) }, { it.index })
            .mapValues { it.value.first() }
    }
    val scope = rememberCoroutineScope()
    LetterStrip(places.keys.toList(), { letter -> places[letter]?.let { scope.launch { list.scrollToItem(it) } } }, modifier)
}

@Composable
private fun ShelfHeader(state: ShelfState, onToggleAll: () -> Unit, onToggleCovers: () -> Unit, onSettings: () -> Unit) {
    val title = @Composable { modifier: Modifier ->
        Text(
            text = stringResource(R.string.shelf_title),
            style = ShelfType.Heading,
            color = ShelfTheme.colors.ink,
            modifier = modifier.semantics { heading() },
        )
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = Side, end = 6.dp, top = 20.dp, bottom = 8.dp),
    ) {
        // Large text needs a line of its own.
        val large = largeText()
        if (large) title(Modifier)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (large) Spacer(Modifier.weight(1f)) else title(Modifier.weight(1f))
            HeaderButtons(state, onToggleAll, onToggleCovers, onSettings)
        }
    }
}

@Composable
private fun HeaderButtons(state: ShelfState, onToggleAll: () -> Unit, onToggleCovers: () -> Unit, onSettings: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onToggleCovers)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(if (state.covers) R.string.shelf_show_spines else R.string.shelf_show_covers),
            style = ShelfType.TextButton,
            color = ShelfTheme.colors.ink,
        )
    }
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onToggleAll),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(if (state.anyOpen) R.drawable.ic_close_all else R.drawable.ic_open_all),
            contentDescription = stringResource(
                if (state.anyOpen) R.string.shelf_close_all else R.string.shelf_open_all,
            ),
            tint = ShelfTheme.colors.ink,
        )
    }
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onSettings),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_settings),
            contentDescription = stringResource(R.string.settings_title),
            tint = ShelfTheme.colors.ink,
        )
    }
}

@Composable
private fun ShelfItemView(
    item: ShelfItem,
    shelfWidth: Dp,
    strip: Dp,
    onToggle: (key: String) -> Unit,
    onOpen: (bookId: Long) -> Unit,
    hop: Hop,
) {
    when (item) {
        is ShelfItem.CategoryHeading -> Heading(
            name = item.category.name.ifEmpty { stringResource(R.string.shelf_unsorted) },
            count = item.category.count.toString(),
            open = item.open,
            nameStyle = ShelfType.Category,
            countStyle = ShelfType.CategoryCount,
            color = ShelfTheme.colors.ink,
            chevron = 14.dp,
            // The headings are 48 dp to tap, but the names stand closer together, as in the design.
            inner = PaddingValues(top = 8.dp),
            modifier = Modifier.padding(top = if (item.first) 0.dp else 10.dp),
            onClick = { onToggle(item.category.key) },
        )

        is ShelfItem.SubHeading -> Heading(
            name = item.sub.name.orEmpty().ifEmpty { stringResource(R.string.shelf_other) },
            count = item.sub.count.toString(),
            open = item.open,
            nameStyle = ShelfType.SubCategory,
            countStyle = ShelfType.SubCategory,
            color = ShelfTheme.colors.secondary,
            chevron = 11.dp,
            inner = PaddingValues(bottom = 8.dp),
            modifier = Modifier.padding(top = if (item.first) 0.dp else 6.dp),
            onClick = { onToggle(item.sub.key) },
        )

        is ShelfItem.SeriesHeading -> Heading(
            name = item.series.name,
            count = item.series.progress(),
            open = item.open,
            nameStyle = ShelfType.SeriesName,
            countStyle = ShelfType.SeriesCount,
            color = ShelfTheme.colors.ink,
            arrow = ShelfTheme.colors.secondary,
            chevron = 11.dp,
            inner = PaddingValues(bottom = 8.dp),
            modifier = Modifier.padding(top = if (item.first) 0.dp else 8.dp),
            onClick = { onToggle(item.series.key) },
        )

        is ShelfItem.Spines -> SpinesRow(item.books, shelfWidth, strip, onOpen, hop)

        is ShelfItem.Volumes -> VolumesRow(item.series, shelfWidth, strip, onOpen, hop)

        is ShelfItem.Covers -> Row(
            Modifier.padding(start = Side, end = Side, bottom = if (item.last) 6.dp else CoverGap),
            horizontalArrangement = Arrangement.spacedBy(CoverGap),
        ) {
            for (cover in item.covers) {
                val book = when (cover) {
                    is Cover.Single -> cover.book
                    is Cover.Series -> cover.series.languages.first()
                }
                val size = Modifier
                    .weight(1f)
                    // The languages of a series share one cover, so it hops for each of them.
                    .hopping(hop, item.books.find { it.id == hop.bookId && cover is Cover.Series && it in cover.series.languages }?.id ?: book.id)
                    .opens(book.id, onOpen)
                    .height(164.dp)
                when (cover) {
                    is Cover.Single -> BookCover(book, ShelfType.CoverTitle, ShelfType.CoverAuthor, size)
                    is Cover.Series -> BookCover(
                        book = book,
                        titleStyle = ShelfType.CoverTitle,
                        authorStyle = ShelfType.CoverAuthor,
                        modifier = size,
                        foot = cover.series.progress(between = "\n"),
                        spoken = cover.series.languages.map { it.spokenSeries() }.joinToString(". "),
                    )
                }
            }
            repeat(coversPerRow(shelfWidth) - item.covers.size) { Spacer(Modifier.weight(1f)) }
        }

        is ShelfItem.Strip -> Column(Modifier.padding(horizontal = Side)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(14.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for (book in item.books.take(MAX_STRIP_PIECES)) {
                    StripPiece(
                        book,
                        Modifier
                            .weight(book.stripWidth)
                            .fillMaxHeight(),
                    )
                }
            }
            Plank()
        }
    }
}

/** More pieces than this would be too thin to see, and would leave no room between the gaps. */
private const val MAX_STRIP_PIECES = 60

@Composable
private fun Heading(
    name: String,
    count: String,
    open: Boolean,
    nameStyle: TextStyle,
    countStyle: TextStyle,
    color: Color,
    chevron: Dp,
    arrow: Color = color,
    inner: PaddingValues,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val state = stringResource(if (open) R.string.shelf_is_open else R.string.shelf_is_closed)
    val turn by animateFloatAsState(if (open) 0f else -90f, label = "chevron")
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                heading()
                stateDescription = state
            }
            .heightIn(min = 48.dp)
            .padding(horizontal = Side)
            .padding(inner),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The count goes below the name when there is no room beside it.
        FlowRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = name,
                style = nameStyle,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(count, style = countStyle, color = ShelfTheme.colors.secondary, maxLines = 1)
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_down),
            contentDescription = null,
            tint = arrow,
            modifier = Modifier
                .padding(start = 12.dp)
                .size(chevron)
                .rotate(turn),
        )
    }
}

/** The line that books stand on. */
@Composable
private fun Plank() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(ShelfTheme.colors.shelfLine, RoundedCornerShape(2.dp)),
    )
}

/** A row that scrolls sideways runs to the edge of the screen, or stops short of the letters, which take [strip] twice. */
@Composable
private fun SpinesRow(books: List<Book>, shelfWidth: Dp, strip: Dp, onOpen: (bookId: Long) -> Unit, hop: Hop) {
    val row = remember(books, shelfWidth) { SpineRow.layOut(books, shelfWidth.value) }
    Column {
        if (row.scrolls) {
            val list = rememberLazyListState()
            LaunchedEffect(hop.bookId) {
                val place = row.spines.indexOfFirst { it.book.id == hop.bookId }
                if (place >= 0 && !list.shows(place)) list.animateScrollToItem(place)
            }
            LazyRow(
                state = list,
                contentPadding = PaddingValues(horizontal = Side),
                horizontalArrangement = Arrangement.spacedBy(SpineRow.GAP.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(RowHeight)
                    .padding(end = strip)
                    .nestedScroll(KeepSidewaysScroll),
            ) {
                items(row.spines, key = { it.book.id }) {
                    BookSpine(it, Modifier.hopping(hop, it.book.id).opens(it.book.id, onOpen))
                }
            }
        } else {
            StandingRow(row, onOpen, hop)
        }
        Box(Modifier.padding(horizontal = Side)) { Plank() }
    }
}

@Composable
private fun StandingRow(row: SpineRow, onOpen: (bookId: Long) -> Unit, hop: Hop) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .padding(horizontal = Side),
        verticalAlignment = Alignment.Bottom,
    ) {
        row.spines.forEachIndexed { i, spine ->
            if (i > 0) Spacer(Modifier.width(SpineRow.GAP.dp))
            val leans = row.lean > 0f && i == row.spines.lastIndex
            val standing = Modifier.hopping(hop, spine.book.id)
            BookSpine(
                spine,
                if (leans) {
                    standing
                        .padding(start = row.leanSpace.dp)
                        .graphicsLayer {
                            rotationZ = -row.lean
                            transformOrigin = TransformOrigin(0f, 1f)
                        }
                } else {
                    standing
                }.opens(spine.book.id, onOpen),
            )
        }
        row.faceOut?.let { book ->
            if (row.spines.isNotEmpty()) Spacer(Modifier.width(SpineRow.FACE_GAP.dp))
            BookCover(
                book = book,
                titleStyle = ShelfType.FaceTitle,
                authorStyle = ShelfType.CoverAuthor,
                onShelf = true,
                padding = PaddingValues(start = 10.dp, end = 5.dp, top = 12.dp, bottom = 12.dp),
                modifier = Modifier
                    .hopping(hop, book.id)
                    .opens(book.id, onOpen)
                    .size(SpineRow.FACE_WIDTH.dp, SpineRow.FACE_HEIGHT.dp),
            )
        }
        row.note?.let { why ->
            Text(
                text = why,
                style = ShelfType.Note,
                color = ShelfTheme.colors.secondary,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, bottom = 14.dp),
            )
        }
    }
}

@Composable
private fun VolumesRow(series: SeriesShelf, shelfWidth: Dp, strip: Dp, onOpen: (bookId: Long) -> Unit, hop: Hop) {
    val row = remember(series, shelfWidth) { SeriesRow.layOut(series, shelfWidth.value) }
    Column {
        if (row.scrolls) {
            // Only what is on screen is drawn, because many languages together can be wider than a screen can count.
            val list = rememberLazyListState()
            LaunchedEffect(hop.bookId) {
                val place = row.runs.indexOfFirst { it.book.id == hop.bookId }
                if (place >= 0 && !list.shows(place)) list.animateScrollToItem(place)
            }
            LazyRow(
                state = list,
                contentPadding = PaddingValues(horizontal = Side),
                horizontalArrangement = Arrangement.spacedBy(SeriesRow.LANGUAGE_GAP.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(VolumesHeight)
                    .padding(end = strip)
                    .nestedScroll(KeepSidewaysScroll),
            ) {
                items(row.runs, key = { it.book.id }) {
                    VolumesArt(it, row, Modifier.hopping(hop, it.book.id).opens(it.book.id, onOpen))
                }
            }
        } else {
            StandingVolumes(row, onOpen, hop)
        }
        Box(Modifier.padding(horizontal = Side)) { Plank() }
    }
}

@Composable
private fun StandingVolumes(row: SeriesRow, onOpen: (bookId: Long) -> Unit, hop: Hop) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(VolumesHeight)
            .padding(horizontal = Side),
        verticalAlignment = Alignment.Bottom,
    ) {
        row.runs.forEachIndexed { i, run ->
            if (i > 0) Spacer(Modifier.width(SeriesRow.LANGUAGE_GAP.dp))
            VolumesArt(run, row, Modifier.hopping(hop, run.book.id).opens(run.book.id, onOpen))
        }
        row.note?.let { why ->
            Text(
                text = why,
                style = ShelfType.SeriesNote,
                color = ShelfTheme.colors.secondary,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp, bottom = 10.dp),
            )
        }
    }
}

/** Opens the page of a book. The name that TalkBack reads comes from the book itself. */
private fun Modifier.opens(bookId: Long, onOpen: (bookId: Long) -> Unit) =
    clickable(role = Role.Button) { onOpen(bookId) }

/** Keeps the rest of a sideways swipe inside the row, so that reaching its end never changes the tab. */
private object KeepSidewaysScroll : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
        Offset(available.x, 0f)

    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = Velocity(available.x, 0f)
}
