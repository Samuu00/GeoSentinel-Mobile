// Prova di ONNX Runtime su iOS (gira sul simulatore nella CI): un modello minuscolo (Flatten + Gemm con pesi fissi,
// input "input" [1,3,2,2], output "logits" [1,2]) generato con onnx e verificato con onnxruntime in Python. Controlla
// che la libreria sia collegata e che MushroomClassifier passi il tensore e legga i logit nell'ordine giusto.
package it.unical.geosentinel_mobile.mushroom

import it.unical.geosentinel_mobile.mushroom.data.MushroomClassifier
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import kotlin.io.encoding.Base64
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class OnnxRuntimeIosTest {

    @Test
    fun tinyModelGivesPythonLogits() {
        val path = (NSTemporaryDirectory() + "tiny-${kotlin.random.Random.nextLong()}.onnx").toPath()
        FileSystem.SYSTEM.write(path) { write(Base64.decode(TINY_MODEL)) }
        try {
            val classifier = MushroomClassifier(path.toString())
            try {
                val input = FloatArray(12) { it / 4f - 1f }
                val logits = classifier.logits(input, width = 2, height = 2)
                assertEquals(2, logits.size)
                // Valori di onnxruntime 1.x in Python sullo stesso input.
                assertTrue(abs(logits[0] - 7.2f) < 1e-4f, "logit 0: ${logits[0]}")
                assertTrue(abs(logits[1] - 6.9f) < 1e-4f, "logit 1: ${logits[1]}")
            } finally {
                classifier.close()
            }
        } finally {
            FileSystem.SYSTEM.delete(path)
        }
    }

    @Test
    fun missingModelFailsWithoutCrashing() {
        assertFailsWith<IllegalStateException> { MushroomClassifier(NSTemporaryDirectory() + "assente.onnx") }
    }

    private companion object {
        const val TINY_MODEL = "CAg6ggIKIwoFaW5wdXQSBGZsYXQiB0ZsYXR0ZW4qCwoEYXhpcxgBoAECChoKBGZsYXQKAVcKAUISBmxvZ2l0cyIER2VtbRIEdGlueSprCAwIAhABQgFXSmCamZm/zcyMvwAAgL9mZma/zcxMvzMzM7+amRm/AAAAv83MzL6amZm+zcxMvs3MzL0AAAAAzczMPc3MTD6amZk+zczMPgAAAD+amRk/MzMzP83MTD9mZmY/AACAP83MjD8qEQgCEAFCAUJKCAAAAD8AAIC+Wh8KBWlucHV0EhYKFAgBEhAKAggBCgIIAwoCCAIKAggCYhgKBmxvZ2l0cxIOCgwIARIICgIIAQoCCAJCBAoAEBE="
    }
}
