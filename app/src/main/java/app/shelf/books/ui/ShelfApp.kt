package app.shelf.books.ui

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.shelf.books.R
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType
import kotlinx.coroutines.launch

@Composable
fun ShelfApp() {
    val pager = rememberPagerState { Tab.entries.size }
    val scope = rememberCoroutineScope()

    Box(
        Modifier
            .fillMaxSize()
            .background(ShelfTheme.colors.background),
    ) {
        // All three tabs stay in memory, so each keeps its place while I am on another.
        HorizontalPager(
            state = pager,
            beyondViewportPageCount = Tab.entries.size - 1,
            key = { Tab.entries[it] },
        ) { page ->
            val title = when (Tab.entries[page]) {
                Tab.Shelf -> R.string.shelf_title
                Tab.Add -> R.string.add_title
                Tab.Search -> R.string.search_title
            }
            TabPage(stringResource(title))
        }
        TabPill(
            // Follows the finger during a swipe, not only the final page.
            position = { pager.currentPage + pager.currentPageOffsetFraction },
            selected = Tab.entries[pager.targetPage],
            onSelect = { tab -> scope.launch { pager.animateScrollToPage(tab.ordinal) } },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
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

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun ShelfAppPreview() {
    ShelfTheme(darkTheme = false) { ShelfApp() }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun ShelfAppDarkPreview() {
    ShelfTheme(darkTheme = true) { ShelfApp() }
}
