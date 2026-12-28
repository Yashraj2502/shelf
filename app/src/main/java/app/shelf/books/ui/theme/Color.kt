package app.shelf.books.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The colours that change between light and dark. The names follow the table in docs/SPEC.md. */
@Immutable
data class ShelfColors(
    val isDark: Boolean,
    val background: Color,
    val ink: Color,
    val field: Color,
    val secondary: Color,
    val line: Color,
    val shelfLine: Color,
    val dashes: Color,
    val error: Color,
    val focus: Color,
    val pill: Color,
)

val LightColors = ShelfColors(
    isDark = false,
    background = Color(0xFFFFFFFF),
    ink = Color(0xFF17171A),
    field = Color(0xFFF0F0F2),
    secondary = Color(0xFF5C5C62),
    line = Color(0xFFE6E6EA),
    shelfLine = Color(0xFFC9C9CF),
    dashes = Color(0xFF9A9AA3),
    error = Color(0xFFB02C12),
    focus = Color(0xFF1F3FBF),
    pill = Color(0xFFFFFFFF),
)

val DarkColors = ShelfColors(
    isDark = true,
    background = Color(0xFF131315),
    ink = Color(0xFFF2F2F4),
    field = Color(0xFF26262A),
    secondary = Color(0xFFB3B3BB),
    line = Color(0xFF2F2F34),
    shelfLine = Color(0xFF3F3F47),
    dashes = Color(0xFF74747D),
    error = Color(0xFFFF9A82),
    focus = Color(0xFFB9D3EE),
    pill = Color(0xFF2C2C32),
)

/** The colours that stay the same in light and dark. */
object FixedColors {
    /** The next volume to get, and scanning. */
    val Mustard = Color(0xFFE3B04B)

    /** Screenshots, and opening a link. */
    val Sky = Color(0xFFB5CCE3)

    /** "You already own this". */
    val Brick = Color(0xFFB24B35)

    /** "Saved". */
    val Green = Color(0xFF37664F)

    val DarkText = Color(0xFF17171A)
    val LightText = Color(0xFFFFFFFF)
}

val LocalShelfColors = staticCompositionLocalOf { LightColors }
