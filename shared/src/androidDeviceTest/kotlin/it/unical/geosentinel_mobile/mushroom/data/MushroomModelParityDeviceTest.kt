// Test strumentato del riconoscimento dei funghi con il modello vero (M16). Confronta, foto per foto, la previsione
// dell'app (modelImage → resizeShortSide → preprocess → ONNX Runtime Android → softmax) con quella di riferimento
// calcolata in Python con la pipeline dell'addestramento (torchvision + onnxruntime).
// I file non stanno nel repository (il modello è di 8,7 MB): si copiano a mano nella cartella esterna dell'app di
// test, `<filesDir>/parity/` (con `adb shell run-as`) (modello `model.onnx`, `labels.json`, `reference.json`, `images/`); senza, il test
// viene saltato.
package it.unical.geosentinel_mobile.mushroom.data

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import it.unical.geosentinel_mobile.api.model.ModelInputResponse
import it.unical.geosentinel_mobile.media.data.PickedImage
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

class MushroomModelParityDeviceTest {

    @Test
    fun appPipelineMatchesThePythonReference() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(context.filesDir, "parity")
        assumeTrue("file di prova assenti in $dir", File(dir, "reference.json").exists())

        val labels = Json.parseToJsonElement(File(dir, "labels.json").readText()).jsonObject
        val classes = labels.getValue("classes").jsonArray.map { it.jsonPrimitive.content }
        val inp = labels.getValue("input").jsonObject
        val floats = { key: String -> inp.getValue(key).jsonArray.map { it.jsonPrimitive.float } }
        val input = ModelInputResponse(
            height = inp.getValue("height").jsonPrimitive.int,
            mean = floats("mean"),
            resize = inp.getValue("resize").jsonPrimitive.int,
            std = floats("std"),
            width = inp.getValue("width").jsonPrimitive.int,
        )
        val reference = Json.parseToJsonElement(File(dir, "reference.json").readText()).jsonArray

        val classifier = MushroomClassifier(File(dir, "model.onnx").absolutePath)
        var sameTop1 = 0
        var maxDelta = 0f
        try {
            for (ref in reference.map { it.jsonObject }) {
                val file = File(dir, "images/" + ref.getValue("file").jsonPrimitive.content)
                val image = resizeShortSide(modelImage(PickedImage(Uri.fromFile(file), context.contentResolver)), input.resize)
                val p = softmax(classifier.logits(preprocess(image, input), input.width, input.height))
                val top1 = p.indices.maxBy { p[it] }
                val expected = ref.getValue("top1").jsonPrimitive.content
                if (classes[top1] == expected) sameTop1++
                maxDelta = maxOf(maxDelta, abs(p[classes.indexOf(expected)] - ref.getValue("p1").jsonPrimitive.float))
                println("PARITY ${file.name} app=${classes[top1]} (${p[top1]}) ref=$expected (${ref.getValue("p1").jsonPrimitive.float})")
            }
        } finally {
            classifier.close()
        }
        println("PARITY top1 uguale $sameTop1/${reference.size}, scarto massimo della probabilità $maxDelta")
        // La decodifica di Android con inSampleSize non è identica a quella di PIL sulle foto grandi: si accetta qualche
        // scarto sulle foto incerte, non sulla maggioranza, e uno piccolo sulla probabilità.
        assertTrue(sameTop1 >= reference.size * 0.9, "top-1 uguale solo in $sameTop1 foto su ${reference.size}")
        assertTrue(maxDelta < 0.15f, "scarto massimo della probabilità $maxDelta")
    }
}
