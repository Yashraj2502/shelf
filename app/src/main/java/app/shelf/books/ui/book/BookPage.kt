package app.shelf.books.ui.book

import android.content.ActivityNotFoundException
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import app.shelf.books.R
import app.shelf.books.domain.Book
import app.shelf.books.domain.Found
import app.shelf.books.domain.webAddress
import app.shelf.books.ui.BarButton
import app.shelf.books.ui.BookCover
import app.shelf.books.ui.FieldLabel
import app.shelf.books.ui.FieldShape
import app.shelf.books.ui.FullRun
import app.shelf.books.ui.LabelledField
import app.shelf.books.ui.Lookup
import app.shelf.books.ui.MainButton
import app.shelf.books.ui.OnlyFields
import app.shelf.books.ui.PlainTextField
import app.shelf.books.ui.SideBySide
import app.shelf.books.ui.Suggestions
import app.shelf.books.ui.TextBox
import app.shelf.books.ui.dashedOutline
import app.shelf.books.ui.largeText
import app.shelf.books.ui.linkKeyboard
import app.shelf.books.ui.nameKeyboard
import app.shelf.books.ui.smallestText
import app.shelf.books.ui.spoken
import app.shelf.books.ui.spokenSeries
import app.shelf.books.ui.theme.FixedColors
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType
import app.shelf.books.ui.volumesText

/** What I can do on a book's page. */
class BookActions(
    val leave: (Leave) -> Unit,
    val discard: () -> Unit,
    val save: () -> Unit,
    val bought: () -> Unit,
    val notMine: () -> Unit,
    val gotNextVolume: () -> Unit,
    val remove: () -> Unit,
    val linkNotOpened: () -> Unit,
    val lookUp: () -> Unit = {},
    val pick: (Found) -> Unit = {},
)

fun BookViewModel.actions() =
    BookActions(::leave, ::discard, ::save, ::bought, ::notMine, ::gotNextVolume, ::remove, ::linkNotOpened, ::lookUp, ::pick)

@Composable
fun BookPageView(page: BookPage, actions: BookActions) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(ShelfTheme.colors.background)
            // Taps between the fields must not reach the shelf below.
            .pointerInput(Unit) {}
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val maxHeight = maxHeight
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            val width = Modifier.widthIn(max = 600.dp).fillMaxWidth()
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .then(width),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    BarButton(stringResource(R.string.back), ShelfType.StrongButton, ShelfTheme.colors.ink) {
                        actions.leave(Leave.Close)
                    }
                    BarButton(stringResource(R.string.remove), ShelfType.TextButton, ShelfTheme.colors.error, onClick = actions.remove)
                }
                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (page.book.isSeries) SeriesHead(page, actions) else BookHead(page)
                    Fields(page, actions)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (page.lookup != Lookup.Asking) {
                            Box(Modifier.outdent(8.dp)) {
                                BarButton(
                                    text = stringResource(R.string.lookup_again),
                                    style = ShelfType.TextButton,
                                    color = ShelfTheme.colors.ink,
                                    onClick = actions.lookUp,
                                )
                            }
                        }
                        Suggestions(page.lookup, actions.pick)
                    }
                    if (page.book.owned) {
                        Box(Modifier.outdent(8.dp)) {
                            BarButton(
                                text = stringResource(R.string.book_i_dont_have),
                                style = ShelfType.TextButton,
                                color = ShelfTheme.colors.secondary,
                                onClick = actions.notMine,
                            )
                        }
                    }
                }
            }
            if (maxHeight >= OnlyFields) {
                BottomBar(page, actions, width.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 20.dp))
            }
        }
    }
}

@Composable
private fun BookHead(page: BookPage) {
    if (largeText()) {
        BigCover(page.shown, page.shown.author, page.shown.spoken())
        Names(page.form, ShelfType.BookTitle)
        if (page.shown.isOwned) Rating(page.form, words = true)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            BigCover(page.shown, page.shown.author, page.shown.spoken())
            Column(Modifier.weight(1f).heightIn(min = 206.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Names(page.form, ShelfType.BookTitle)
                if (page.shown.isOwned) Rating(page.form, words = true)
            }
        }
    }
}

