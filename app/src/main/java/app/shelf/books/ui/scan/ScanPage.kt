package app.shelf.books.ui.scan

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shelf.books.R
import app.shelf.books.domain.Book
import app.shelf.books.domain.Edition
import app.shelf.books.domain.ScanMatch
import app.shelf.books.domain.ShelfName
import app.shelf.books.domain.isUnsorted
import app.shelf.books.scan.BarcodeCamera
import app.shelf.books.scan.FRAME_HEIGHT
import app.shelf.books.scan.FRAME_WIDTH
import app.shelf.books.ui.BookCover
import app.shelf.books.ui.MainButton
import app.shelf.books.ui.PlainTextField
import app.shelf.books.ui.theme.FixedColors
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType

private val Dark = FixedColors.DarkText
private val Light = FixedColors.LightText

/** [active] is false while a book's page covers this one. The camera is then off. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanPage(
    model: ScanViewModel,
    active: Boolean,
    onDone: () -> Unit,
    onOpen: (bookId: Long) -> Unit,
    /** Goes to Add with what is known, which may be only the number. */
    onEdit: (isbn: String, edition: Edition?) -> Unit,
) {
    LightStatusBar(active)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Dark)
            // Taps beside the buttons must not reach the tabs below.
            .pointerInput(Unit) {},
    ) {
        val sideways = maxWidth > maxHeight && maxHeight < 480.dp
        // The keyboard needs the room while I type a number.
        val scan = model.scan.takeUnless { WindowInsets.isImeVisible }
        val safe = WindowInsets.safeDrawing
        if (sideways) {
            Row(Modifier.windowInsetsPadding(safe)) {
                Column(Modifier.weight(1f)) {
                    Header(onDone)
                    Finder(model, active, Modifier.weight(1f))
                }
                if (scan != null) Sheet(model, scan, onOpen, onEdit, Modifier.weight(1f).align(Alignment.Bottom))
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.weight(1f).windowInsetsPadding(if (scan == null) safe else safe.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                    Header(onDone)
                    Finder(model, active, Modifier.weight(1f))
                }
                if (scan != null) {
                    Sheet(model, scan, onOpen, onEdit, Modifier.heightIn(max = this@BoxWithConstraints.maxHeight * 0.55f))
                }
            }
        }
    }
}

private val wide = Modifier.fillMaxWidth()

/** This page is dark in light mode too, so the clock and battery must be light. */
@Composable
private fun LightStatusBar(active: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(active) {
        val bars = WindowCompat.getInsetsController(window, view)
        val before = bars.isAppearanceLightStatusBars
        if (active) bars.isAppearanceLightStatusBars = false
        onDispose { bars.isAppearanceLightStatusBars = before }
    }
}

@Composable
private fun Header(onDone: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.scan_title),
            style = ShelfType.PageTitle,
            color = Light,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        PlainButton(stringResource(R.string.scan_done), Light, onClick = onDone)
    }
}

private enum class Access { Asking, Allowed, Refused }

