// Contratto di piattaforma del riconoscimento dei funghi: esecuzione del modello ONNX e decodifica della foto in
// pixel. Su Android c'è ONNX Runtime; su iOS l'inferenza non è ancora collegata (serve ONNX Runtime per iOS dal Mac).
package it.unical.geosentinel_mobile.mushroom.data

import androidx.compose.ui.graphics.ImageBitmap
import it.unical.geosentinel_mobile.media.data.PickedImage

/** `true` se questa piattaforma sa eseguire il modello. Su iOS per ora è `false` e la UI lo dice. */
expect val onDeviceRecognitionSupported: Boolean

/**
 * Sessione del modello aperta sul file [modelPath]. Si crea una volta per schermata e si chiude con [close]: la
 * sessione tiene in memoria il modello (circa 9 MB) e i buffer del runtime.
 */
expect class MushroomClassifier(modelPath: String) {
    /**
     * Esegue il modello su un'immagine già preparata (`preprocess`, CHW, `1 × 3 × height × width`).
     *
     * @return i logit, uno per classe nell'ordine di `classes`
     */
    fun logits(input: FloatArray, width: Int, height: Int): FloatArray

    fun close()
}

/** Lato lungo massimo dell'immagine letta da [modelImage]: la riduzione vera la fa poi [resizeShortSide]. */
const val MODEL_IMAGE_MAX_SIDE = 2048

/**
 * Legge la foto scelta o scattata, orientata secondo l'EXIF, con il lato lungo al massimo [MODEL_IMAGE_MAX_SIDE].
 * Restituisce i pixel senza passare dal JPEG: la ricompressione cambiava la probabilità fino a 0,46 su alcune foto.
 * Cancella il file temporaneo della fotocamera.
 */
expect suspend fun modelImage(source: PickedImage): RgbImage

/** L'immagine come bitmap di Compose, per mostrare nel risultato la foto analizzata. */
expect fun RgbImage.toImageBitmap(): ImageBitmap
