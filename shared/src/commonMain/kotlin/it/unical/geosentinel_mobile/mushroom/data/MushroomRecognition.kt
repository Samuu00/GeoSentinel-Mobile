// Logica comune del riconoscimento dei funghi sul telefono (M16, ADR-0030 del backend): prepara la foto come in
// addestramento, trasforma l'uscita del modello in probabilità e ne ricava il risultato da mostrare. Il modello lo
// esegue la piattaforma (MushroomClassifier); qui c'è solo codice Kotlin puro, provato in commonTest.
package it.unical.geosentinel_mobile.mushroom.data

import it.unical.geosentinel_mobile.api.model.ModelClassResponse
import it.unical.geosentinel_mobile.api.model.ModelInputResponse
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.round

/** Quante specie mostra il risultato. */
const val TOP_CANDIDATES = 3

/**
 * Immagine decodificata: [pixels] in ARGB, riga per riga ([width] × [height]).
 */
class RgbImage(val width: Int, val height: Int, val pixels: IntArray) {
    init {
        require(width > 0 && height > 0 && pixels.size == width * height) { "dimensioni non valide" }
    }
}

/**
 * Ridimensiona [image] a [width] × [height] con il filtro triangolare di PIL (bilineare con antialias), quello del
 * `Resize` di torchvision usato in addestramento. Il bilineare di Android senza antialias cambiava la probabilità
 * della specie fino a 0,2 rispetto al riferimento.
 */
fun resample(image: RgbImage, width: Int, height: Int): RgbImage {
    val tx = Taps(image.width, width)
    val ty = Taps(image.height, height)
    // Passata orizzontale, un piano per canale.
    val mid = Array(3) { FloatArray(width * image.height) }
    for (y in 0 until image.height) {
        for (x in 0 until width) {
            var r = 0f
            var g = 0f
            var b = 0f
            val w = tx.weights[x]
            val row = y * image.width + tx.start[x]
            for (k in w.indices) {
                val p = image.pixels[row + k]
                r += w[k] * (p shr 16 and 0xFF)
                g += w[k] * (p shr 8 and 0xFF)
                b += w[k] * (p and 0xFF)
            }
            // Come PIL, l'immagine intermedia torna a 8 bit tra le due passate.
            val i = y * width + x
            mid[0][i] = clamp8(r)
            mid[1][i] = clamp8(g)
            mid[2][i] = clamp8(b)
        }
    }
    val out = IntArray(width * height)
    for (y in 0 until height) {
        val w = ty.weights[y]
        for (x in 0 until width) {
            var argb = 0xFF shl 24
            for (c in 0..2) {
                var v = 0f
                for (k in w.indices) v += w[k] * mid[c][(ty.start[y] + k) * width + x]
                argb = argb or (clamp8(v).toInt() shl (16 - 8 * c))
            }
            out[y * width + x] = argb
        }
    }
    return RgbImage(width, height, out)
}

/**
 * Porta il lato corto a [side] e il lungo in proporzione, troncato come in torchvision (`int(side * lungo / corto)`).
 */
fun resizeShortSide(image: RgbImage, side: Int): RgbImage =
    if (image.width <= image.height) {
        resample(image, side, (side.toLong() * image.height / image.width).toInt())
    } else {
        resample(image, (side.toLong() * image.width / image.height).toInt(), side)
    }

private fun clamp8(v: Float): Float = (v + 0.5f).toInt().coerceIn(0, 255).toFloat()

/** Pesi del filtro triangolare per ogni pixel d'uscita: da quale pixel d'ingresso si parte e con che pesi. */
private class Taps(inSize: Int, outSize: Int) {
    val start = IntArray(outSize)
    val weights: Array<FloatArray>

    init {
        val scale = inSize.toDouble() / outSize
        val support = maxOf(scale, 1.0)
        weights = Array(outSize) { o ->
            val center = (o + 0.5) * scale
            val lo = maxOf((center - support + 0.5).toInt(), 0)
            val hi = minOf((center + support + 0.5).toInt(), inSize)
            val w = FloatArray(hi - lo) { k -> maxOf(0.0, 1.0 - abs((lo + k - center + 0.5) / support)).toFloat() }
            val sum = w.sum()
            for (k in w.indices) w[k] /= sum
            start[o] = lo
            w
        }
    }
}

/**
 * Prepara l'ingresso del modello da un'immagine con il lato corto già a `input.resize` ([resizeShortSide]): ritaglio
 * centrale `width × height` arrotondato come il CenterCrop di torchvision (`round` di Python, metà al pari), poi
 * `(valore / 255 - mean) / std` per canale, in ordine CHW come in PyTorch.
 */
