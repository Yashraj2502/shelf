package app.shelf.books.ui.search

import android.icu.text.ListFormatter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.shelf.books.R
import app.shelf.books.domain.Book
import app.shelf.books.domain.VolumeAnswer
import app.shelf.books.domain.Volumes
import app.shelf.books.domain.matchKey
import app.shelf.books.ui.Note
import app.shelf.books.ui.PlainTextField
import app.shelf.books.ui.dashedOutline
import app.shelf.books.ui.largeText
import app.shelf.books.ui.spoken
import app.shelf.books.ui.spokenSeries
import app.shelf.books.ui.theme.FixedColors
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType
import app.shelf.books.ui.tone
import app.shelf.books.ui.volumesText
import java.util.Locale
import kotlinx.coroutines.flow.drop

/** Tests tell a book here from the same one on the shelf, because all tabs stay in memory. */
const val SEARCH_RESULTS = "search results"

@Composable
fun SearchPage(model: SearchViewModel, onOpen: (bookId: Long) -> Unit, onAdd: (title: String) -> Unit) {
    val list = rememberLazyListState()
    // Another question starts at its first answer.
    LaunchedEffect(model) { snapshotFlow { model.query.text.toString() }.drop(1).collect { list.scrollToItem(0) } }
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val width = Modifier.widthIn(max = 600.dp).fillMaxWidth()
        val title = stringResource(R.string.search_title)
        Column(
            width.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, style = ShelfType.Heading, color = ShelfTheme.colors.ink, modifier = Modifier.semantics { heading() })
            PlainTextField(
                label = title,
                state = model.query,
                style = ShelfType.SearchText,
                placeholder = stringResource(R.string.search_hint),
                singleLine = true,
                keyboard = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                padding = PaddingValues(horizontal = 16.dp),
                alignment = Alignment.CenterStart,
                outline = ShelfTheme.colors.ink,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp),
            )
        }
        val result = model.result ?: return@Column
        val bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 112.dp + bottom),
            modifier = Modifier
                .weight(1f)
                .then(width)
                .testTag(SEARCH_RESULTS),
        ) {
            items(result.answers, key = { "volume " + matchKey(it.series.first().title) }, contentType = { "answer" }) {
                AnswerCard(it, named = result.answers.size > 1, onGot = model::got)
            }
            if (result.books.isEmpty()) {
                item(key = "nothing", contentType = "nothing") {
                    when {
                        result.isToBuy -> Note(stringResource(R.string.search_nothing_to_buy))
                        // With no books at all, an empty question has nothing missing either.
                        model.query.text.isNotBlank() -> MissingCard { onAdd(model.query.text.toString()) }
                    }
                }
            }
            items(result.books, key = { it.id }, contentType = { "book" }) { BookRow(it) { onOpen(it.id) } }
        }
    }
}

/** Answers a question such as "lantern 6". Brick means: do not buy it again. */
@Composable
private fun AnswerCard(answer: VolumeAnswer, named: Boolean, onGot: (bookId: Long, number: Int) -> Unit) {
    val number = answer.number
    val several = answer.series.size > 1
    val have = answer.have.map { it.languageName() }
    val lack = answer.lack.map { it.languageName() }
    Card(
        head = when {
            have.isEmpty() -> stringResource(R.string.search_lack, number)
            !several -> stringResource(R.string.search_have, number)
            lack.isEmpty() -> stringResource(R.string.search_have_in, number, listed(have))
            else -> stringResource(R.string.search_have_some, number, listed(have), listed(lack, ListFormatter.Type.OR))
        },
        body = answer.series.map { book ->
            val name = if (several) book.languageName() else book.title
            stringResource(R.string.search_fact, name, book.volumesText())
        }.let { facts -> if (named && several) listOf(answer.series.first().title) + facts else facts }.joinToString(". "),
        background = if (lack.isEmpty()) FixedColors.Brick else FixedColors.Mustard,
        color = if (lack.isEmpty()) FixedColors.LightText else FixedColors.DarkText,
    ) {
        for (book in answer.lack) {
            CardButton(
                text = if (several) {
                    stringResource(R.string.search_got_in, number, book.languageName())
                } else {
                    stringResource(R.string.series_i_got, number)
                },
                onClick = { onGot(book.id, number) },
            )
        }
    }
}

