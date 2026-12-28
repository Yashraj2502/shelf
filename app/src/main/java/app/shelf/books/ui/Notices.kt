package app.shelf.books.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.shelf.books.R
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType
import kotlinx.coroutines.delay

/** A short message at the foot of the screen. [undo] is null when there is nothing to undo. */
class Notice(@StringRes val text: Int, val details: List<Any> = emptyList(), val undo: (() -> Unit)? = null)

/** Holds the one message on screen. It outlives the page that sent it. */
class Notices {
    var current by mutableStateOf<Notice?>(null)
        private set

    fun show(@StringRes text: Int, vararg details: Any, undo: (() -> Unit)? = null) {
        current = Notice(text, details.toList(), undo)
    }

    fun clear() {
        current = null
    }
}

private const val SHOWN_FOR = 6_000L

@Composable
fun NoticeBar(notices: Notices, modifier: Modifier = Modifier) {
    val accessibility = LocalAccessibilityManager.current
    val current = notices.current
    LaunchedEffect(current) {
        if (current == null) return@LaunchedEffect
        // Android lets me ask for more time to read and to reach a button.
        val time = accessibility?.calculateRecommendedTimeoutMillis(
            originalTimeoutMillis = SHOWN_FOR,
            containsText = true,
            containsControls = current.undo != null,
        ) ?: SHOWN_FOR
        delay(time)
        notices.clear()
    }
    AnimatedContent(
        targetState = current,
        transitionSpec = { fadeIn() + slideInVertically { it / 3 } togetherWith fadeOut() },
        contentAlignment = Alignment.BottomCenter,
        label = "notice",
        modifier = modifier,
    ) { notice ->
        if (notice != null) {
            Row(
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ShelfTheme.colors.ink)
                    .heightIn(min = 52.dp)
                    .padding(start = 18.dp, end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(notice.text, *notice.details.toTypedArray()),
                    style = ShelfType.Notice,
                    color = ShelfTheme.colors.background,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                notice.undo?.let { undo ->
                    Box(
                        Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button) {
                                notices.clear()
                                undo()
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.undo),
                            style = ShelfType.StrongButton,
                            color = ShelfTheme.colors.background,
                            textDecoration = TextDecoration.Underline,
                        )
                    }
                }
            }
        }
    }
}
