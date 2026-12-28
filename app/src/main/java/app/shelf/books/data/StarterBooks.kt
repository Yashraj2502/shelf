package app.shelf.books.data

/** [coverId] is the number of a cover at Open Library, chosen by eye. */
data class StarterBook(
    val coverId: Long,
    val title: String,
    val author: String,
    val category: String,
    val subCategory: String = "",
)

/** The 26 books from docs/SPEC.md that are on the shelf after a fresh install, all to buy. */
val starterBooks = listOf(
    StarterBook(11423943, "The Gallic War", "Julius Caesar", "History"),
    StarterBook(8983194, "The Histories", "Herodotus", "History"),
    StarterBook(9278312, "Emma", "Jane Austen", "Novels", "Classics"),
    StarterBook(13322313, "Great Expectations", "Charles Dickens", "Novels", "Classics"),
    StarterBook(252882, "Middlemarch", "George Eliot", "Novels", "Classics"),
    StarterBook(10544254, "Moby-Dick", "Herman Melville", "Novels", "Classics"),
    StarterBook(10445973, "Notes from Underground", "Fyodor Dostoevsky", "Novels", "Classics"),
    StarterBook(12216503, "Dracula", "Bram Stoker", "Novels", "Gothic"),
    StarterBook(12356249, "Frankenstein", "Mary Shelley", "Novels", "Gothic"),
    StarterBook(8235363, "Jane Eyre", "Charlotte Brontë", "Novels", "Gothic"),
    StarterBook(12818862, "Wuthering Heights", "Emily Brontë", "Novels", "Gothic"),
    StarterBook(8216412, "Dubliners", "James Joyce", "Novels", "Modernist"),
    StarterBook(997423, "The Trial", "Franz Kafka", "Novels", "Modernist"),
    StarterBook(9009316, "The Time Machine", "H. G. Wells", "Novels", "Science fiction"),
    StarterBook(14444933, "Beyond Good and Evil", "Friedrich Nietzsche", "Philosophy"),
    StarterBook(8244655, "Ethics", "Baruch Spinoza", "Philosophy"),
    StarterBook(12032600, "Meditations", "Marcus Aurelius", "Philosophy"),
    StarterBook(12828820, "The Republic", "Plato", "Philosophy"),
    StarterBook(662232, "Tao Te Ching", "Laozi", "Philosophy"),
    StarterBook(11248037, "Walden", "Henry David Thoreau", "Philosophy"),
    StarterBook(1846870, "Micrographia", "Robert Hooke", "Science"),
    StarterBook(7153600, "On the Origin of Species", "Charles Darwin", "Science"),
    StarterBook(15388050, "Opticks", "Isaac Newton", "Science"),
    StarterBook(11007141, "Relativity", "Albert Einstein", "Science"),
    StarterBook(4849549, "The Art of War", "Sun Tzu", "Strategy"),
    StarterBook(13345917, "The Prince", "Niccolò Machiavelli", "Strategy"),
)
