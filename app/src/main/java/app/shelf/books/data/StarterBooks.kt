package app.shelf.books.data

data class StarterBook(val title: String, val author: String, val category: String, val subCategory: String = "")

/** The 26 books from docs/SPEC.md that are on the shelf after a fresh install, all to buy. */
val starterBooks = listOf(
    StarterBook("The Gallic War", "Julius Caesar", "History"),
    StarterBook("The Histories", "Herodotus", "History"),
    StarterBook("Emma", "Jane Austen", "Novels", "Classics"),
    StarterBook("Great Expectations", "Charles Dickens", "Novels", "Classics"),
    StarterBook("Middlemarch", "George Eliot", "Novels", "Classics"),
    StarterBook("Moby-Dick", "Herman Melville", "Novels", "Classics"),
    StarterBook("Notes from Underground", "Fyodor Dostoevsky", "Novels", "Classics"),
    StarterBook("Dracula", "Bram Stoker", "Novels", "Gothic"),
    StarterBook("Frankenstein", "Mary Shelley", "Novels", "Gothic"),
    StarterBook("Jane Eyre", "Charlotte Brontë", "Novels", "Gothic"),
    StarterBook("Wuthering Heights", "Emily Brontë", "Novels", "Gothic"),
    StarterBook("Dubliners", "James Joyce", "Novels", "Modernist"),
    StarterBook("The Trial", "Franz Kafka", "Novels", "Modernist"),
    StarterBook("The Time Machine", "H. G. Wells", "Novels", "Science fiction"),
    StarterBook("Beyond Good and Evil", "Friedrich Nietzsche", "Philosophy"),
    StarterBook("Ethics", "Baruch Spinoza", "Philosophy"),
    StarterBook("Meditations", "Marcus Aurelius", "Philosophy"),
    StarterBook("The Republic", "Plato", "Philosophy"),
    StarterBook("Tao Te Ching", "Laozi", "Philosophy"),
    StarterBook("Walden", "Henry David Thoreau", "Philosophy"),
    StarterBook("Micrographia", "Robert Hooke", "Science"),
    StarterBook("On the Origin of Species", "Charles Darwin", "Science"),
    StarterBook("Opticks", "Isaac Newton", "Science"),
    StarterBook("Relativity", "Albert Einstein", "Science"),
    StarterBook("The Art of War", "Sun Tzu", "Strategy"),
    StarterBook("The Prince", "Niccolò Machiavelli", "Strategy"),
)
