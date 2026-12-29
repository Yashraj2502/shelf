package app.shelf.books.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shelf.books.R
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Tab(@StringRes val label: Int) {
    Shelf(R.string.tab_shelf),
    Add(R.string.tab_add),
    Search(R.string.tab_search),
}

/** What the pill and the shelf keep clear of. Not the keyboard: that belongs to a field on another tab. */
val barsBelow: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/**
 * The floating pill that switches tabs.
 *
 * [position] is where the dark marker stands, counted in tabs: 0 is Shelf, 0.5 is halfway to Add.
 */
@Composable
fun TabPill(
    position: () -> Float,
    selected: Tab,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ShelfTheme.colors
    // Large text gets a wider pill, as far as the screen allows. After that the labels shrink to fit.
    val width = 312.dp * LocalDensity.current.fontScale.coerceIn(1f, 2f)
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to colors.background.copy(alpha = 0f), 0.78f to colors.background))
            .windowInsetsPadding(
                // The keyboard covers the pill. Above it, the pill would lie on what I am typing.
                barsBelow.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            )
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .widthIn(max = width)
                .fillMaxWidth()
                .height(66.dp)
                .dropShadow(
                    CircleShape,
                    Shadow(radius = 22.dp, color = Color(0x2114141E), offset = DpOffset(0.dp, 6.dp)),
                )
                .background(colors.pill, CircleShape)
                .border(1.dp, colors.line, CircleShape)
                .padding(6.dp),
        ) {
            Box(
                Modifier
                    .layout { measurable, constraints ->
                        val third = constraints.maxWidth / Tab.entries.size
                        val marker = measurable.measure(constraints.copy(minWidth = third, maxWidth = third))
                        layout(constraints.maxWidth, marker.height) {
                            marker.placeRelative((third * position()).roundToInt(), 0)
                        }
                    }
                    .fillMaxHeight()
                    .background(colors.ink, CircleShape),
            )
            Row(Modifier.selectableGroup()) {
                Tab.entries.forEach { tab ->
                    TabLabel(
                        tab = tab,
                        color = { lerp(colors.pill, colors.ink, abs(position() - tab.ordinal).coerceIn(0f, 1f)) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .selectable(selected = tab == selected, role = Role.Tab) { onSelect(tab) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TabLabel(tab: Tab, color: () -> Color, modifier: Modifier) {
    Row(
        modifier.padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tab == Tab.Add) {
            val plus = rememberVectorPainter(ImageVector.vectorResource(R.drawable.ic_plus))
            Box(
                Modifier
                    .width(15.dp)
                    .height(15.dp)
                    .drawBehind { with(plus) { draw(size, colorFilter = ColorFilter.tint(color())) } },
            )
        }
        BasicText(
            text = stringResource(tab.label),
            style = ShelfType.Pill.copy(textAlign = TextAlign.Center),
            color = color,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = minOf(smallestText().value, ShelfType.Pill.fontSize.value).sp, maxFontSize = ShelfType.Pill.fontSize),
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}
