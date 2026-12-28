package app.shelf.books.ui.book

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.shelf.books.domain.BookDraft
import app.shelf.books.domain.Found
import app.shelf.books.domain.ShelfName

/** The fields of an open page, as they stand on the screen. */
@Stable
class BookForm(draft: BookDraft) {
    private val bookId = draft.bookId
    val title = TextFieldState(draft.title)
    val author = TextFieldState(draft.author)
    val category = TextFieldState(draft.category)
    val subCategory = TextFieldState(draft.subCategory)
    val language = TextFieldState(draft.language)
    val why = TextFieldState(draft.why)
    val opinion = TextFieldState(draft.opinion)
    val link = TextFieldState(draft.link)
    var rating by mutableIntStateOf(draft.rating)
    var volumesOut by mutableIntStateOf(draft.volumesOut)
    var ownedVolumes by mutableStateOf(draft.ownedVolumes)

    var pageCount by mutableStateOf(draft.pageCount)
    var looks by mutableStateOf(draft.looks)

    fun draft() = BookDraft(
        bookId = bookId,
        title = title.text.toString(),
        author = author.text.toString(),
        category = category.text.toString(),
        subCategory = subCategory.text.toString(),
        language = language.text.toString(),
        why = why.text.toString(),
        opinion = opinion.text.toString(),
        rating = rating,
        link = link.text.toString(),
        volumesOut = volumesOut,
        ownedVolumes = ownedVolumes,
        pageCount = pageCount,
        looks = looks,
    )

    fun show(draft: BookDraft) {
        title.show(draft.title)
        author.show(draft.author)
        category.show(draft.category)
        subCategory.show(draft.subCategory)
        language.show(draft.language)
        why.show(draft.why)
        opinion.show(draft.opinion)
        link.show(draft.link)
        rating = draft.rating
        volumesOut = draft.volumesOut
        ownedVolumes = draft.ownedVolumes
        pageCount = draft.pageCount
        looks = draft.looks
    }

    /** Never changes something that is already there. */
    fun fillGaps(from: Found, shelf: ShelfName?) {
        if (author.text.isBlank()) author.show(from.author)
        if (category.text.isBlank() && shelf != null) {
            category.show(shelf.category)
            if (subCategory.text.isBlank()) subCategory.show(shelf.subCategory)
        }
        if (pageCount == null) pageCount = from.pageCount
    }

    /** Tapping the same star again takes the rating away. */
    fun rate(stars: Int) {
        rating = if (rating == stars) 0 else stars
    }

    fun toggleVolume(number: Int) {
        ownedVolumes = if (number in ownedVolumes) ownedVolumes - number else ownedVolumes + number
    }

    fun addVolume() {
        volumesOut = (volumesOut + 1).coerceAtMost(MAX_VOLUMES)
    }

    /** The last volume, if I do not have it. Only that one can be taken away again. */
    val removableVolume: Int? get() = volumesOut.takeIf { it > 0 && it !in ownedVolumes }

    fun removeLastVolume() {
        if (removableVolume != null) volumesOut -= 1
    }

    /** Leaves the cursor alone when the text is already right. */
    private fun TextFieldState.show(text: String) {
        if (this.text.toString() != text) setTextAndPlaceCursorAtEnd(text)
    }

    private companion object {
        /** Volumes are read as up to three digits. */
        const val MAX_VOLUMES = 999
    }
}
