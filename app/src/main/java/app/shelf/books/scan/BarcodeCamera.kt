package app.shelf.books.scan

import android.content.Context
import android.util.Log
import android.util.Rational
import android.util.Size
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import zxingcpp.BarcodeReader

/** The shape of the frame. Only what is inside it is read. */
const val FRAME_WIDTH = 300
const val FRAME_HEIGHT = 190

/**
 * Shows the camera and reads barcodes from it, for as long as it is on the screen. Each picture is
 * looked at in memory and then dropped. [onSeen] is called on the main thread, with an empty list too.
 */
@Composable
fun BarcodeCamera(onSeen: (List<String>) -> Unit, onFailed: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val seen by rememberUpdatedState(onSeen)
    val failed by rememberUpdatedState(onFailed)
    var surface by remember { mutableStateOf<SurfaceRequest?>(null) }
    LaunchedEffect(owner) {
        try {
            runCamera(context, owner, { surface = it }, { seen(it) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Phones fail here in many ways: no camera, switched off by the owner, or in use.
            Log.w("Shelf", "The camera did not start", e)
            failed()
        }
    }
    surface?.let { CameraXViewfinder(it, modifier) }
}

private suspend fun runCamera(
    context: Context,
    owner: LifecycleOwner,
    onSurface: (SurfaceRequest) -> Unit,
    onSeen: (List<String>) -> Unit,
) {
    val provider = ProcessCameraProvider.awaitInstance(context)
    val rotation = context.display.rotation
    val preview = Preview.Builder().setTargetRotation(rotation).build().apply { setSurfaceProvider(onSurface) }
    val analysis = ImageAnalysis.Builder()
        .setTargetRotation(rotation)
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .setResolutionSelector(
            // The bars of a small barcode need more than the usual 640 by 480.
            ResolutionSelector.Builder().setResolutionStrategy(
                ResolutionStrategy(Size(1920, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER),
            ).build(),
        )
        .build()
    val reader = BarcodeReader(BarcodeReader.Options(formats = setOf(BarcodeReader.Format.EAN_13), tryInvert = false, maxNumberOfSymbols = 4))
    val thread = Executors.newSingleThreadExecutor()
    analysis.setAnalyzer(thread) { image ->
        val texts = image.use { reader.read(it) }.mapNotNull { it.text }
        context.mainExecutor.execute { onSeen(texts) }
    }
    val group = UseCaseGroup.Builder()
        .addUseCase(preview)
        .addUseCase(analysis)
        .setViewPort(ViewPort.Builder(Rational(FRAME_WIDTH, FRAME_HEIGHT), rotation).build())
        .build()
    try {
        provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, group)
        awaitCancellation()
    } finally {
        withContext(NonCancellable) {
            provider.unbind(preview, analysis)
            analysis.clearAnalyzer()
            thread.shutdown()
        }
    }
}
