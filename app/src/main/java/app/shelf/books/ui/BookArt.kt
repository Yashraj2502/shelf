package app.shelf.books.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shelf.books.R
import app.shelf.books.domain.Book
import app.shelf.books.domain.Spine
import app.shelf.books.domain.authorSurname
import app.shelf.books.domain.faded
import app.shelf.books.ui.theme.BookTone
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType
import app.shelf.books.ui.theme.bookTones
import coil3.compose.AsyncImage
import java.io.File

/** The colours of a book: its own if it has them, otherwise some that always stay the same for its id. */
@Composable
@ReadOnlyComposable
fun Book.tone(): BookTone {
    val tones = bookTones(ShelfTheme.colors.isDark)
    val tone = tones[Math.floorMod(id * 5 + 2, tones.size)]
    val color = spineColor ?: return tone
    val background = Color(color)
    // The drawn waves of a series are in shades of its cover. White numbers stand on the darkest one.
    return BookTone(
        background = background,
        text = Color(spineTextColor ?: return tone),
        wave = lerp(background, Color.Black, 0.3f),
        sun = lerp(background, Color.White, 0.6f),
        deepWave = lerp(background, Color.Black, 0.65f),
    )
}

/** The same colours for something I do not have yet: pale, with the text of the page. */
@Composable
@ReadOnlyComposable
fun BookTone.faded(): BookTone {
    val colors = ShelfTheme.colors
    fun pale(color: Color) = Color(faded(color.toArgb(), colors.background.toArgb()))
    return BookTone(background = pale(background), text = colors.ink, wave = pale(wave), sun = pale(sun), deepWave = pale(deepWave))
}

/** How a book looks on the shelf: in full colour once I have it, and faded until then. */
@Composable
@ReadOnlyComposable
fun Book.look(): BookTone = if (isOwned) tone() else tone().faded()

/** A real cover in pale grey tones. */
private val fadedCover = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.25f) })
private const val FADED_COVER = 0.32f

/** What TalkBack reads for a book, such as "Emma, Jane Austen, owned". */
@Composable
fun Book.spoken(): String {
    val state = stringResource(
        when {
            isOwned -> R.string.book_owned
            isGift -> R.string.book_gift
            else -> R.string.book_to_buy
        },
    )
    return listOf(title, author, state).filter { it.isNotEmpty() }.joinToString(", ")
}

/** The dashed edge of a book I still have to buy, so that colour is not the only sign. The foot is open where it stands on a shelf. */
class DashedOutline(size: Size, corner: Float, openFoot: Boolean, density: Density) {
    private val stroke = with(density) {
        Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx())))
    }
    private val path = Path().apply {
        val half = stroke.width / 2
        val right = size.width - half
        if (openFoot) {
            moveTo(half, size.height)
            lineTo(half, half + corner)
            quadraticTo(half, half, half + corner, half)
            lineTo(right - corner, half)
            quadraticTo(right, half, right, half + corner)
            lineTo(right, size.height)
        } else {
            addRoundRect(RoundRect(Rect(half, half, right, size.height - half), CornerRadius(corner)))
        }
    }

    fun draw(scope: DrawScope, color: Color) = scope.drawPath(path, color, style = stroke)
}

fun Modifier.dashedOutline(color: Color, corner: Dp, openFoot: Boolean) = drawWithCache {
    val outline = DashedOutline(size, corner.toPx(), openFoot, density = this)
    onDrawWithContent {
        drawContent()
        outline.draw(this, color)
    }
}

@Composable
private fun Modifier.bookSurface(book: Book, corner: Dp, onShelf: Boolean): Modifier {
    val foot = if (onShelf) 0.dp else corner
    val shape = RoundedCornerShape(topStart = corner, topEnd = corner, bottomStart = foot, bottomEnd = foot)
    val edge = if (book.isOwned) this else dashedOutline(ShelfTheme.colors.dashes, corner, openFoot = onShelf)
    return edge.clip(shape).background(book.look().background)
}

@Composable
fun BookSpine(spine: Spine, modifier: Modifier = Modifier) {
    val book = spine.book
    val color = book.look().text
    val spoken = book.spoken()
    Layout(
        modifier = modifier
            .size(spine.width.dp, spine.height.dp)
            .clearAndSetSemantics { contentDescription = spoken }
            .bookSurface(book, corner = 3.dp, onShelf = true),
        content = {
            SpineText(book.title, if (book.title.length > 20) ShelfType.SpineLong else ShelfType.Spine, color)
            SpineText(book.authorSurname, ShelfType.SpineAuthor, color)
        },
    ) { (titleText, authorText), constraints ->
        // The text is measured lying down, then turned to run from the top to the foot.
        val top = 11.dp.roundToPx()
        val foot = 9.dp.roundToPx()
        val length = constraints.maxHeight - top - foot
        val title = titleText.measure(Constraints(maxWidth = length, maxHeight = constraints.maxWidth))
        val author = authorText.measure(Constraints(maxHeight = constraints.maxWidth))
        layout(constraints.maxWidth, constraints.maxHeight) {
            title.placeWithLayer((constraints.maxWidth + title.height) / 2, top) {
                rotationZ = 90f
                transformOrigin = TransformOrigin(0f, 0f)
            }
            if (title.width + author.width + 12.dp.roundToPx() <= length) {
                author.placeWithLayer(
                    (constraints.maxWidth + author.height) / 2,
                    constraints.maxHeight - foot - author.width,
                ) {
                    rotationZ = 90f
                    transformOrigin = TransformOrigin(0f, 0f)
                }
            }
        }
    }
}

