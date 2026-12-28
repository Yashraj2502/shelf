package app.shelf.books.domain

/** The volumes of a series in one language, side by side. */
data class VolumeRun(
    val book: Book,
    /** Volumes 1 to this number are shown, whether I have them or not. */
    val shown: Int,
    /** Leaves room for the name of the language in front of the volumes. */
    val hasLabel: Boolean,
)

/** How a series stands on its shelf. All sizes are in dp. */
data class SeriesRow(
    val runs: List<VolumeRun>,
    val volumeWidth: Float,
    /** The reason, when there is room beside the volumes. */
    val note: String?,
    /** The row is wider than the screen. */
    val scrolls: Boolean,
) {
    fun widthOf(run: VolumeRun): Float = widthOf(run, volumeWidth)

    companion object {
        const val HEIGHT = 144f
        const val VOLUME_GAP = 1f
        const val LABEL_WIDTH = 25f
        const val LANGUAGE_GAP = 6f
        private const val MIN_WIDTH = 20f
        private const val MAX_WIDTH = 30f

        /** Three digits do not fit on the thinnest spine. */
        private const val MIN_WIDTH_FROM_100 = 26f
        private const val FREE_FOR_NOTE = 96f

        /** Lays out [series] on a shelf that is [available] dp wide. */
        fun layOut(series: SeriesShelf, available: Float): SeriesRow {
            val several = series.languages.size > 1
            val runs = series.languages.map { VolumeRun(it, it.shownVolumes, hasLabel = several) }
            val volumes = runs.sumOf { it.shown }
            val between = LANGUAGE_GAP * (runs.size - 1) + if (several) LABEL_WIDTH * runs.size else 0f
            val narrowest = if (runs.any { it.shown >= 100 }) MIN_WIDTH_FROM_100 else MIN_WIDTH
            val width = ((available - between) / volumes - VOLUME_GAP).coerceIn(narrowest, MAX_WIDTH)
            val used = runs.sumOf { widthOf(it, width).toDouble() }.toFloat() + LANGUAGE_GAP * (runs.size - 1)
            return SeriesRow(
                runs = runs,
                volumeWidth = width,
                note = series.why.takeIf { it.isNotBlank() && available - used >= FREE_FOR_NOTE },
                scrolls = used > available,
            )
        }

        private fun widthOf(run: VolumeRun, volumeWidth: Float) =
            (if (run.hasLabel) LABEL_WIDTH else 0f) + run.shown * (volumeWidth + VOLUME_GAP) - VOLUME_GAP
    }
}

/** Volumes up to the highest I own, plus the next one if it is out. Always at least one. */
val Book.shownVolumes: Int
    get() {
        val highest = ownedVolumes.lastOrNull() ?: 0
        return if (volumesOut > highest) highest + 1 else highest.coerceAtLeast(1)
    }

/** How much of a closed shelf's strip a book takes up. */
val Book.stripWidth: Float
    get() = if (isSeries) shownVolumes * 21f else naturalWidth
