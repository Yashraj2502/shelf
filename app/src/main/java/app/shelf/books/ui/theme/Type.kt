package app.shelf.books.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.shelf.books.R

@OptIn(ExperimentalTextApi::class)
private fun outfit(weight: FontWeight) = Font(
    resId = R.font.outfit,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/** One font file holds all weights. Android uses the system font for scripts Outfit lacks, such as Japanese. */
val Outfit = FontFamily(
    outfit(FontWeight.Normal),
    outfit(FontWeight.Medium),
    outfit(FontWeight.SemiBold),
)

/** The text sizes from docs/SPEC.md. */
object ShelfType {
    val Heading = style(32, FontWeight.SemiBold, lineHeight = 35)
    val Pill = style(17, FontWeight.SemiBold)

    private fun style(size: Int, weight: FontWeight, lineHeight: Int = size * 13 / 10) = TextStyle(
        fontFamily = Outfit,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
    )
}

/** Material's own styles, all in Outfit, for the few Material parts the app uses. */
val MaterialTypography = Typography(fontFamily = Outfit)
