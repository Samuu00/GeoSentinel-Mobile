// Test della logica comune del riconoscimento (M16): preparazione dell'immagine, softmax, soglia, avvisi sulle
// specie pericolose e repository del modello (download solo se la versione cambia, verifica dello SHA-256, offline).
package it.unical.geosentinel_mobile.mushroom

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.io.IOException
import it.unical.geosentinel_mobile.api.model.CurrentModelResponse
import it.unical.geosentinel_mobile.api.model.ModelClassResponse
import it.unical.geosentinel_mobile.api.model.ModelInputResponse
import it.unical.geosentinel_mobile.core.config.AppConfig
import it.unical.geosentinel_mobile.core.network.HttpClientFactory
import it.unical.geosentinel_mobile.core.session.AuthTokens
import it.unical.geosentinel_mobile.core.session.SessionRepository
import it.unical.geosentinel_mobile.mushroom.data.Confidence
import it.unical.geosentinel_mobile.mushroom.data.DangerLevel
import it.unical.geosentinel_mobile.mushroom.data.MushroomModelRepository
import it.unical.geosentinel_mobile.mushroom.data.RgbImage
import it.unical.geosentinel_mobile.mushroom.data.dangerLevel
import it.unical.geosentinel_mobile.mushroom.data.preprocess
import it.unical.geosentinel_mobile.mushroom.data.recognize
import it.unical.geosentinel_mobile.mushroom.data.resample
import it.unical.geosentinel_mobile.mushroom.data.resizeShortSide
import it.unical.geosentinel_mobile.mushroom.data.softmax
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val BASE_URL = "http://api.test"
private const val MODEL_URL = "http://storage.test/mushroom-models/v1/mushrooms-v1.onnx?sig=x"

private val INPUT = ModelInputResponse(height = 2, mean = listOf(0.5f, 0.5f, 0.5f), resize = 4, std = listOf(0.5f, 0.25f, 0.5f), width = 2)

private fun species(code: String, danger: ModelClassResponse.Danger? = null, inCatalogue: Boolean = true, lookalikes: List<String> = emptyList()) =
    ModelClassResponse(code = code, inCatalogue = inCatalogue, lookalikeCodes = lookalikes, scientificName = code, source = "fonte", danger = danger)

class MushroomRecognitionTest {

    @Test
    fun preprocessCropsCentreAndNormalisesInChwOrder() {
        // 4 × 4: il ritaglio 2 × 2 centrale va da (1,1) a (2,2). Il pixel (1,1) è rosso pieno, gli altri neri.
        val pixels = IntArray(16) { 0xFF000000.toInt() }
        pixels[1 * 4 + 1] = 0xFFFF0000.toInt()
        val out = preprocess(RgbImage(4, 4, pixels), INPUT)
        assertEquals(12, out.size)
        // Canale R: (1 - 0.5) / 0.5 = 1 per il rosso, (0 - 0.5) / 0.5 = -1 per il nero.
        assertContentEquals(floatArrayOf(1f, -1f, -1f, -1f), out.copyOfRange(0, 4))
        // Canale G con std 0.25: (0 - 0.5) / 0.25 = -2.
        assertContentEquals(floatArrayOf(-2f, -2f, -2f, -2f), out.copyOfRange(4, 8))
        assertContentEquals(floatArrayOf(-1f, -1f, -1f, -1f), out.copyOfRange(8, 12))
    }

    @Test
    fun resizeShortSideTruncatesTheLongSideLikeTorchvision() {
        val img = RgbImage(500, 375, IntArray(500 * 375) { 0xFF336699.toInt() })
        val out = resizeShortSide(img, 256)
        // int(256 * 500 / 375) = 341.
        assertEquals(341, out.width)
        assertEquals(256, out.height)
        // Un colore uniforme resta uniforme (i pesi del filtro sommano a 1).
        assertTrue(out.pixels.all { it == 0xFF336699.toInt() })
    }

    @Test
    fun resampleMatchesPil() {
        // Valori di PIL: Image.resize((2, 1), BILINEAR) di [255, 0, 255, 0] dà [146, 109] (i bordi pesano meno).
        val img = RgbImage(4, 1, intArrayOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt()))
        assertEquals(listOf(146, 109), resample(img, 2, 1).pixels.map { it and 0xFF })
    }

    @Test
    fun centreCropRoundsHalfToEvenLikePython() {
        // (5 - 2) / 2 = 1.5 → 2 con il round di Python: il ritaglio parte dalla colonna 2.
        val pixels = IntArray(5 * 2) { 0xFF000000.toInt() }
        pixels[2] = 0xFFFF0000.toInt()
        val out = preprocess(RgbImage(5, 2, pixels), INPUT)
        assertEquals(1f, out[0])
    }

    @Test
    fun softmaxIsStableAndSumsToOne() {
        val p = softmax(floatArrayOf(1000f, 1000f, 0f))
        assertTrue(abs(p.sum() - 1f) < 1e-5f)
        assertTrue(abs(p[0] - 0.5f) < 1e-5f && p[2] < 1e-6f)
    }

    @Test
    fun belowThresholdIsNotRecognisedButDeadlyIsStillReported() {
        val classes = listOf(species("a"), species("b", ModelClassResponse.Danger.DEADLY), species("c"), species("d"))
        val r = recognize(floatArrayOf(0.30f, 0.25f, 0.25f, 0.20f), classes, threshold = 0.33f)
        assertFalse(r.recognized)
        assertEquals(listOf("a", "b", "c"), r.candidates.map { it.species.code })
        assertEquals(Confidence.LOW, r.candidates.first().confidence)
        assertEquals(listOf("b"), r.deadlyAmongTop.map { it.code })
    }

    @Test
    fun deadlyLookalikeOfTheFirstIsReportedEvenOutsideTheTopThree() {
        val classes = listOf(
            species("edulis", lookalikes = listOf("phalloides", "missing")),
            species("x"), species("y"),
            species("phalloides", ModelClassResponse.Danger.DEADLY),
            species("felleus", ModelClassResponse.Danger.TOXIC),
        )
        val r = recognize(floatArrayOf(0.9f, 0.04f, 0.03f, 0.02f, 0.01f), classes, threshold = 0.33f)
        assertTrue(r.recognized)
        assertEquals(Confidence.HIGH, r.candidates.first().confidence)
        assertEquals(listOf("phalloides"), r.candidates.first().lookalikes.map { it.code })
        assertEquals(listOf("phalloides"), r.deadlyAmongTop.map { it.code })
        assertTrue(r.toxicAmongTop.isEmpty())
    }

    @Test
    fun missingDangerOnAReducedCardIsNotAssessedNeverSafe() {
        assertEquals(DangerLevel.NOT_ASSESSED, species("r", inCatalogue = false).dangerLevel())
        assertEquals(DangerLevel.NONE_REPORTED, species("c", inCatalogue = true).dangerLevel())
        assertEquals(DangerLevel.NOT_ASSESSED, species("u", ModelClassResponse.Danger.unknown_default_open_api).dangerLevel())
    }
}

