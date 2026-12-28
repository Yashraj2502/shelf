package app.shelf.books.domain

import kotlin.math.PI
import kotlin.math.sin

/** One book standing in a row. All sizes are in dp. */
data class Spine(val book: Book, val width: Float, val height: Float)

/** How a row of single books stands on its shelf. All sizes are in dp. */
data class SpineRow(
    val spines: List<Spine>,
    /** The book turned to show its cover, at the end of the row. */
    val faceOut: Book? = null,
    /** The reason for the face-out book, when there is room beside it. */
    val note: String? = null,
    /** How far the last spine leans on its neighbour, in degrees. */
    val lean: Float = 0f,
    /** The row is wider than the screen. */
    val scrolls: Boolean = false,
) {
    /** The space the leaning book needs at its foot, so that its top touches the neighbour. */
    val leanSpace: Float
        get() = if (lean == 0f) 0f else spines.last().height * sin(lean * PI / 180).toFloat()

    companion object {
        const val GAP = 2f
        const val FACE_WIDTH = 118f
        const val FACE_HEIGHT = 174f
        const val FACE_GAP = 8f
        private const val FREE_FOR_FACE = 78f
        private const val FREE_FOR_NOTE = 96f
        private const val FREE_FOR_LEAN = 14f
        private const val MAX_STRETCH = 1.4f

        /** Beside a face-out book, spines widen less, so the row keeps room for the reason. */
        private const val MAX_STRETCH_BESIDE_FACE = 1.12f
        private const val MAX_LEAN = 8f

        /** Lays out [books], already sorted, on a shelf that is [available] dp wide. */
        fun layOut(books: List<Book>, available: Float): SpineRow {
            if (books.isEmpty()) return SpineRow(emptyList())
            val total = widthOf(books)
            if (total > available) return SpineRow(books.map { it.spine(stretch = 1f) }, scrolls = true)

            val best = books.maxWith(compareBy({ it.why.isNotBlank() }, { it.isOwned }, { it.rating }))
            val others = books - best
            val faceSpace = FACE_WIDTH + if (others.isEmpty()) 0f else FACE_GAP
            val face = best.takeIf { available - total >= FREE_FOR_FACE && widthOf(others) + faceSpace <= available }

            val standing = if (face == null) books else others
            val room = if (face == null) available else available - faceSpace
            val gaps = GAP * (standing.size - 1).coerceAtLeast(0)
            val stretch = if (standing.isEmpty()) {
                1f
            } else {
                ((room - gaps) / (widthOf(standing) - gaps))
                    .coerceIn(1f, if (face == null) MAX_STRETCH else MAX_STRETCH_BESIDE_FACE)
            }
            val spines = standing.map { it.spine(stretch) }
            val free = room - gaps - spines.sumOf { it.width.toDouble() }.toFloat()

            val note = face?.why?.takeIf { it.isNotBlank() && free >= FREE_FOR_NOTE }
            val leans = note == null && spines.size > 1 && spines.last().book.isOwned && free > FREE_FOR_LEAN
            return SpineRow(
                spines = spines,
                faceOut = face,
                note = note,
                lean = if (leans) minOf(MAX_LEAN, free / 3.6f) else 0f,
            )
        }

        private fun widthOf(books: List<Book>) =
            books.sumOf { it.naturalWidth.toDouble() }.toFloat() + GAP * (books.size - 1).coerceAtLeast(0)

        private fun Book.spine(stretch: Float) = Spine(this, naturalWidth * stretch, spineHeight)
    }
}

/** 39 to 50 dp: from the page count if known, otherwise from the id, so it never changes. */
val Book.naturalWidth: Float
    get() = pageCount?.let { 39f + 11f * ((it - 100) / 700f).coerceIn(0f, 1f) } ?: (39 + id * 7 % 12).toFloat()

/** 150 to 190 dp. Long titles get taller books. */
val Book.spineHeight: Float
    get() = maxOf(150f + id * 11 % 36, 30f + title.length * 7.4f).coerceAtMost(190f)

/** What stands at the foot of a spine. */
val Book.authorSurname: String
    get() = author.trim().split(Regex("""\s+""")).last()