/** One line that shrinks a little before it is cut off, so long titles and large text still fit. */
@Composable
private fun SpineText(text: String, style: TextStyle, color: Color) {
    BasicText(
        text = text,
        style = style,
        color = { color },
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = minOf(smallestText().value, style.fontSize.value).sp, maxFontSize = style.fontSize, stepSize = 1.sp),
    )
}

/** The front of a book. Without a real cover, it shows a drawn sun and waves. */
@Composable
fun BookCover(
    book: Book,
    titleStyle: TextStyle,
    authorStyle: TextStyle,
    modifier: Modifier = Modifier,
    /** What stands at the foot, and what TalkBack reads. A series shows its count on the shelf, and nothing on its page. */
    foot: String = book.author,
    spoken: String = book.spoken(),
    corner: Dp = 4.dp,
    onShelf: Boolean = false,
    padding: PaddingValues = PaddingValues(start = 9.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
    /** On the shelf a book to buy is faded. Its page shows the cover as it is, to know it in a shop. */
    evenToBuy: Boolean = false,
) {
    val picture = book.coverPath
    val isFaded = !book.isOwned && !evenToBuy
    var missing by remember(picture) { mutableStateOf(false) }
    if (picture != null && !missing) {
        val lowerCorner = if (onShelf) 0.dp else corner
        val colors = ShelfTheme.colors
        Box(
            modifier
                .clearAndSetSemantics { contentDescription = spoken }
                .then(if (isFaded) Modifier.dashedOutline(colors.dashes, corner, openFoot = onShelf) else Modifier)
                .clip(RoundedCornerShape(corner, corner, lowerCorner, lowerCorner))
                .background(if (isFaded) colors.background else book.tone().background),
        ) {
            AsyncImage(
                model = File(LocalContext.current.filesDir, picture),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = { missing = true },
                alpha = if (isFaded) FADED_COVER else 1f,
                colorFilter = if (isFaded) fadedCover else null,
                modifier = Modifier.fillMaxSize(),
            )
            // A cover says who wrote it, but not how many volumes I have.
            if (book.isSeries && foot.isNotEmpty()) {
                Text(
                    text = foot,
                    style = authorStyle,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                )
            }
        }
        return
    }
    val tone = book.look()
    Box(
        modifier
            .clearAndSetSemantics { contentDescription = spoken }
            .bookSurface(book, corner, onShelf)
            .drawBehindArt(book.id, tone),
    ) {
        Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.SpaceBetween) {
            BasicText(
                text = book.title,
                style = titleStyle,
                color = { tone.text },
                overflow = TextOverflow.Ellipsis,
                autoSize = WholeWords(titleStyle.fontSize, smallestText()),
                modifier = Modifier.weight(1f, fill = false),
            )
            // Large text reaches above the dark waves, so it brings their colour along.
            val onWave = book.isOwned && foot.isNotEmpty() && largeText()
            Text(
                text = foot,
                style = authorStyle,
                color = if (book.isOwned) Color.White else tone.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = if (onWave) Modifier.background(tone.deepWave, RoundedCornerShape(3.dp)).padding(horizontal = 3.dp) else Modifier,
            )
        }
    }
}

// The picture is drawn in units of 110 by 164 and stretched to the cover, as in the prototype.
private const val ART_WIDTH = 110f
private const val ART_HEIGHT = 164f

private fun Modifier.drawBehindArt(id: Long, tone: BookTone) = drawWithCache {
    val turn = Math.floorMod(id, 4)
    val even = Math.floorMod(id, 2)
    val back = wave(width = 200f, base = 104f, rise = 18f, length = 80f + turn * 14f, phase = even)
    val front = wave(width = 200f, base = 134f, rise = 9f, length = 60f, phase = even + 1)
    onDrawBehind {
        scale(size.width / ART_WIDTH, size.height / ART_HEIGHT, pivot = Offset.Zero) {
            drawOval(tone.sun, topLeft = Offset(50f, 58f), size = Size(48f, 48f))
            drawPath(back, tone.wave)
            drawPath(front, tone.deepWave)
        }
    }
}

/** A row of waves with everything below them filled. */
fun wave(width: Float, base: Float, rise: Float, length: Float, phase: Int) = Path().apply {
    moveTo(0f, 170f)
    lineTo(0f, base)
    var x = 0f
    var step = 0
    while (x <= width) {
        val height = if ((step + phase) % 2 == 1) rise else -rise
        quadraticTo(x + length / 4, base + height, x + length / 2, base)
        x += length / 2
        step++
    }
    lineTo(x, 170f)
    close()
}

/** One book in the strip of a closed shelf. */
@Composable
fun StripPiece(book: Book, modifier: Modifier = Modifier) {
    val dashes = ShelfTheme.colors.dashes
    val color = book.look().background
    val edge = if (book.isOwned) modifier else modifier.dashedOutline(dashes, corner = 0.dp, openFoot = true)
    Box(edge.drawBehind { drawRect(color) })
}
