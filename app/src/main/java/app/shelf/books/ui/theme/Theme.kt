package app.shelf.books.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

@Composable
fun ShelfTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val base = if (darkTheme) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = base.copy(
            primary = colors.ink,
            onPrimary = colors.background,
            background = colors.background,
            onBackground = colors.ink,
            surface = colors.background,
            onSurface = colors.ink,
            surfaceVariant = colors.field,
            onSurfaceVariant = colors.secondary,
            outline = colors.dashes,
            outlineVariant = colors.line,
            error = colors.error,
        ),
        typography = MaterialTypography,
    ) {
        CompositionLocalProvider(LocalShelfColors provides colors, content = content)
    }
}

object ShelfTheme {
    val colors: ShelfColors
        @Composable @ReadOnlyComposable get() = LocalShelfColors.current
}
