// Implementazione iOS del riconoscimento dei funghi sul telefono (vedi MushroomClassifier in commonMain): il modello
// gira con l'API C di ONNX Runtime (binding cinterop "onnxruntime", libreria statica dal pacchetto NuGet ufficiale) e
// la foto si legge in pixel sRGB con Core Graphics, senza passare dal JPEG.
@file:OptIn(ExperimentalForeignApi::class)

package it.unical.geosentinel_mobile.mushroom.data

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import cnames.structs.OrtEnv
import cnames.structs.OrtMemoryInfo
import cnames.structs.OrtSession
import cnames.structs.OrtSessionOptions
import cnames.structs.OrtStatus
import cnames.structs.OrtTensorTypeAndShapeInfo
import cnames.structs.OrtValue
import it.unical.geosentinel_mobile.media.data.PickedImage
import it.unical.geosentinel_mobile.onnxruntime.ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT
import it.unical.geosentinel_mobile.onnxruntime.ORT_API_VERSION
import it.unical.geosentinel_mobile.onnxruntime.ORT_ENABLE_ALL
import it.unical.geosentinel_mobile.onnxruntime.ORT_LOGGING_LEVEL_WARNING
import it.unical.geosentinel_mobile.onnxruntime.OrtApi
import it.unical.geosentinel_mobile.onnxruntime.OrtArenaAllocator
import it.unical.geosentinel_mobile.onnxruntime.OrtGetApiBase
import it.unical.geosentinel_mobile.onnxruntime.OrtMemTypeDefault
import kotlinx.cinterop.COpaquePointerVar
import kotlinx.cinterop.CPointed
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.FloatVar
import kotlinx.cinterop.LongVar
import kotlinx.cinterop.MemScope
import kotlinx.cinterop.ULongVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.allocPointerTo
import kotlinx.cinterop.convert
import kotlinx.cinterop.cstr
import kotlinx.cinterop.get
import kotlinx.cinterop.set
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKString
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGColorSpaceCreateWithName
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextDrawImage
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGContextSetInterpolationQuality
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.CoreGraphics.kCGBitmapByteOrder32Big
import platform.CoreGraphics.kCGColorSpaceSRGB
import platform.CoreGraphics.kCGInterpolationHigh
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetCurrentContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

actual val onDeviceRecognitionSupported: Boolean = true

/** Tabella delle funzioni di ONNX Runtime, nella versione dell'API degli header usati per il binding. */
private val ort: OrtApi by lazy {
    val base = OrtGetApiBase() ?: error("ONNX Runtime non disponibile")
    (base.pointed.GetApi!!(ORT_API_VERSION.convert()) ?: error("ONNX Runtime: API $ORT_API_VERSION non supportata")).pointed
}

/** Un OrtStatus non nullo è un errore: se ne legge il messaggio, lo si libera e si lancia l'eccezione. */
private fun checkOrt(status: CPointer<OrtStatus>?) {
    if (status == null) return
    val message = ort.GetErrorMessage!!(status)?.toKString()
    ort.ReleaseStatus!!(status)
    throw IllegalStateException("ONNX Runtime: $message")
}

/** Chiama una funzione che restituisce un oggetto tramite puntatore di uscita e restituisce l'oggetto creato. */
private inline fun <T : CPointed> created(call: MemScope.(CPointer<CPointerVar<T>>) -> CPointer<OrtStatus>?): CPointer<T> = memScoped {
    val out = allocPointerTo<T>()
    checkOrt(call(out.ptr))
    out.value ?: error("ONNX Runtime: oggetto non creato")
}