@Composable
private fun Finder(model: ScanViewModel, active: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    fun isAllowed() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var access by remember { mutableStateOf(if (isAllowed()) Access.Allowed else Access.Asking) }
    var askedBefore by rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var typing by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(RequestPermission()) { access = if (it) Access.Allowed else Access.Refused }
    LaunchedEffect(Unit) {
        when {
            access == Access.Allowed -> Unit
            // Asked once on this page. After that only when I press the button.
            askedBefore -> access = Access.Refused
            else -> {
                askedBefore = true
                ask.launch(Manifest.permission.CAMERA)
            }
        }
    }
    // I may have allowed it in Android's settings meanwhile.
    LifecycleResumeEffect(Unit) {
        if (isAllowed()) access = Access.Allowed
        onPauseOrDispose {}
    }

    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        val works = access != Access.Refused && !failed
        if (works) {
            Box(
                Modifier
                    .widthIn(max = FRAME_WIDTH.dp)
                    .fillMaxWidth()
                    .aspectRatio(FRAME_WIDTH / FRAME_HEIGHT.toFloat())
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF2C2C31))
                    .border(3.dp, FixedColors.Mustard, RoundedCornerShape(20.dp)),
            ) {
                if (access == Access.Allowed && active) {
                    BarcodeCamera(model::seen, onFailed = { failed = true }, modifier = Modifier.fillMaxSize().padding(3.dp).clip(RoundedCornerShape(17.dp)))
                }
            }
        }
        val help = when {
            access == Access.Refused -> R.string.scan_refused
            failed -> R.string.scan_camera_failed
            model.notABook -> R.string.scan_not_a_book
            else -> R.string.scan_help
        }
        Text(
            text = stringResource(help),
            style = ShelfType.LongText,
            color = Light,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (access == Access.Refused) {
            PlainButton(stringResource(R.string.scan_allow), Light, underlined = true) {
                // After a second refusal Android no longer shows its question, so only its settings help.
                if (activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == true) {
                    ask.launch(Manifest.permission.CAMERA)
                } else {
                    try {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                        )
                    } catch (_: ActivityNotFoundException) {
                        ask.launch(Manifest.permission.CAMERA)
                    }
                }
            }
        }
        if (typing || !works) {
            TypedIsbn(model)
        } else {
            PlainButton(stringResource(R.string.scan_type), Light, underlined = true) { typing = true }
        }
    }
}