@Composable
private fun Book.languageName(): String = language.ifEmpty { stringResource(R.string.search_other_language) }

private fun listed(names: List<String>, type: ListFormatter.Type = ListFormatter.Type.AND): String =
    ListFormatter.getInstance(Locale.ENGLISH, type, ListFormatter.Width.WIDE).format(names)

@Composable
private fun MissingCard(onAdd: () -> Unit) {
    Card(
        head = stringResource(R.string.search_missing),
        body = stringResource(R.string.search_missing_details),
        background = FixedColors.Mustard,
        color = FixedColors.DarkText,
    ) {
        CardButton(stringResource(R.string.search_add), onAdd)
    }
}

@Composable
private fun Card(head: String, body: String, background: Color, color: Color, buttons: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(top = 8.dp, bottom = 10.dp)
            .fillMaxWidth()
            .background(background, RoundedCornerShape(18.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(head, style = ShelfType.Answer, color = color)
            Text(body, style = ShelfType.AnswerFacts, color = color)
        }
        buttons()
    }
}

@Composable
private fun CardButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .clip(CircleShape)
            .background(FixedColors.DarkText)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = ShelfType.StrongButton, color = FixedColors.LightText)
    }
}

@Composable
private fun BookRow(book: Book, onOpen: () -> Unit) {
    val colors = ShelfTheme.colors
    val spoken = if (book.isSeries) book.spokenSeries() else book.spoken()
    val tag = when {
        book.isSeries && book.volumesOut > 0 -> stringResource(R.string.series_count, book.ownedVolumes.size, book.volumesOut)
        book.isOwned -> stringResource(R.string.book_owned)
        book.isGift -> stringResource(R.string.book_gift)
        else -> stringResource(R.string.book_to_buy)
    }
    val gaps = Volumes.gaps(book.ownedVolumes)
    val about = listOf(
        book.language,
        if (gaps.isEmpty()) book.author else stringResource(R.string.series_missing, Volumes.format(gaps)),
    ).filter { it.isNotEmpty() }.joinToString(", ")
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                onClick {
                    onOpen()
                    true
                }
            }
            .drawBehind {
                val thin = 1.dp.toPx()
                drawLine(colors.line, Offset(0f, size.height - thin / 2), Offset(size.width, size.height - thin / 2), thin)
            }
            .heightIn(min = 72.dp)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Swatch(book)
        val large = largeText()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(book.title, style = ShelfType.RowTitle, color = colors.ink)
            if (about.isNotEmpty()) Text(about, style = ShelfType.FieldNote, color = colors.secondary)
            if (large) Tag(tag, book.isOwned)
        }
        if (!large) Tag(tag, book.isOwned)
    }
}

/** Has a line around it when I still have to buy the book, so it differs by more than colour. */
@Composable
private fun Tag(text: String, owned: Boolean) {
    val colors = ShelfTheme.colors
    Text(
        text = text,
        style = ShelfType.RowTag,
        color = if (owned) colors.secondary else colors.ink,
        modifier = if (owned) {
            Modifier
        } else {
            Modifier
                .border(1.5.dp, colors.ink, RoundedCornerShape(14.dp))
                .padding(horizontal = 11.dp, vertical = 4.dp)
        },
    )
}

/** The book in small: in its colour, or dashed when it is to buy. A series has a second one behind it. */
@Composable
private fun Swatch(book: Book) {
    val colors = ShelfTheme.colors
    val shape = RoundedCornerShape(3.dp)
    val color = book.tone().background
    Box(
        Modifier
            .size(36.dp, 56.dp)
            .drawBehind {
                if (!book.isSeries) return@drawBehind
                val round = CornerRadius(3.dp.toPx())
                val step = 4.dp.toPx()
                val gap = 1.dp.toPx()
                drawRoundRect(colors.dashes, topLeft = Offset(step, -step), size = size, cornerRadius = round)
                drawRoundRect(colors.background, topLeft = Offset(step - gap, gap - step), size = size, cornerRadius = round)
                drawRoundRect(colors.background, size = size, cornerRadius = round)
            }
            .then(
                if (book.isOwned) Modifier.background(color, shape) else Modifier.dashedOutline(colors.dashes, 3.dp, openFoot = false),
            ),
    )
}
