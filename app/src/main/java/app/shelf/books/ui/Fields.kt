package app.shelf.books.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.shelf.books.domain.MAX_LINE
import app.shelf.books.domain.MAX_TEXT
import app.shelf.books.ui.theme.ShelfTheme
import app.shelf.books.ui.theme.ShelfType

/**
 * With less height than this between the bars and the keyboard, a page shows only its fields. That is a
 * phone on its side while I type. The rest is back as soon as the keyboard goes.
 */
val OnlyFields = 240.dp

val FieldShape = RoundedCornerShape(12.dp)

/** For titles, people and shelves. */
val nameKeyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done)

val linkKeyboard =
    KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done)

/** With large text, things that stand side by side go below each other. */
@Composable
fun largeText() = LocalDensity.current.fontScale > 1.3f

/** Two fields in one row. Without a [second], the first keeps to its part of the row. */
@Composable
fun SideBySide(
    first: @Composable (Modifier) -> Unit,
    second: (@Composable (Modifier) -> Unit)? = null,
    firstWeight: Float = 1f,
) {
    if (largeText()) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            first(Modifier)
            second?.invoke(Modifier)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            first(Modifier.weight(firstWeight))
            if (second == null) Spacer(Modifier.weight(1f)) else second(Modifier.weight(1f))
        }
    }
}

/** A field with its name above it. A [tall] one takes several lines and grows with the text. */
@Composable
fun LabelledField(
    label: String,
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    tall: Boolean = false,
    keyboard: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        TextBox(label, state, Modifier.fillMaxWidth(), placeholder, tall, keyboard)
    }
}

/** TalkBack reads the name with the field itself, so it skips this one. */
@Composable
fun FieldLabel(text: String) {
    Text(
        text = text,
        style = ShelfType.FieldLabel,
        color = ShelfTheme.colors.ink,
        modifier = Modifier.clearAndSetSemantics {},
    )
}

@Composable
fun TextBox(
    label: String,
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    tall: Boolean = false,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
) {
    PlainTextField(
        label = label,
        state = state,
        style = if (tall) ShelfType.LongText else ShelfType.FieldText,
        placeholder = placeholder,
        singleLine = !tall,
        keyboard = keyboard,
        modifier = modifier
            .background(ShelfTheme.colors.field, FieldShape)
            .heightIn(min = if (tall) 98.dp else 50.dp),
        padding = if (tall) PaddingValues(horizontal = 14.dp, vertical = 12.dp) else PaddingValues(horizontal = 14.dp),
        alignment = if (tall) Alignment.TopStart else Alignment.CenterStart,
    )
}

/** Text that can be edited where it stands. A ring shows which field has the keyboard. */
@Composable
fun PlainTextField(
    label: String,
    state: TextFieldState,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = ShelfTheme.colors.ink,
    placeholder: String = "",
    singleLine: Boolean = false,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    padding: PaddingValues = PaddingValues(),
    alignment: Alignment = Alignment.TopStart,
    /** The text may wrap, but a line break inside it makes no sense. */
    oneParagraph: Boolean = false,
    /** Drawn while the field does not have the keyboard. */
    outline: Color = Color.Unspecified,
) {
    val colors = ShelfTheme.colors
    val touches = remember { MutableInteractionSource() }
    val focused by touches.collectIsFocusedAsState()
    BasicTextField(
        state = state,
        inputTransformation = if (singleLine || oneParagraph) ShortText else LongText,
        textStyle = style.copy(color = color),
        cursorBrush = SolidColor(colors.ink),
        lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
        keyboardOptions = keyboard,
        interactionSource = touches,
        modifier = modifier
            .then(
                when {
                    focused -> Modifier.border(2.dp, colors.focus, FieldShape)
                    outline.isSpecified -> Modifier.border(1.5.dp, outline, FieldShape)
                    else -> Modifier
                },
            )
            .semantics { contentDescription = label },
        decorator = { field ->
            Box(Modifier.padding(padding), contentAlignment = alignment) {
                if (state.text.isEmpty()) Text(placeholder, style = style, color = colors.secondary)
                field()
            }
        },
    )
}

private val ShortText = InputTransformation {
    for (i in 0..<length) if (charAt(i) == '\n') replace(i, i + 1, " ")
}.maxLength(MAX_LINE)

private val LongText = InputTransformation.maxLength(MAX_TEXT)

/** The main button of a page: 56 dp high and fully rounded. */
@Composable
fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    background: Color = ShelfTheme.colors.ink,
    color: Color = ShelfTheme.colors.background,
    icon: @Composable () -> Unit = {},
) {
    Row(
        modifier
            .clip(CircleShape)
            .background(background)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Text(text, style = ShelfType.MainButton, color = color)
    }
}

private val SwitchOff = Color(0xFF8A8A90)

@Composable
fun SwitchRow(text: String, on: Boolean, onToggle: () -> Unit) {
    val colors = ShelfTheme.colors
    val track by animateColorAsState(if (on) colors.ink else SwitchOff, label = "switch")
    val place by animateFloatAsState(if (on) 1f else 0f, label = "knob")
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(on, role = Role.Switch) { onToggle() }
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = ShelfType.SwitchLabel, color = colors.ink, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .size(56.dp, 32.dp)
                .background(track, CircleShape)
                .padding(4.dp),
        ) {
            Box(
                Modifier
                    .offset { IntOffset((24.dp * place).roundToPx(), 0) }
                    .size(24.dp)
                    .background(colors.background, CircleShape),
            )
        }
    }
}

/** A button that is only its text, for the top of a page. */
@Composable
fun BarButton(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = style, color = color)
    }
}
