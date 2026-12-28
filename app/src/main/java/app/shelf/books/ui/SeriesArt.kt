package app.shelf.books.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.shelf.books.R
import app.shelf.books.domain.Book
import app.shelf.books.domain.SeriesRow
import app.shelf.books.domain.SeriesShelf
import app.shelf.books.domain.VolumeRun
import app.shelf.books.domain.Volumes
import app.shelf.books.domain.languageCode
import app.shelf.books.ui.theme.BookTone
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType

/** How far I am with a series, such as "3 of 22", or "EN 8 of 14, JA 3 of 14". */
@Composable
fun SeriesShelf.progress(between: String = ", "): String {
    val parts = languages.map { book ->
        val count = if (book.volumesOut == 0) {
            stringResource(R.string.series_none_yet)
        } else {
            stringResource(R.string.series_count, book.ownedVolumes.size, book.volumesOut)
        }
        if (languages.size > 1 && book.language.isNotEmpty()) "${languageCode(book.language)} $count" else count
    }
    return parts.joinToString(between)
}

/** What TalkBack reads, such as "Lantern Street, English, 8 of 14 volumes, missing 6". */
@Composable
fun Book.spokenSeries(): String {
    val owned = ownedVolumes
    val gaps = Volumes.gaps(owned)
    return listOfNotNull(
        title,
        language.ifEmpty { null },
        if (volumesOut == 0) {
            stringResource(R.string.series_none_yet)
        } else {
            stringResource(R.string.series_spoken_count, owned.size, volumesOut)
        },
        if (gaps.isEmpty()) null else stringResource(R.string.series_missing, Volumes.format(gaps)),
    ).joinToString(", ")
}

/** The volumes of one language: one picture across all of them, with a hole where a volume is missing. */
@Composable
fun VolumesArt(run: VolumeRun, row: SeriesRow, modifier: Modifier = Modifier) {
    val book = run.book
    val tone = book.tone()
    val dashes = ShelfTheme.colors.dashes
    val quiet = ShelfTheme.colors.secondary
    val spoken = book.spokenSeries()
    val label = if (run.hasLabel) book.language.ifEmpty { stringResource(R.string.shelf_other) } else null
    val texts = rememberTextMeasurer(cacheSize = 0)
    val owned = remember(book) { book.ownedVolumes.toSet() }
    Spacer(
        modifier
            .size(row.widthOf(run).dp, SeriesRow.HEIGHT.dp)
            .clearAndSetSemantics { contentDescription = spoken }
            .drawWithCache {
                val width = row.volumeWidth.dp.toPx()
                val step = width + SeriesRow.VOLUME_GAP.dp.toPx()
                val start = if (label == null) 0f else SeriesRow.LABEL_WIDTH.dp.toPx()
                val volume = Size(width, size.height)
                val spine = volumeShape(volume, 2.dp.toPx())
                val picture = RunPicture(run.shown, volume)
                val outline = DashedOutline(volume, corner = 2.dp.toPx(), openFoot = true, density = this)
                val numbers = (1..run.shown).map { texts.fitting("$it", ShelfType.VolumeNumber, width - 2.dp.toPx()) }
                // Very large text would run into the volumes.
                val labelStyle = ShelfType.LanguageLabel.let {
                    val scale = (20.dp.toPx() / it.lineHeight.toPx()).coerceAtMost(1f)
                    it.copy(fontSize = it.fontSize * scale, lineHeight = it.lineHeight * scale)
                }
                val name = label?.let {
                    texts.measure(
                        text = it,
                        style = labelStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = (size.height - 12.dp.toPx()).toInt()),
                    )
                }
                val foot = 6.dp.toPx()
                onDrawBehind {
                    name?.let { drawUpwards(it, quiet, foot) }
                    for (i in 0..<run.shown) {
                        val isOwned = i + 1 in owned
                        translate(left = start + i * step) {
                            if (isOwned) {
                                clipPath(spine) { picture.draw(this, i, tone) }
                            } else {
                                outline.draw(this, dashes)
                            }
                            val number = numbers[i]
                            drawText(
                                number,
                                color = if (isOwned) Color.White else quiet,
                                topLeft = Offset((width - number.size.width) / 2, size.height - foot - number.size.height),
                            )
                        }
                    }
                }
            },
    )
}