/** Repository del modello con un backend e uno storage finti e una cartella temporanea vera. */
class MushroomModelRepositoryTest {
    private val fs = FileSystem.SYSTEM
    private val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "gs-model-test-${Random.nextLong().toULong()}"
    private val modelBytes = Random.nextBytes(1024)
    private var apiStatus = HttpStatusCode.OK
    private var apiOffline = false
    private var storageBytes = modelBytes
    private var downloads = 0
    private var version = "v1"

    private val noSession = object : SessionRepository {
        override suspend fun getTokens(): AuthTokens? = null
        override suspend fun refreshTokens(refreshToken: String): AuthTokens? = null
    }

    private fun current() = CurrentModelResponse(
        classes = listOf(species("a"), species("b")),
        input = INPUT,
        modelUrl = MODEL_URL,
        sha256 = modelBytes.toByteString().sha256().hex(),
        sizeBytes = modelBytes.size.toLong(),
        threshold = 0.33f,
        version = version,
    )

    private fun repository(): MushroomModelRepository {
        val api = MockEngine {
            if (apiOffline) throw IOException("rete assente")
            if (apiStatus != HttpStatusCode.OK) {
                respond("""{"status":${apiStatus.value}}""", apiStatus, headersOf(HttpHeaders.ContentType, "application/problem+json"))
            } else {
                respond(Json.encodeToString(CurrentModelResponse.serializer(), current()), headers = headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }
        val storage = MockEngine { downloads++; respond(storageBytes) }
        return MushroomModelRepository(
            httpClient = { HttpClientFactory.createHttpClient(AppConfig(BASE_URL, isDebug = false), noSession, api) },
            apiBaseUrl = BASE_URL,
            storageClient = { HttpClientFactory.createStorageClient(storage) },
            filesDir = dir.toString(),
        )
    }

    @AfterTest
    fun cleanUp() = fs.deleteRecursively(dir)

    @Test
    fun downloadsOnceAndReusesTheVerifiedFile() = runTest {
        val repo = repository()
        val first = repo.update().getOrThrow()
        assertNotNull(first)
        assertEquals("v1", first.info.version)
        assertContentEquals(modelBytes, fs.read(first.path.toPath()) { readByteArray() })
        // L'URL firmato scade: non si salva.
        assertEquals("", repository().installed()?.info?.modelUrl)
        // Stessa versione: nessun secondo download, anche da un repository nuovo (riavvio dell'app).
        assertNotNull(repository().update().getOrThrow())
        assertEquals(1, downloads)
    }

    @Test
    fun wrongHashIsRejectedAndNothingIsInstalled() = runTest {
        storageBytes = modelBytes.copyOf().also { it[0] = (it[0] + 1).toByte() }
        val repo = repository()
        assertTrue(repo.update().isFailure)
        assertNull(repo.installed())
    }

    @Test
    fun offlineKeepsTheSavedModelAndNoActiveModelIsNotAnError() = runTest {
        val repo = repository()
        repo.update().getOrThrow()
        apiOffline = true
        assertEquals("v1", repo.update().getOrThrow()?.info?.version)
        // Senza modello salvato e con 404 dal server: nessun modello, non un errore.
        fs.deleteRecursively(dir)
        apiOffline = false
        apiStatus = HttpStatusCode.NotFound
        assertNull(repo.update().getOrThrow())
        // Offline e senza modello: errore, la UI propone di riprovare.
        apiOffline = true
        assertTrue(repo.update().isFailure)
    }

    @Test
    fun newVersionReplacesTheOldFile() = runTest {
        val repo = repository()
        val old = repo.update().getOrThrow()!!
        version = "v2"
        val new = repo.update().getOrThrow()!!
        assertEquals("v2", new.info.version)
        assertFalse(fs.exists(old.path.toPath()))
        assertEquals(2, downloads)
    }

    @Test
    fun failedUpdateKeepsThePreviousVersion() = runTest {
        val repo = repository()
        repo.update().getOrThrow()
        version = "v2"
        storageBytes = ByteArray(10)
        assertEquals("v1", repo.update().getOrThrow()?.info?.version)
    }

    @Test
    fun corruptedSavedFileIsNotUsed() = runTest {
        val repo = repository()
        val installed = repo.update().getOrThrow()!!
        fs.write(installed.path.toPath()) { write(ByteArray(10)) }
        assertNull(repo.installed())
    }
}
