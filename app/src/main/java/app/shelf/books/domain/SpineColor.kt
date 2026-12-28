package app.shelf.books.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Colours are written as 0xAARRGGBB, always opaque. */
data class SpineColors(val background: Int, val text: Int)

private const val DARK_TEXT = 0xFF17171A.toInt()
private const val LIGHT_TEXT = 0xFFFFFFFF.toInt()
private const val READABLE = 4.5

private fun Int.red() = this shr 16 and 0xFF
private fun Int.green() = this shr 8 and 0xFF
private fun Int.blue() = this and 0xFF
private fun rgb(red: Int, green: Int, blue: Int) = 0xFF shl 24 or (red shl 16) or (green shl 8) or blue

private fun luminance(color: Int): Double {
    fun part(value: Int) = (value / 255.0).let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
    return 0.2126 * part(color.red()) + 0.7152 * part(color.green()) + 0.0722 * part(color.blue())
}

/** From 1 for the same colour to 21 for black on white. */
fun contrast(a: Int, b: Int): Double {
    val (one, two) = luminance(a) to luminance(b)
    return (max(one, two) + 0.05) / (min(one, two) + 0.05)
}

/** The colour a cover is remembered by: a common one, and rather a strong one than white paper or black ink. */
fun mainColor(pixels: IntArray): Int {
    require(pixels.isNotEmpty())
    // Similar colours are counted together: 8 steps each of red, green and blue.
    val groups = pixels.groupBy { (it.red() shr 5 shl 6) or (it.green() shr 5 shl 3) or (it.blue() shr 5) }
    val best = groups.values.maxBy { group ->
        val color = average(group)
        val high = maxOf(color.red(), color.green(), color.blue())
        val low = minOf(color.red(), color.green(), color.blue())
        group.size * (0.25 + (high - low) / 255.0)
    }
    return average(best)
}

private fun average(colors: List<Int>) =
    rgb(colors.sumOf { it.red() } / colors.size, colors.sumOf { it.green() } / colors.size, colors.sumOf { it.blue() } / colors.size)

/** The pale, greyish form of [color] for a book I do not have yet. [paper] is what it fades into. */
fun faded(color: Int, paper: Int): Int {
    val grey = (color.red() * 30 + color.green() * 59 + color.blue() * 11) / 100
    fun part(of: (Int) -> Int) = ((of(color) + grey) / 2 * 32 + of(paper) * 68) / 100
    return rgb(part { it.red() }, part { it.green() }, part { it.blue() })
}

/** Black or white text on [color]. A colour that suits neither is made a little darker. */
fun spineColors(color: Int): SpineColors {
    var background = color or (0xFF shl 24)
    while (true) {
        val text = if (contrast(background, LIGHT_TEXT) >= contrast(background, DARK_TEXT)) LIGHT_TEXT else DARK_TEXT
        if (contrast(background, text) >= READABLE) return SpineColors(background, text)
        background = rgb(background.red() * 19 / 20, background.green() * 19 / 20, background.blue() * 19 / 20)
    }
}
