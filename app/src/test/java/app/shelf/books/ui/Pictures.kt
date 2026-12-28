package app.shelf.books.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import java.io.File

/** Saves what was drawn in app/build/pictures, to look at by eye. */
fun ComposeTestRule.savePicture(name: String) {
    val file = File("build/pictures/$name.png").apply { parentFile!!.mkdirs() }
    val image = onRoot().captureToImage().asAndroidBitmap()
    file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
