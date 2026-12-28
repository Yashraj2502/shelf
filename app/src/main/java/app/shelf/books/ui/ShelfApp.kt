package app.shelf.books.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.shelf.books.R
import app.shelf.books.ui.book.BookPageView
import app.shelf.books.ui.book.BookViewModel
import app.shelf.books.ui.book.actions
import app.shelf.books.ui.shelf.ShelfPage
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ShelfApp(notices: Notices, model: BookViewModel = viewModel(factory = BookViewModel.Factory)) {
    val pager = rememberPagerState { Tab.entries.size }
    val scope = rememberCoroutineScope()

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
            modifier = Modifier.behind(page != null),
        ) { page ->
            when (Tab.entries[page]) {
                Tab.Shelf -> ShelfPage(onOpen = model::open, landing = model.landing, onLanded = model::landed)
                Tab.Add -> TabPage(stringResource(R.string.add_title))
                Tab.Search -> TabPage(stringResource(R.string.search_title))
            }
        }
        TabPill(
            // Follows the finger during a swipe, not only the final page.
            position = { pager.currentPage + pager.currentPageOffsetFraction },
            selected = Tab.entries[pager.targetPage],
            onSelect = { tab -> scope.launch { pager.animateScrollToPage(tab.ordinal) } },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .behind(page != null),
        )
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

@Composable
private fun TabPage(title: String) {
    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .padding(horizontal = 20.dp),
    ) {
        Text(
            text = title,
            style = ShelfType.Heading,
            color = ShelfTheme.colors.ink,
            modifier = Modifier
                .padding(top = 24.dp)
                .semantics { heading() },
        )
    }
}
