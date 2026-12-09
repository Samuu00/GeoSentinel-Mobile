// Esecuzione del modello dei funghi su Android con ONNX Runtime (CPU) e lettura della foto in pixel.
package it.unical.geosentinel_mobile.mushroom.data

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import it.unical.geosentinel_mobile.media.data.ImageEncoder
import it.unical.geosentinel_mobile.media.data.PickedImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.FloatBuffer

actual val onDeviceRecognitionSupported: Boolean = true

/** Sessione di ONNX Runtime sul file del modello; l'ambiente è unico per processo e non si chiude. */
actual class MushroomClassifier actual constructor(modelPath: String) {
    private val env = OrtEnvironment.getEnvironment()
    private val session: OrtSession = OrtSession.SessionOptions().use { options ->
        options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        env.createSession(modelPath, options)
    }
    private val inputName = session.inputNames.first()

    actual fun logits(input: FloatArray, width: Int, height: Int): FloatArray {
        val shape = longArrayOf(1, 3, height.toLong(), width.toLong())
        return OnnxTensor.createTensor(env, FloatBuffer.wrap(input), shape).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                @Suppress("UNCHECKED_CAST")
                (result[0].value as Array<FloatArray>)[0]
            }
        }
    }

    actual fun close() = session.close()
}

actual suspend fun modelImage(source: PickedImage): RgbImage = withContext(Dispatchers.IO) {
    try {
        val bitmap = ImageEncoder().render(source, MODEL_IMAGE_MAX_SIDE, squareCrop = false)
        try {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            RgbImage(bitmap.width, bitmap.height, pixels)
        } finally {
            bitmap.recycle()
        }
    } finally {
        // Come in ImageEncoder.toJpeg: l'originale della fotocamera (con EXIF e GPS) non resta nella cache.
        source.tempFile?.delete()
    }
}

actual fun RgbImage.toImageBitmap(): ImageBitmap =
    Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
