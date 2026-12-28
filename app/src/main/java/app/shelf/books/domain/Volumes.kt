package app.shelf.books.domain

object Volumes {
    private val part = Regex("""([0-9]{1,3})(?:-([0-9]{1,3}))?""")
    private val dash = Regex("""\s*[-–]\s*""")
    private val separator = Regex("""[,\s]+""")

    /**
     * Reads what I typed, such as "1-5, 7". Empty means none yet.
     * Returns null when it is not a list of volumes.
     */
    fun parse(text: String): List<Int>? {
        val parts = text.trim().replace(dash, "-").split(separator).filter { it.isNotEmpty() }
        val numbers = sortedSetOf<Int>()
        for (piece in parts) {
            val (first, last) = part.matchEntire(piece)?.destructured ?: return null
            val from = first.toInt()
            val to = if (last.isEmpty()) from else last.toInt()
            if (from < 1 || to < from) return null
            numbers.addAll(from..to)
        }
        return numbers.toList()
    }

    /** Writes numbers the short way: 1, 2, 3, 5 becomes "1–3, 5". */
    fun format(numbers: Collection<Int>): String {
        val runs = mutableListOf<IntRange>()
        for (number in numbers.toSortedSet()) {
            val run = runs.lastOrNull()
            if (run != null && run.last == number - 1) {
                runs[runs.lastIndex] = run.first..number
            } else {
                runs += number..number
            }
        }
        return runs.joinToString(", ") { if (it.first == it.last) "${it.first}" else "${it.first}–${it.last}" }
    }

    /** The volumes I skipped: missing ones below the highest I own. */
    fun gaps(owned: Collection<Int>): List<Int> {
        val have = owned.toSet()
        return (1..<(have.maxOrNull() ?: 1)).filter { it !in have }
    }

    /** The first volume I do not have, or null when I have everything that is out. */
    fun next(owned: Collection<Int>, out: Int): Int? {
        val have = owned.toSet()
        return (1..out).firstOrNull { it !in have }
    }
}
