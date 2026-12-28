package app.shelf.books.ui.add

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.shelf.books.domain.Filled
import app.shelf.books.domain.Found
import app.shelf.books.domain.NewBook

/** The fields of the Add tab, as they stand on the screen. */
@Stable
class AddForm {
    val title = TextFieldState()
    val author = TextFieldState()
    val volumesOwned = TextFieldState()
    val volumesOut = TextFieldState()
    val why = TextFieldState()
    val link = TextFieldState()
    val category = TextFieldState()
    val subCategory = TextFieldState()
    val language = TextFieldState()
    var series by mutableStateOf<Boolean?>(null)
    var owned by mutableStateOf(false)
        private set
    var gift by mutableStateOf(false)
        private set
    var found by mutableStateOf<Found?>(null)
    var isbn by mutableStateOf<String?>(null)
        private set
    private var filled by mutableStateOf(Filled())

    val hasTitle: Boolean get() = title.text.isNotBlank()

    fun draft() = NewBook(
        title = title.text.toString(),
        author = author.text.toString(),
        series = series,
        owned = owned,
        gift = gift,
        volumesOwned = volumesOwned.text.toString(),
        volumesOut = volumesOut.text.toString(),
        why = why.text.toString(),
        link = link.text.toString(),
        category = category.text.toString(),
        subCategory = subCategory.text.toString(),
        language = language.text.toString(),
        filled = filled,
        found = found,
        isbn = isbn,
    )

    fun show(draft: NewBook) {
        title.show(draft.title)
        author.show(draft.author)
        series = draft.series
        owned = draft.owned
        gift = draft.gift
        volumesOwned.show(draft.volumesOwned)
        volumesOut.show(draft.volumesOut)
        why.show(draft.why)
        link.show(draft.link)
        category.show(draft.category)
        subCategory.show(draft.subCategory)
        language.show(draft.language)
        filled = draft.filled
        found = draft.found
        isbn = draft.isbn
    }

    /** A copy for someone else is not one that I have. */
    fun toggleOwned() {
        owned = !owned
        if (owned) gift = false
    }

    fun toggleGift() {
        gift = !gift
        if (gift) owned = false
    }

    /** The author and the shelf follow by themselves, see [fill]. */
    fun pick(suggestion: Found) {
        found = suggestion
        title.show(suggestion.title)
    }

    /** Fills in what a book with this title already says, but only where I typed nothing myself. */
    fun fill(from: Filled) {
        filled = Filled(
            author = author.fill(filled.author, from.author),
            category = category.fill(filled.category, from.category),
            subCategory = subCategory.fill(filled.subCategory, from.subCategory),
        )
    }

    /** Returns what the app last put in this field. */
    private fun TextFieldState.fill(before: String, now: String): String {
        if (text.toString() != before) return before
        show(now)
        return now
    }

    private fun TextFieldState.show(text: String) {
        if (this.text.toString() != text) setTextAndPlaceCursorAtEnd(text)
    }
}