@Composable
private fun BigCover(book: Book, foot: String, spoken: String) {
    BookCover(
        book = book,
        titleStyle = ShelfType.BigCoverTitle,
        authorStyle = ShelfType.BigCoverAuthor,
        foot = foot,
        spoken = spoken,
        corner = 5.dp,
        padding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        evenToBuy = true,
        modifier = Modifier.size(138.dp, 206.dp),
    )
}

/** Title and author. They look like headings, and can be edited where they stand. */
@Composable
private fun Names(form: BookForm, titleStyle: TextStyle) {
    Column(Modifier.outdent(6.dp)) {
        PlainTextField(
            label = stringResource(R.string.field_title),
            state = form.title,
            style = titleStyle,
            placeholder = stringResource(R.string.field_title),
            keyboard = nameKeyboard,
            oneParagraph = true,
            padding = PaddingValues(6.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        PlainTextField(
            label = stringResource(R.string.field_author),
            state = form.author,
            style = ShelfType.PageAuthor,
            color = ShelfTheme.colors.secondary,
            placeholder = stringResource(R.string.field_author),
            keyboard = nameKeyboard,
            oneParagraph = true,
            padding = PaddingValues(6.dp),
            // The text is lower than a finger needs. The room is below it, so that it stays close to the title.
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )
    }
}

/** Lets the ring around a field stand outside the margin, so that the text itself lines up with the page. */
private fun Modifier.outdent(by: Dp) = layout { measurable, constraints ->
    val out = by.roundToPx()
    val content = measurable.measure(constraints.offset(horizontal = out * 2, vertical = out * 2))
    layout(content.width - out * 2, content.height - out * 2) { content.place(-out, -out) }
}

private const val STAR = "M12 2.8l2.8 5.9 6.4.8-4.7 4.4 1.2 6.4L12 17.2l-5.7 3.1 1.2-6.4L2.8 9.5l6.4-.8z"

@Composable
private fun Rating(form: BookForm, words: Boolean) {
    val rating = form.rating
    val ink = ShelfTheme.colors.ink
    Column {
        Row(
            Modifier
                // The first star itself lines up with the page, not the room around it.
                .offset(x = if (words) (-4).dp else (-9).dp)
                .widthIn(max = 240.dp),
        ) {
            for (star in 1..5) {
                val filled = star <= rating
                val name = pluralStringResource(R.plurals.stars, star, star)
                Box(
                    Modifier
                        .weight(1f, fill = false)
                        // Beside a cover on a phone, they share what room there is.
                        .size(48.dp)
                        .clip(CircleShape)
                        .selectable(selected = star == rating, role = Role.RadioButton) { form.rate(star) }
                        .semantics { contentDescription = name }
                        .drawWithCache {
                            val path = PathParser().parsePathString(STAR).toPath()
                            val stroke = Stroke(1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            val side = 30.dp.toPx()
                            onDrawBehind {
                                translate((size.width - side) / 2, (size.height - side) / 2) {
                                    scale(side / 24f, pivot = Offset.Zero) {
                                        if (filled) drawPath(path, FixedColors.Mustard)
                                        drawPath(path, ink, style = stroke)
                                    }
                                }
                            }
                        },
                )
            }
        }
        if (words) {
            Text(
                text = stringArrayResource(R.array.rating_words)[rating.coerceIn(0, 5)],
                style = ShelfType.RatingWord,
                color = ShelfTheme.colors.secondary,
            )
        }
    }
}

@Composable
private fun SeriesHead(page: BookPage, actions: BookActions) {
    when {
        // The drawn picture is below already, across all volumes.
        page.shown.coverPath == null -> Names(page.form, ShelfType.PageTitle)
        largeText() -> {
            BigCover(page.shown, foot = "", page.shown.spokenSeries())
            Names(page.form, ShelfType.PageTitle)
        }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            BigCover(page.shown, foot = "", page.shown.spokenSeries())
            Box(Modifier.weight(1f)) { Names(page.form, ShelfType.BookTitle) }
        }
    }
    if (page.languages.size > 1) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (language in page.languages) {
                val selected = language.id == page.book.id
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(if (selected) ShelfTheme.colors.ink else ShelfTheme.colors.field)
                        .selectable(selected, role = Role.Tab) {
                            if (!selected) actions.leave(Leave.To(language.id))
                        }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = language.language.ifEmpty { stringResource(R.string.shelf_other) },
                        style = ShelfType.StrongButton,
                        color = if (selected) ShelfTheme.colors.background else ShelfTheme.colors.ink,
                    )
                }
            }
        }
    }
    if (page.form.volumesOut > 0) FullRun(page.shown)
    Text(page.shown.volumesText(), style = ShelfType.Progress, color = ShelfTheme.colors.ink)
    Column {
        VolumeGrid(page)
        page.form.removableVolume?.let {
            Box(Modifier.outdent(8.dp).padding(top = 8.dp)) {
                BarButton(
                    text = stringResource(R.string.volume_not_out, it),
                    style = ShelfType.TextButton,
                    color = ShelfTheme.colors.secondary,
                    onClick = page.form::removeLastVolume,
                )
            }
        }
    }
    if (page.shown.isOwned) Rating(page.form, words = false)
}

