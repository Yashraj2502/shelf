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
    val TextButton = style(16, FontWeight.Medium)

    val Category = style(19, FontWeight.SemiBold)
    val CategoryCount = style(17, FontWeight.Normal)
    val SubCategory = style(16, FontWeight.Medium)

    val SeriesName = style(17, FontWeight.Medium)
    val SeriesCount = style(15, FontWeight.Normal)
    val VolumeNumber = style(13, FontWeight.SemiBold, lineHeight = 13)
    val Letter = style(14, FontWeight.SemiBold)
    val LanguageLabel = style(14, FontWeight.Medium, lineHeight = 16)
    val SeriesNote = style(16, FontWeight.Normal, lineHeight = 22)

    val BookTitle = style(26, FontWeight.SemiBold, lineHeight = 28)
    val PageTitle = style(28, FontWeight.SemiBold, lineHeight = 30)
    val PageAuthor = style(16, FontWeight.Normal, lineHeight = 21)
    val Progress = style(18, FontWeight.SemiBold)
    val RatingWord = style(15, FontWeight.Normal)
    val BigCoverTitle = style(18, FontWeight.SemiBold, lineHeight = 20)
    val BigCoverAuthor = style(14, FontWeight.Medium, lineHeight = 16)

    val FieldLabel = style(15, FontWeight.SemiBold)
    val FieldText = style(16, FontWeight.Normal)
    val LongText = style(17, FontWeight.Normal, lineHeight = 24)
    val FieldNote = style(15, FontWeight.Normal, lineHeight = 20)
    val SectionTitle = style(22, FontWeight.SemiBold, lineHeight = 25)
    val SwitchLabel = style(17, FontWeight.Medium)
    val Warning = style(20, FontWeight.SemiBold, lineHeight = 23)
    val MainButton = style(18, FontWeight.SemiBold)
    val SearchText = style(18, FontWeight.Normal)
    val Answer = style(25, FontWeight.SemiBold, lineHeight = 28)
    val AnswerFacts = style(16, FontWeight.Normal, lineHeight = 22)
    val RowTitle = style(17, FontWeight.SemiBold, lineHeight = 21)
    val RowTag = style(15, FontWeight.SemiBold, lineHeight = 20)
    val StrongButton = style(16, FontWeight.SemiBold)
    val Question = style(17, FontWeight.SemiBold)
    val Notice = style(16, FontWeight.Normal)

    val Spine = style(16, FontWeight.SemiBold, lineHeight = 18)
    val SpineLong = style(14, FontWeight.SemiBold, lineHeight = 16)
    val SpineAuthor = style(12, FontWeight.Normal, lineHeight = 14)

    val FaceTitle = style(17, FontWeight.SemiBold, lineHeight = 19)
    val CoverTitle = style(16, FontWeight.SemiBold, lineHeight = 18)
    val CoverAuthor = style(13, FontWeight.Medium, lineHeight = 15)
    val Note = style(17, FontWeight.Normal, lineHeight = 23)

    private fun style(size: Int, weight: FontWeight, lineHeight: Int = size * 13 / 10) = TextStyle(
        fontFamily = Outfit,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
    )
}

/** Material's own styles, all in Outfit, for the few Material parts the app uses. */
val MaterialTypography = Typography(fontFamily = Outfit)
