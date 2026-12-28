package app.shelf.books.ui

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import app.shelf.books.ui.search.SEARCH_RESULTS

/** All tabs stay in memory, so most books are there twice: on the shelf and under Search. */
val inResults: SemanticsMatcher = hasAnyAncestor(hasTestTag(SEARCH_RESULTS))

/** A book by what TalkBack reads, on the shelf and not under Search. */
fun onShelf(spoken: String, substring: Boolean = false): SemanticsMatcher =
    hasContentDescription(spoken, substring = substring) and !inResults
