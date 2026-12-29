package app.shelf.books.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.shelf.books.domain.NewBook
import app.shelf.books.domain.toNewBook
import app.shelf.books.ui.add.AddPage
import app.shelf.books.ui.add.AddViewModel
import app.shelf.books.ui.book.BookPageView
import app.shelf.books.ui.book.BookViewModel
import app.shelf.books.ui.book.actions
import app.shelf.books.ui.scan.ScanPage
import app.shelf.books.ui.scan.ScanViewModel
import app.shelf.books.ui.search.SearchPage
import app.shelf.books.ui.search.SearchViewModel
import app.shelf.books.ui.settings.SettingsPage
import app.shelf.books.ui.settings.SettingsViewModel
import app.shelf.books.ui.shelf.ShelfPage
import app.shelf.books.ui.theme.ShelfTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShelfApp(
    notices: Notices,
    /** Text from another app, for a new book. */
    shared: String? = null,
    onSharedTaken: () -> Unit = {},
    /** I tapped the reminder to save a backup. */
    toSettings: Boolean = false,
    onSettingsOpened: () -> Unit = {},
    model: BookViewModel = viewModel(factory = BookViewModel.Factory),
    add: AddViewModel = viewModel(factory = AddViewModel.Factory),
    search: SearchViewModel = viewModel(factory = SearchViewModel.Factory),
    scan: ScanViewModel = viewModel(factory = ScanViewModel.Factory),
    settings: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val pager = rememberPagerState { Tab.entries.size }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val goTo = { tab: Tab ->
        focus.clearFocus()
        scope.launch { pager.animateScrollToPage(tab.ordinal) }
        Unit
    }
    // The pill and swiping are off, so that I do not leave a half written book by accident.
    val writing = add.form.hasTitle && pager.targetPage == Tab.Add.ordinal
    LaunchedEffect(add.added) { if (add.added != null) goTo(Tab.Shelf) }
    LaunchedEffect(shared) {
        if (shared == null) return@LaunchedEffect
        add.share(shared)
        scan.close()
        settings.close()
        // Asks first if that page has changes, and then Add is behind it.
        model.leave()
        goTo(Tab.Add)
        onSharedTaken()
    }
    LaunchedEffect(toSettings) {
        if (!toSettings) return@LaunchedEffect
        focus.clearFocus()
        scan.close()
        settings.open()
        // Asks first if that page has changes, and then Settings is behind it.
        model.leave()
        onSettingsOpened()
    }
    // The keyboard must not stay open for a field on another tab.
    LaunchedEffect(pager.targetPage) { focus.clearFocus() }
    // Goes back to the shelf. What I typed stays on Add. While the keyboard is open, back only closes that:
    // Android asks the newest handler first, and this one would be newer than the keyboard's.
    BackHandler(enabled = writing && !WindowInsets.isImeVisible) { goTo(Tab.Shelf) }

    Box(
        Modifier
            .fillMaxSize()
            .background(ShelfTheme.colors.background),
    ) {
        val page = model.page
        // All three tabs stay in memory, so each keeps its place while I am on another.
        HorizontalPager(
            state = pager,
            beyondViewportPageCount = Tab.entries.size - 1,
            key = { Tab.entries[it] },
            userScrollEnabled = !writing,
            modifier = Modifier.behind(page != null || scan.isOpen || settings.isOpen),
        ) { place ->
            when (Tab.entries[place]) {
                Tab.Shelf -> ShelfPage(
                    onOpen = model::open,
                    onSettings = settings::open,
                    // A book hops once its page is gone, and a new one once its shelf has slid in.
                    landing = model.landing.takeIf { page == null } ?: add.added.takeIf { pager.settledPage == Tab.Shelf.ordinal },
                    onLanded = {
                        model.landed()
                        add.landed()
                    },
                )
                Tab.Add -> AddPage(
                    model = add,
                    onScan = {
                        focus.clearFocus()
                        scan.open()
                    },
                    onOpen = {
                        focus.clearFocus()
                        model.open(it)
                    },
                    onSave = {
                        focus.clearFocus()
                        add.save()
                    },
                    onCancel = {
                        add.cancel()
                        goTo(Tab.Shelf)
                    },
                )
                Tab.Search -> SearchPage(
                    model = search,
                    onOpen = {
                        focus.clearFocus()
                        model.open(it)
                    },
                    onAdd = {
                        add.start(it)
                        goTo(Tab.Add)
                    },
                )
            }
        }
        AnimatedVisibility(
            visible = !writing,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .behind(page != null || scan.isOpen || settings.isOpen),
        ) {
            TabPill(
                // Follows the finger during a swipe, not only the final page.
                position = { pager.currentPage + pager.currentPageOffsetFraction },
                selected = Tab.entries[pager.targetPage],
                onSelect = goTo,
            )
        }
        // The book's page lies on top of this one, and back closes that first.
        BackHandler(enabled = scan.isOpen && page == null && !WindowInsets.isImeVisible, onBack = scan::close)
        AnimatedVisibility(scan.isOpen, enter = fadeIn(tween(180)), exit = fadeOut(tween(160)), modifier = Modifier.behind(page != null)) {
            ScanPage(
                model = scan,
                active = page == null,
                onDone = {
                    scan.close()
                    goTo(Tab.Shelf)
                },
                onOpen = model::open,
                onEdit = { isbn, edition ->
                    add.start(edition?.toNewBook() ?: NewBook(owned = true, isbn = isbn))
                    scan.close()
                    goTo(Tab.Add)
                },
            )
        }
        BackHandler(enabled = settings.isOpen, onBack = settings::close)
        AnimatedVisibility(settings.isOpen, enter = fadeIn(tween(180)), exit = fadeOut(tween(160)), modifier = Modifier.behind(page != null)) {
            SettingsPage(settings)
        }
        OpenPage(model)
        NoticeBar(
            notices,
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                )
                .padding(start = 16.dp, end = 16.dp, bottom = 98.dp),
        )
    }
}

/** TalkBack must not read the tabs while a page covers them. */
private fun Modifier.behind(covered: Boolean) = if (covered) clearAndSetSemantics {} else this

/** The book page, over the tabs. It follows the back gesture, unless it first has to ask about my changes. */
@Composable
private fun OpenPage(model: BookViewModel) {
    val page = model.page
    val pulled = remember { Animatable(0f) }
    LaunchedEffect(page?.book?.id) { if (page != null) pulled.snapTo(0f) }
    PredictiveBackHandler(enabled = page != null) { gesture ->
        try {
            gesture.collect { if (model.page?.changed == false) pulled.snapTo(it.progress) }
            model.leave()
        } catch (e: CancellationException) {
            withContext(NonCancellable) { pulled.animateTo(0f) }
            throw e
        }
    }
    AnimatedContent(
        targetState = page,
        contentKey = { it?.book?.id },
        transitionSpec = {
            if (targetState == null) {
                EnterTransition.None togetherWith fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 16 }
            } else {
                fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 16 } togetherWith ExitTransition.KeepUntilTransitionsFinished
            }
        },
        label = "page",
    ) { shown ->
        if (shown != null) {
            val actions = remember(model) { model.actions() }
            Box(
                Modifier.graphicsLayer {
                    val scale = 1f - 0.08f * pulled.value
                    scaleX = scale
                    scaleY = scale
                    clip = pulled.value > 0f
                    shape = RoundedCornerShape(28.dp)
                },
            ) {
                BookPageView(shown, actions)
            }
        }
    }
}