fun preprocess(image: RgbImage, input: ModelInputResponse): FloatArray {
    require(input.mean.size == 3 && input.std.size == 3) { "mean e std devono avere tre valori" }
    require(image.width >= input.width && image.height >= input.height) { "immagine troppo piccola" }
    val left = round((image.width - input.width) / 2.0).toInt()
    val top = round((image.height - input.height) / 2.0).toInt()
    val plane = input.width * input.height
    val out = FloatArray(3 * plane)
    for (y in 0 until input.height) {
        for (x in 0 until input.width) {
            val argb = image.pixels[(top + y) * image.width + left + x]
            val i = y * input.width + x
            out[i] = ((argb shr 16 and 0xFF) / 255f - input.mean[0]) / input.std[0]
            out[plane + i] = ((argb shr 8 and 0xFF) / 255f - input.mean[1]) / input.std[1]
            out[2 * plane + i] = ((argb and 0xFF) / 255f - input.mean[2]) / input.std[2]
        }
    }
    return out
}

/** Softmax numericamente stabile: il modello restituisce i logit, non le probabilità. */
fun softmax(logits: FloatArray): FloatArray {
    val max = logits.max()
    val e = FloatArray(logits.size) { exp((logits[it] - max).toDouble()).toFloat() }
    val sum = e.sum()
    return FloatArray(e.size) { e[it] / sum }
}

/** Confidenza a parole, mai una percentuale: il numero darebbe una precisione che il modello non ha. */
enum class Confidence { LOW, MEDIUM, HIGH }

/** Soglia della confidenza alta. Sotto la soglia del modello è bassa. */
const val HIGH_CONFIDENCE = 0.7f

/** Pericolosità di una classe come la mostra l'app. */
enum class DangerLevel {
    /** Mortale secondo la fonte. */
    DEADLY,

    /** Tossica secondo la fonte (anche solo se poco cotta: la condizione è nella fonte). */
    TOXIC,

    /** Scheda ridotta senza una fonte sulla pericolosità: non vuol dire che sia innocua. */
    NOT_ASSESSED,

    /** Specie del catalogo senza pericoli indicati dalla fonte. Non è mai un via libera. */
    NONE_REPORTED,
}

/** Pericolosità di una classe: un valore sconosciuto dal server vale "non valutata", mai "nessun pericolo". */
fun ModelClassResponse.dangerLevel(): DangerLevel = when (danger) {
    ModelClassResponse.Danger.DEADLY -> DangerLevel.DEADLY
    ModelClassResponse.Danger.TOXIC -> DangerLevel.TOXIC
    ModelClassResponse.Danger.unknown_default_open_api -> DangerLevel.NOT_ASSESSED
    null -> if (inCatalogue) DangerLevel.NONE_REPORTED else DangerLevel.NOT_ASSESSED
}

/**
 * Una delle specie più probabili.
 *
 * @property lookalikes sosia pericolosi (tossici o mortali) della specie, tra le classi del modello
 */
data class Candidate(
    val species: ModelClassResponse,
    val probability: Float,
    val confidence: Confidence,
    val danger: DangerLevel,
    val lookalikes: List<ModelClassResponse>,
)

/**
 * Risultato di una foto.
 *
 * @property recognized `false` se la prima specie è sotto la soglia: la risposta è "non riconosciuto"
 * @property candidates le prime [TOP_CANDIDATES] specie, dalla più probabile
 * @property deadlyAmongTop le specie mortali tra le prime tre o tra i loro sosia, anche sotto la soglia: l'avviso va
 *  in cima qualunque sia la prima
 * @property toxicAmongTop lo stesso per le tossiche
 */
data class Recognition(
    val recognized: Boolean,
    val candidates: List<Candidate>,
    val deadlyAmongTop: List<ModelClassResponse>,
    val toxicAmongTop: List<ModelClassResponse>,
)

/**
 * Costruisce il risultato dalle probabilità.
 *
 * @param probabilities una per classe, nell'ordine di [classes]
 * @param threshold soglia del modello sotto cui la risposta è "non riconosciuto"
 */
fun recognize(probabilities: FloatArray, classes: List<ModelClassResponse>, threshold: Float): Recognition {
    require(probabilities.size == classes.size) { "il modello ha ${probabilities.size} uscite, le classi sono ${classes.size}" }
    val byCode = classes.associateBy { it.code }
    val top = probabilities.indices.sortedByDescending { probabilities[it] }.take(TOP_CANDIDATES).map { i ->
        val species = classes[i]
        val p = probabilities[i]
        Candidate(
            species = species,
            probability = p,
            confidence = when {
                p >= HIGH_CONFIDENCE -> Confidence.HIGH
                p >= threshold -> Confidence.MEDIUM
                else -> Confidence.LOW
            },
            danger = species.dangerLevel(),
            lookalikes = species.lookalikeCodes.mapNotNull(byCode::get)
                .filter { it.dangerLevel() == DangerLevel.DEADLY || it.dangerLevel() == DangerLevel.TOXIC },
        )
    }
    val involved = (top.map { it.species } + top.flatMap { it.lookalikes }).distinctBy { it.code }
    return Recognition(
        recognized = top.first().probability >= threshold,
        candidates = top,
        deadlyAmongTop = involved.filter { it.dangerLevel() == DangerLevel.DEADLY },
        toxicAmongTop = involved.filter { it.dangerLevel() == DangerLevel.TOXIC },
    )
}
