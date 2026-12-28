package app.shelf.books.ui.add

import android.icu.text.ListFormatter
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.shelf.books.R
import app.shelf.books.domain.Match
import app.shelf.books.domain.NewBookCheck
import app.shelf.books.domain.Volumes
import app.shelf.books.domain.isUnsorted
import app.shelf.books.domain.sameTitle
import app.shelf.books.ui.FieldLabel
import app.shelf.books.ui.LabelledField
import app.shelf.books.ui.MainButton
import app.shelf.books.ui.Note
import app.shelf.books.ui.PlainTextField
import app.shelf.books.ui.SideBySide
import app.shelf.books.ui.Suggestions
import app.shelf.books.ui.linkKeyboard
import app.shelf.books.ui.nameKeyboard
import app.shelf.books.ui.theme.FixedColors
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType
import java.util.Locale

/** The Add tab. Once a title is typed, the Save button stands where the pill was. */
@Composable
fun AddPage(
    model: AddViewModel,
    onScan: () -> Unit,
    onOpen: (bookId: Long) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val form = model.form
    val check = model.check
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val width = Modifier.widthIn(max = 600.dp).fillMaxWidth()
        Row(
            width.padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.add_title),
                style = ShelfType.Heading,
                color = ShelfTheme.colors.ink,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            // Keeps the heading in its place while the button is not there.
            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                if (form.hasTitle || form.isbn != null) {
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onCancel)
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.add_cancel),
                            style = ShelfType.StrongButton,
                            color = ShelfTheme.colors.ink,
                        )
                    }
                }
            }
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .then(width)
                .padding(start = 20.dp, end = 20.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BigButton(stringResource(R.string.add_scan), R.drawable.ic_barcode, FixedColors.Mustard, onScan)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TitleField(form)
                form.isbn?.let { Note(stringResource(R.string.add_scanned, it)) }
                val details = form.found?.takeIf { sameTitle(it.title, form.title.text.toString()) }
                if (details != null && details.author.isNotEmpty()) {
                    Note(stringResource(R.string.lookup_found, details.author))
                }
                if (check.match == null) Suggestions(model.lookup, model::pick)
            }
            check.match?.let { MatchBox(it, check, form, onOpen) }
            Copies(form, check)
            LabelledField(
                label = stringResource(R.string.add_why),
                state = form.why,
                placeholder = stringResource(R.string.add_why_hint),
                tall = true,
            )
            LabelledField(
                label = stringResource(R.string.field_link),
                state = form.link,
                placeholder = stringResource(R.string.field_link_hint),
                keyboard = linkKeyboard,
            )
            LabelledField(
                label = stringResource(R.string.field_author),
                state = form.author,
                placeholder = stringResource(R.string.field_optional),
                keyboard = nameKeyboard,
            )
            Shelf(form, check)
            LabelledField(
                label = stringResource(R.string.field_language),
                state = form.language,
                placeholder = stringResource(R.string.add_language_hint),
                keyboard = nameKeyboard,
            )
            // Lets the last field scroll clear of the pill.
            Spacer(Modifier.height(if (form.hasTitle) 4.dp else 92.dp))
        }
        if (form.hasTitle) {
            Column(
                width.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                model.problem?.let { Mistake(stringResource(it)) }
                val ready = check.canSave && !model.saving
                MainButton(
                    text = stringResource(if (check.isSeries) R.string.add_save_series else R.string.add_save_book),
                    onClick = onSave,
                    enabled = ready,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (check.canSave) 1f else 0.35f),
                )
            }
        }
    }
}

@Composable
private fun BigButton(text: String, @DrawableRes icon: Int, color: Color, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(color)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 100.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = FixedColors.DarkText)
        Text(text, style = ShelfType.RowTitle, color = FixedColors.DarkText)
    }
}

@Composable
private fun TitleField(form: AddForm) {
    val label = stringResource(R.string.field_title)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        PlainTextField(
            label = label,
            state = form.title,
            style = ShelfType.LongText,
            placeholder = stringResource(R.string.add_title_hint),
            singleLine = true,
            keyboard = nameKeyboard,
            padding = PaddingValues(horizontal = 14.dp),
            alignment = Alignment.CenterStart,
            outline = ShelfTheme.colors.ink,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        )
    }
}