/** Sessione ONNX Runtime sul modello installato; non è thread-safe (il ViewModel la usa sotto Mutex). */
actual class MushroomClassifier actual constructor(modelPath: String) {
    private val env: CPointer<OrtEnv> = created { ort.CreateEnv!!(ORT_LOGGING_LEVEL_WARNING, "geosentinel".cstr.ptr, it) }
    private val memoryInfo: CPointer<OrtMemoryInfo>
    private val session: CPointer<OrtSession>
    private var closed = false

    init {
        var info: CPointer<OrtMemoryInfo>? = null
        try {
            info = created { ort.CreateCpuMemoryInfo!!(OrtArenaAllocator, OrtMemTypeDefault, it) }
            val options: CPointer<OrtSessionOptions> = created { ort.CreateSessionOptions!!(it) }
            try {
                checkOrt(ort.SetSessionGraphOptimizationLevel!!(options, ORT_ENABLE_ALL))
                session = created { ort.CreateSession!!(env, modelPath.cstr.ptr, options, it) }
            } finally {
                ort.ReleaseSessionOptions!!(options)
            }
            memoryInfo = info
        } catch (e: Throwable) {
            info?.let { ort.ReleaseMemoryInfo!!(it) }
            ort.ReleaseEnv!!(env)
            throw e
        }
    }

    /** Esegue il modello su un tensore [1, 3, height, width] e restituisce i logit dell'unica riga. */
    actual fun logits(input: FloatArray, width: Int, height: Int): FloatArray {
        check(!closed) { "sessione chiusa" }
        require(input.size == 3 * width * height) { "dimensione dell'input non valida" }
        return memScoped {
            // kotlinx.cinterop non ha allocArrayOf per i Long: la forma [1, 3, height, width] si scrive a mano.
            val shape = allocArray<LongVar>(4)
            shape[0] = 1L; shape[1] = 3L; shape[2] = height.toLong(); shape[3] = width.toLong()
            input.usePinned { pinned ->
                // Il tensore punta direttamente ai float del FloatArray, fissato in memoria fino alla fine della Run.
                val tensor: CPointer<OrtValue> = created {
                    ort.CreateTensorWithDataAsOrtValue!!(
                        memoryInfo, pinned.addressOf(0), (input.size * Float.SIZE_BYTES).convert(),
                        shape, 4.convert(), ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, it,
                    )
                }
                try {
                    val outputs = allocPointerTo<OrtValue>()
                    checkOrt(
                        ort.Run!!(
                            session, null,
                            allocArrayOf("input".cstr.getPointer(this)), allocArrayOf(tensor), 1.convert(),
                            allocArrayOf("logits".cstr.getPointer(this)), 1.convert(), outputs.ptr,
                        ),
                    )
                    val output = outputs.value ?: error("ONNX Runtime: nessun output")
                    try {
                        val shapeInfo: CPointer<OrtTensorTypeAndShapeInfo> = created { ort.GetTensorTypeAndShape!!(output, it) }
                        val count = try {
                            val n = alloc<ULongVar>()
                            checkOrt(ort.GetTensorShapeElementCount!!(shapeInfo, n.ptr))
                            n.value.toInt()
                        } finally {
                            ort.ReleaseTensorTypeAndShapeInfo!!(shapeInfo)
                        }
                        val data = alloc<COpaquePointerVar>()
                        checkOrt(ort.GetTensorMutableData!!(output, data.ptr))
                        val floats = data.value!!.reinterpret<FloatVar>()
                        FloatArray(count) { floats[it] }
                    } finally {
                        ort.ReleaseValue!!(output)
                    }
                } finally {
                    ort.ReleaseValue!!(tensor)
                }
            }
        }
    }

    actual fun close() {
        if (closed) return
        closed = true
        ort.ReleaseSession!!(session)
        ort.ReleaseMemoryInfo!!(memoryInfo)
        ort.ReleaseEnv!!(env)
    }
}

/**
 * Pixel della foto per il modello: UIKit applica l'orientamento e porta il lato lungo a MODEL_IMAGE_MAX_SIDE al massimo,
 * poi Core Graphics copia i pixel in un buffer RGBA 8 bit in sRGB (le foto dell'iPhone sono in Display P3, il modello è
 * addestrato su sRGB). Il resto (lato corto a 256, ritaglio, normalizzazione) è in commonMain, come su Android.
 */
actual suspend fun modelImage(source: PickedImage): RgbImage = withContext(Dispatchers.Default) {
    val original = UIImage.imageWithData(source.data) ?: error("foto non leggibile")
    val (w0, h0) = original.size.useContents { width to height }
    if (w0 <= 0.0 || h0 <= 0.0) error("foto non leggibile")
    val ratio = min(1.0, MODEL_IMAGE_MAX_SIDE / max(w0, h0))
    val width = max(1, (w0 * ratio).roundToInt())
    val height = max(1, (h0 * ratio).roundToInt())

    UIGraphicsBeginImageContextWithOptions(CGSizeMake(width.toDouble(), height.toDouble()), true, 1.0)
    val upright = try {
        CGContextSetInterpolationQuality(UIGraphicsGetCurrentContext(), kCGInterpolationHigh)
        original.drawInRect(CGRectMake(0.0, 0.0, width.toDouble(), height.toDouble()))
        UIGraphicsGetImageFromCurrentImageContext()
    } finally {
        UIGraphicsEndImageContext()
    }?.CGImage ?: error("ridimensionamento non riuscito")

    val bytes = ByteArray(width * height * 4)
    val colorSpace = CGColorSpaceCreateWithName(kCGColorSpaceSRGB) ?: error("spazio colore sRGB non disponibile")
    try {
        bytes.usePinned { pinned ->
            // Byte nell'ordine R, G, B, X (alfa ignorato), con l'ordine big endian esplicito.
            val context = CGBitmapContextCreate(
                pinned.addressOf(0), width.convert(), height.convert(), 8.convert(), (width * 4).convert(), colorSpace,
                CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value or kCGBitmapByteOrder32Big,
            ) ?: error("contesto grafico non creato")
            try {
                // Stessa dimensione: copia 1:1, senza ricampionare.
                CGContextDrawImage(context, CGRectMake(0.0, 0.0, width.toDouble(), height.toDouble()), upright)
            } finally {
                CGContextRelease(context)
            }
        }
    } finally {
        CGColorSpaceRelease(colorSpace)
    }

    val pixels = IntArray(width * height) { i ->
        val r = bytes[4 * i].toInt() and 0xFF
        val g = bytes[4 * i + 1].toInt() and 0xFF
        val b = bytes[4 * i + 2].toInt() and 0xFF
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
    RgbImage(width, height, pixels)
}

/** Anteprima per Compose: i pixel ARGB in un'immagine Skia BGRA (l'ordine in memoria di un Int ARGB little endian). */
actual fun RgbImage.toImageBitmap(): ImageBitmap {
    val bytes = ByteArray(width * height * 4)
    for (i in pixels.indices) {
        val p = pixels[i]
        bytes[4 * i] = p.toByte()
        bytes[4 * i + 1] = (p shr 8).toByte()
        bytes[4 * i + 2] = (p shr 16).toByte()
        bytes[4 * i + 3] = (p ushr 24).toByte()
    }
    return Image.makeRaster(ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE), bytes, width * 4)
        .toComposeImageBitmap()
}