@Composable
private fun TypedIsbn(model: ScanViewModel) {
    val focus = LocalFocusManager.current
    Column(Modifier.widthIn(max = 400.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PlainTextField(
            label = stringResource(R.string.scan_isbn),
            state = model.typed,
            style = ShelfType.SearchText,
            placeholder = stringResource(R.string.scan_isbn_hint),
            singleLine = true,
            // Letters too, because an old ISBN can end in X.
            keyboard = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
            padding = PaddingValues(horizontal = 16.dp),
            alignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .background(ShelfTheme.colors.field, RoundedCornerShape(12.dp))
                .heightIn(min = 54.dp),
        )
        if (model.typedWrong) {
            Text(
                text = stringResource(R.string.scan_isbn_mistake),
                style = ShelfType.FieldNote,
                color = Light,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        MainButton(
            text = stringResource(R.string.scan_look_up),
            background = FixedColors.Mustard,
            color = Dark,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                focus.clearFocus()
                model.lookUpTyped()
            },
        )
    }
}

/** What the scan found, with the one thing to do about it. */
@Composable
private fun Sheet(
    model: ScanViewModel,
    scan: Scan,
    onOpen: (bookId: Long) -> Unit,
    onEdit: (isbn: String, edition: Edition?) -> Unit,
    modifier: Modifier,
) {
    val colors = ShelfTheme.colors
    val library by model.library.collectAsStateWithLifecycle()
    fun Book.now() = library.find { it.id == id } ?: this
    Column(
        modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (scan) {
            is Scan.Asking -> Facts(stringResource(R.string.lookup_asking), stringResource(R.string.scan_number, scan.isbn))
            is Scan.Unknown -> {
                Facts(stringResource(R.string.scan_unknown), stringResource(R.string.scan_number, scan.isbn))
                WideButton(stringResource(R.string.scan_by_hand)) { onEdit(scan.isbn, null) }
            }
            is Scan.NoAnswer -> {
                Facts(stringResource(R.string.scan_no_answer), stringResource(R.string.scan_number, scan.isbn))
                WideButton(stringResource(R.string.scan_again), model::tryAgain)
                PlainButton(stringResource(R.string.scan_by_hand), colors.ink, wide) { onEdit(scan.isbn, null) }
            }
            is Scan.Known -> Known(scan, { it.now() }, model::add, onOpen, onEdit)
            is Scan.Added -> {
                Facts(
                    head = scan.book.title,
                    about = scan.book.author,
                    state = if (scan.volume == null) {
                        stringResource(R.string.scan_added)
                    } else {
                        stringResource(R.string.scan_added_volume, scan.volume)
                    },
                    book = scan.book.now(),
                )
                PlainButton(stringResource(R.string.undo), colors.ink, wide, underlined = true, onClick = model::undo)
            }
        }
        model.problem?.let {
            Text(
                text = stringResource(it),
                style = ShelfType.FieldNote,
                color = colors.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun Known(
    scan: Scan.Known,
    now: (Book) -> Book,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onEdit: (String, Edition?) -> Unit,
) {
    val ink = ShelfTheme.colors.ink
    when (val match = scan.match) {
        is ScanMatch.Owned -> {
            Facts(
                head = match.book.title,
                about = listOf(match.book.language, match.book.author).filter { it.isNotEmpty() }.joinToString(", "),
                state = if (match.volume == null) stringResource(R.string.add_owned) else stringResource(R.string.scan_owned_volume, match.volume),
                warning = true,
                book = now(match.book),
            )
            PlainButton(stringResource(R.string.scan_open), ink, wide) { onOpen(match.book.id) }
        }
        is ScanMatch.ToBuy -> {
            Facts(match.book.title, match.book.author, stringResource(R.string.scan_to_buy), book = now(match.book))
            WideButton(stringResource(R.string.book_i_bought), onAdd)
            PlainButton(stringResource(R.string.scan_open), ink, wide) { onOpen(match.book.id) }
        }
        is ScanMatch.Missing -> {
            Facts(
                head = match.book.title,
                about = listOf(match.book.language, match.book.author).filter { it.isNotEmpty() }.joinToString(", "),
                state = stringResource(R.string.search_lack, match.volume),
                book = now(match.book),
            )
            WideButton(stringResource(R.string.series_i_got, match.volume), onAdd)
            PlainButton(stringResource(R.string.scan_open), ink, wide) { onOpen(match.book.id) }
        }
        is ScanMatch.New -> {
            val edition = scan.edition ?: return
            Facts(
                head = edition.found.title,
                about = listOfNotNull(edition.language.takeIf { edition.volume != null }, edition.found.author.ifEmpty { null }).joinToString(", "),
                state = stringResource(
                    if (edition.volume == null) R.string.scan_new else R.string.scan_new_series,
                    shelfText(scan.shelf ?: ShelfName("")),
                ),
            )
            WideButton(
                text = if (edition.volume == null) stringResource(R.string.scan_add) else stringResource(R.string.series_i_got, edition.volume),
                onClick = onAdd,
            )
            PlainButton(stringResource(R.string.scan_edit), ink, wide) { onEdit(scan.isbn, edition) }
        }
    }
}

@Composable
private fun shelfText(shelf: ShelfName): String = when {
    isUnsorted(shelf.category) -> stringResource(R.string.shelf_unsorted)
    shelf.subCategory.isEmpty() -> shelf.category
    else -> stringResource(R.string.add_shelf_path, shelf.category, shelf.subCategory)
}

@Composable
private fun Facts(head: String, about: String, state: String? = null, warning: Boolean = false, book: Book? = null) {
    val colors = ShelfTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (book?.coverPath != null) {
            BookCover(
                // As a single book, because a series would have its count across the picture.
                book = book.copy(isSeries = false),
                titleStyle = ShelfType.CoverAuthor,
                authorStyle = ShelfType.CoverAuthor,
                evenToBuy = true,
                modifier = Modifier.size(60.dp, 90.dp).clearAndSetSemantics {},
            )
        }
        FactLines(head, about, state, if (warning) colors.error else colors.ink)
    }
}

@Composable
private fun FactLines(head: String, about: String, state: String?, stateColor: Color) {
    val colors = ShelfTheme.colors
    Column(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(head, style = ShelfType.Warning, color = colors.ink)
        if (about.isNotEmpty()) Text(about, style = ShelfType.FieldNote, color = colors.secondary)
        if (state != null) Text(state, style = ShelfType.StrongButton, color = stateColor)
    }
}

@Composable
private fun WideButton(text: String, onClick: () -> Unit) = MainButton(text, onClick, Modifier.fillMaxWidth())

@Composable
private fun PlainButton(text: String, color: Color, modifier: Modifier = Modifier, underlined: Boolean = false, onClick: () -> Unit) {
    val style = ShelfType.StrongButton
    Box(
        modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = if (underlined) style.copy(textDecoration = TextDecoration.Underline) else style, color = color, textAlign = TextAlign.Center)
    }
}