/** Says that I have this already, before I buy it twice. */
@Composable
private fun MatchBox(match: Match, check: NewBookCheck, form: AddForm, onOpen: (bookId: Long) -> Unit) {
    val marksOwned = match is Match.ToBuy && form.owned
    Column(
        Modifier
            .fillMaxWidth()
            .background(FixedColors.Brick, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = when (match) {
                    is Match.Owned -> stringResource(R.string.add_owned)
                    is Match.ToBuy -> stringResource(R.string.add_to_buy)
                    is Match.Collected -> if (match.languages.isEmpty()) {
                        stringResource(R.string.add_collected)
                    } else {
                        val names = ListFormatter.getInstance(Locale.ENGLISH).format(match.languages)
                        stringResource(R.string.add_collected_in, names)
                    }
                },
                style = ShelfType.Warning,
                color = FixedColors.LightText,
            )
            Text(
                text = stringResource(if (marksOwned) R.string.add_marks_owned else R.string.add_other_language),
                style = ShelfType.Notice,
                color = FixedColors.LightText,
            )
        }
        val button = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(FixedColors.LightText)
        if (match is Match.Collected) {
            BoxButton(
                text = stringResource(R.string.add_open_series),
                modifier = button.clickable(role = Role.Button) { onOpen(match.series.first().id) },
            )
        } else {
            BoxButton(
                text = stringResource(if (check.isGift) R.string.add_is_gift else R.string.add_gift),
                modifier = button.toggleable(check.isGift, role = Role.Checkbox) { form.toggleGift() },
            )
        }
    }
}

@Composable
private fun BoxButton(text: String, modifier: Modifier) {
    Box(
        modifier
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = ShelfType.StrongButton, color = FixedColors.DarkText)
    }
}

/** What I have of it: yes or no for a book, volumes for a series. */
@Composable
private fun Copies(form: AddForm, check: NewBookCheck) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SwitchRow(stringResource(R.string.add_series), check.isSeries) { form.series = !check.isSeries }
        if (!check.isSeries) {
            SwitchRow(stringResource(R.string.add_have_it), form.owned) { form.toggleOwned() }
            return@Column
        }
        var typingVolumes by remember { mutableStateOf(false) }
        // Numbers with punctuation, so not the plain number keyboard.
        val numbers = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Done,
        )
        // "1-" is on its way to "1-5", so it is not a mistake yet.
        val unfinished = typingVolumes && Volumes.parse(form.volumesOwned.text.trimEnd('-', '–', ' ').toString()) != null
        SideBySide(
            first = {
                Column(it, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LabelledField(
                        label = stringResource(R.string.add_volumes),
                        state = form.volumesOwned,
                        placeholder = stringResource(R.string.add_volumes_hint),
                        keyboard = numbers,
                        modifier = Modifier.onFocusChanged { focus -> typingVolumes = focus.hasFocus },
                    )
                    if (check.volumes == null && !unfinished) Mistake(stringResource(R.string.add_volumes_mistake))
                }
            },
            second = {
                Column(it, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LabelledField(
                        label = stringResource(R.string.add_out),
                        state = form.volumesOut,
                        placeholder = stringResource(R.string.add_out_hint),
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    )
                    if (check.out == null) Mistake(stringResource(R.string.add_out_mistake))
                }
            },
            firstWeight = 1.5f,
        )
    }
}

@Composable
private fun Shelf(form: AddForm, check: NewBookCheck) {
    val joins = check.joins
    if (joins != null) {
        // Both languages stand in one row, so there is no shelf to choose.
        val category = joins.category.takeUnless(::isUnsorted) ?: stringResource(R.string.shelf_unsorted)
        val shelf = if (joins.subCategory.isEmpty()) {
            category
        } else {
            stringResource(R.string.add_shelf_path, category, joins.subCategory)
        }
        Note(stringResource(R.string.add_joins, shelf))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SideBySide(
            first = {
                LabelledField(
                    label = stringResource(R.string.field_category),
                    state = form.category,
                    placeholder = stringResource(R.string.field_optional),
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
        if (check.newShelf != null) Note(stringResource(R.string.add_new_shelf))
    }
}

@Composable
private fun Mistake(text: String) {
    Text(
        text = text,
        style = ShelfType.FieldNote,
        color = ShelfTheme.colors.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

private val SwitchOff = Color(0xFF8A8A90)

@Composable
private fun SwitchRow(text: String, on: Boolean, onToggle: () -> Unit) {
    val colors = ShelfTheme.colors
    val track by animateColorAsState(if (on) colors.ink else SwitchOff, label = "switch")
    val place by animateFloatAsState(if (on) 1f else 0f, label = "knob")
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(on, role = Role.Switch) { onToggle() }
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = ShelfType.SwitchLabel, color = colors.ink, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .size(56.dp, 32.dp)
                .background(track, CircleShape)
                .padding(4.dp),
        ) {
            Box(
                Modifier
                    .offset { IntOffset((24.dp * place).roundToPx(), 0) }
                    .size(24.dp)
                    .background(colors.background, CircleShape),
            )
        }
    }
}