/** Such as "8 of 14, missing 6". */
@Composable
fun Book.volumesText(): String {
    val gaps = Volumes.gaps(ownedVolumes)
    return listOfNotNull(
        if (volumesOut == 0) {
            stringResource(R.string.series_none_yet)
        } else {
            stringResource(R.string.series_count, ownedVolumes.size, volumesOut)
        },
        if (gaps.isEmpty()) null else stringResource(R.string.series_missing, Volumes.format(gaps)),
    ).joinToString(", ")
}

/** More volumes than this are too thin for a number. */
private const val NUMBERED_VOLUMES = 16

/** Every volume that is out, across the whole width, with the shelf below. The text beside it says the same. */
@Composable
fun FullRun(book: Book, modifier: Modifier = Modifier) {
    val tone = book.tone()
    val empty = ShelfTheme.colors.field
    val quiet = ShelfTheme.colors.secondary
    val plank = ShelfTheme.colors.shelfLine
    val texts = rememberTextMeasurer(cacheSize = 0)
    val count = book.volumesOut
    val owned = remember(book) { book.ownedVolumes.toSet() }
    Spacer(
        modifier
            .fillMaxWidth()
            .height(161.dp)
            .drawWithCache {
                val step = size.width / count
                val gap = minOf(SeriesRow.VOLUME_GAP.dp.toPx(), step * 0.3f)
                val volume = Size(step - gap, 158.dp.toPx())
                val spine = volumeShape(volume, 2.dp.toPx())
                val picture = RunPicture(count, volume)
                val foot = 6.dp.toPx()
                val numbers = if (count > NUMBERED_VOLUMES) {
                    emptyList()
                } else {
                    (1..count).map { texts.fitting("$it", ShelfType.VolumeNumber, volume.width - 2.dp.toPx()) }
                }
                onDrawBehind {
                    for (i in 0..<count) {
                        val isOwned = i + 1 in owned
                        translate(left = i * step) {
                            clipPath(spine) { if (isOwned) picture.draw(this, i, tone) else drawRect(empty, size = volume) }
                            numbers.getOrNull(i)?.let {
                                drawText(
                                    it,
                                    color = if (isOwned) Color.White else quiet,
                                    topLeft = Offset((volume.width - it.size.width) / 2, volume.height - foot - it.size.height),
                                )
                            }
                        }
                    }
                    drawRoundRect(
                        plank,
                        topLeft = Offset(0f, volume.height),
                        size = Size(size.width, 3.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                }
            },
    )
}

private fun volumeShape(size: Size, corner: Float) = Path().apply {
    val round = CornerRadius(corner)
    addRoundRect(RoundRect(0f, 0f, size.width, size.height, topLeftCornerRadius = round, topRightCornerRadius = round))
}

/** One line of text, made smaller if it is wider than [width]. */
private fun TextMeasurer.fitting(text: String, style: TextStyle, width: Float): TextLayoutResult {
    val natural = measure(text, style, maxLines = 1, softWrap = false)
    if (natural.size.width <= width) return natural
    return measure(text, style.copy(fontSize = style.fontSize * (width / natural.size.width)), maxLines = 1, softWrap = false)
}

/** Writes [text] from the foot upwards, in the space in front of the volumes. */
private fun DrawScope.drawUpwards(text: TextLayoutResult, color: Color, foot: Float) {
    translate(left = 0f, top = size.height - foot) {
        rotate(-90f, pivot = Offset.Zero) { drawText(text, color) }
    }
}

/** The sun and waves across a whole run, in units of 20 by 170 for each volume, as in the prototype. */
private class RunPicture(volumes: Int, private val volume: Size) {
    private val width = volumes * 20f
    private val back = wave(width + 80, base = 96f, rise = 26f, length = 92f, phase = 0)
    private val front = wave(width + 80, base = 134f, rise = 13f, length = 58f, phase = 1)
    private val sunX = minOf(width * 0.62f, width - 24f)

    // Undoes the stretching, so that the sun stays round.
    private val sunRadius = 27f * (volume.height / 170f) * 20f / volume.width

    /** Draws the piece of the picture that belongs to the volume at [index]. */
    fun draw(scope: DrawScope, index: Int, tone: BookTone) = scope.withTransform({
        scale(volume.width / 20f, volume.height / 170f, pivot = Offset.Zero)
        translate(left = -index * 20f)
    }) {
        drawRect(tone.background, topLeft = Offset(index * 20f, 0f), size = Size(20f, 170f))
        drawOval(tone.sun, topLeft = Offset(sunX - sunRadius, 17f), size = Size(sunRadius * 2, 54f))
        drawPath(back, tone.wave)
        drawPath(front, tone.deepWave)
    }
}