private val CellGap = 6.dp

/** Seven on most phones, as in the design. Fewer on a narrow one, so that each stays large enough to tap. */
private fun volumesPerRow(width: Dp) = ((width + CellGap) / 50.dp).toInt().coerceIn(1, 7)

/** The last cell adds a volume that came out. */
@Composable
private fun VolumeGrid(page: BookPage) {
    val cells = (1..page.form.volumesOut).toList() + 0
    BoxWithConstraints {
        val perRow = volumesPerRow(maxWidth)
        Column(verticalArrangement = Arrangement.spacedBy(CellGap)) {
            for (row in cells.chunked(perRow)) {
                Row(horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                    for (number in row) {
                        if (number == 0) NewVolume(page.form) else VolumeCell(page, number)
                    }
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private val CellShape = RoundedCornerShape(9.dp)

@Composable
private fun RowScope.VolumeCell(page: BookPage, number: Int) {
    val colors = ShelfTheme.colors
    val owned = number in page.form.ownedVolumes
    val next = number == page.nextVolume
    val name = stringResource(R.string.volume_name, number)
    val state = stringResource(
        when {
            owned -> R.string.volume_owned
            next -> R.string.volume_next
            else -> R.string.volume_missing
        },
    )
    val look = when {
        owned -> Modifier.background(colors.ink, CellShape)
        next -> Modifier.background(FixedColors.Mustard, CellShape)
        else -> Modifier.dashedOutline(colors.dashes, corner = 9.dp, openFoot = false)
    }
    CellText(
        text = "$number",
        color = if (owned) colors.background else if (next) FixedColors.DarkText else colors.ink,
        modifier = Modifier
            .weight(1f)
            .clip(CellShape)
            .then(look)
            .toggleable(owned, role = Role.Checkbox) { page.form.toggleVolume(number) }
            .semantics {
                contentDescription = name
                stateDescription = state
            },
    )
}

@Composable
private fun RowScope.NewVolume(form: BookForm) {
    val name = stringResource(R.string.volume_new_spoken)
    CellText(
        text = stringResource(R.string.volume_new),
        color = ShelfTheme.colors.ink,
        modifier = Modifier
            .weight(1f)
            .clip(CellShape)
            .background(ShelfTheme.colors.field)
            .clickable(role = Role.Button) { form.addVolume() }
            .semantics { contentDescription = name },
    )
}

/** One short word that shrinks to fit its cell. */
@Composable
private fun CellText(text: String, color: Color, modifier: Modifier) {
    val style = ShelfType.StrongButton
    Box(modifier.height(48.dp).padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
        BasicText(
            text = text,
            style = style.copy(textAlign = TextAlign.Center),
            color = { color },
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(
                minFontSize = minOf(smallestText().value, style.fontSize.value).sp,
                maxFontSize = style.fontSize,
                stepSize = 0.5.sp,
            ),
        )
    }
}

@Composable
private fun Fields(page: BookPage, actions: BookActions) {
    val form = page.form
    LabelledField(
        label = stringResource(if (page.shown.isOwned) R.string.field_why_bought else R.string.field_why_want),
        state = form.why,
        placeholder = stringResource(R.string.field_why_hint),
        tall = true,
    )
    if (page.shown.isOwned) {
        LabelledField(
            label = stringResource(R.string.field_opinion),
            state = form.opinion,
            placeholder = stringResource(R.string.field_opinion_hint),
            tall = true,
        )
    }
    LinkField(form.link, actions.linkNotOpened)
    SideBySide(
        first = {
            LabelledField(
                label = stringResource(R.string.field_category),
                state = form.category,
                placeholder = stringResource(R.string.shelf_unsorted),
                keyboard = nameKeyboard,
                modifier = it,
            )
        },
        second = {
            LabelledField(
                label = stringResource(R.string.field_sub_category),
                state = form.subCategory,
                placeholder = stringResource(R.string.field_optional),
                keyboard = nameKeyboard,
                modifier = it,
            )
        },
    )
    SideBySide(
        first = {
            LabelledField(
                label = stringResource(R.string.field_language),
                state = form.language,
                placeholder = stringResource(R.string.field_optional),
                keyboard = nameKeyboard,
                modifier = it,
            )
        },
    )
}

@Composable
private fun LinkField(link: TextFieldState, onNotOpened: () -> Unit) {
    val browser = LocalUriHandler.current
    val label = stringResource(R.string.field_link)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextBox(
                label = label,
                state = link,
                placeholder = stringResource(R.string.field_link_hint),
                keyboard = linkKeyboard,
                modifier = Modifier.weight(1f),
            )
            if (link.text.isNotBlank()) {
                Box(
                    Modifier
                        .clip(FieldShape)
                        .background(FixedColors.Sky)
                        .clickable(role = Role.Button) {
                            val address = webAddress(link.text.toString())
                            try {
                                if (address == null) onNotOpened() else browser.openUri(address)
                            } catch (_: ActivityNotFoundException) {
                                onNotOpened()
                            } catch (_: IllegalArgumentException) {
                                // This is how Compose reports that no app can open it.
                                onNotOpened()
                            }
                        }
                        .heightIn(min = 50.dp)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.open), style = ShelfType.StrongButton, color = FixedColors.DarkText)
                }
            }
        }
    }
}

@Composable
private fun BottomBar(page: BookPage, actions: BookActions, modifier: Modifier) {
    val colors = ShelfTheme.colors
    val focus = LocalFocusManager.current
    val save = {
        focus.clearFocus()
        actions.save()
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        page.problem?.let {
            Text(
                text = stringResource(it),
                style = ShelfType.Notice,
                color = colors.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }
        if (page.asking != null) {
            Text(
                text = stringResource(R.string.unsaved_changes),
                style = ShelfType.Question,
                color = colors.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Assertive },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MainButton(
                    text = stringResource(R.string.discard),
                    onClick = actions.discard,
                    background = colors.field,
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                MainButton(stringResource(R.string.save), save, Modifier.weight(1f))
            }
            return@Column
        }
        val done = page.step == SaveStep.Saved
        val next = page.nextVolume
        val (label, action) = when {
            done -> stringResource(R.string.saved) to null
            page.changed || page.step == SaveStep.Saving -> stringResource(R.string.save_changes) to save
            next != null -> stringResource(R.string.series_i_got, next) to actions.gotNextVolume
            page.book.isGift -> stringResource(R.string.book_i_bought_gift) to actions.bought
            !page.book.isSeries && !page.book.isOwned -> stringResource(R.string.book_i_bought) to actions.bought
            else -> stringResource(R.string.everything_saved) to null
        }
        val background by animateColorAsState(
            if (done) FixedColors.Green else if (action == null) colors.field else colors.ink,
            label = "button",
        )
        val color = if (done) FixedColors.LightText else if (action == null) colors.secondary else colors.background
        MainButton(
            text = label,
            onClick = { action?.invoke() },
            enabled = action != null,
            background = background,
            color = color,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { if (done) liveRegion = LiveRegionMode.Polite },
            icon = {
                if (action == null) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = color)
            },
        )
    }
}
