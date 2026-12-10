// Modello di riconoscimento dei funghi salvato sul telefono (M16). Si chiede al backend la versione attiva
// (`GET /mushroom-models/current`), si scarica il file dall'URL firmato solo quando la versione cambia e lo si usa solo
// se lo SHA-256 torna. Il modello e le sue schede restano nella cartella dei dati: il riconoscimento funziona offline.
package it.unical.geosentinel_mobile.mushroom.data

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.isSuccess
import it.unical.geosentinel_mobile.api.MushroomModelsApi
import it.unical.geosentinel_mobile.api.model.CurrentModelResponse
import it.unical.geosentinel_mobile.core.network.ApiError
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.network.apiCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM

/** Dimensione massima accettata del file del modello, come nel backend. */
const val MAX_MODEL_BYTES = 50L * 1024 * 1024

/** Attesa massima per sapere dal server quale modello è attivo. */
private const val METADATA_TIMEOUT_MS = 12_000L

/** Nome della cartella del modello dentro la cartella dei dati (esclusa dal backup: si riscarica). */
const val MODEL_DIR_NAME = "mushroom-model"

/** Versione accettata nel nome del file: la stessa regola del backend, così non diventa mai un percorso. */
private val VERSION = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,39}$")

/** Modello pronto: le sue schede e il percorso del file verificato. */
data class InstalledModel(val info: CurrentModelResponse, val path: String)

/** Il file scaricato non è quello annunciato dal backend (dimensione o impronta diverse): non si usa. */
class ModelIntegrityException(message: String) : Exception(message)

/**
 * Repository del modello.
 *
 * @param storageClient client senza bearer per l'URL firmato di MinIO (come le foto)
 * @param filesDir cartella dei dati dell'app
 */
class MushroomModelRepository(
    httpClient: () -> HttpClient,
    apiBaseUrl: String,
    storageClient: () -> HttpClient,
    filesDir: String,
    private val fs: FileSystem = FileSystem.SYSTEM,
) {
    private val api by lazy { MushroomModelsApi(apiBaseUrl, httpClient()) }
    private val storage by lazy(storageClient)
    private val dir: Path = "$filesDir/$MODEL_DIR_NAME".toPath()
    private val metaPath = dir / "current.json"
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()

    /** Il modello salvato, se c'è e il file ha ancora l'impronta annunciata; altrimenti `null`. */
    suspend fun installed(): InstalledModel? = withContext(Dispatchers.IO) { lock.withLock { readInstalled() } }

    /**
     * Allinea il modello salvato a quello attivo sul server. Con la stessa versione non scarica niente; se il server
     * non ha un modello attivo (404) o non risponde, resta quello salvato (il riconoscimento serve anche offline).
     *
     * @return il modello da usare, `null` se non ce n'è nessuno
     */
    suspend fun update(): Result<InstalledModel?> = withContext(Dispatchers.IO) {
        lock.withLock {
            val saved = readInstalled()
            // Tetto ai tentativi automatici del client: offline o col server spento si risponde in pochi secondi.
            val current = (withTimeoutOrNull(METADATA_TIMEOUT_MS) { apiCall { api.getCurrentMushroomModel() } }
                ?: Result.failure(ApiException(ApiError.Network))).getOrElse { e ->
                val notFound = (e as? ApiException)?.error is ApiError.NotFound
                return@withLock if (saved != null || notFound) Result.success(saved) else Result.failure(e)
            }
            if (saved != null && saved.info.version == current.version && saved.info.sha256 == current.sha256) {
                return@withLock Result.success(saved)
            }
            // Se la versione nuova non si scarica o non si verifica, resta quella vecchia (già verificata).
            runCatching { download(current) }.recoverCatching { e -> saved ?: throw e }
        }
    }

    /** Scarica, verifica e installa [current], poi cancella le versioni vecchie. */
    private suspend fun download(current: CurrentModelResponse): InstalledModel {
        if (!VERSION.matches(current.version)) throw ModelIntegrityException("versione non valida")
        if (current.sizeBytes !in 1..MAX_MODEL_BYTES) throw ModelIntegrityException("dimensione non valida")
        val response = storage.get(current.modelUrl)
        if (!response.status.isSuccess()) throw ApiException(ApiError.Network)
        val bytes = response.bodyAsBytes()
        if (bytes.size.toLong() != current.sizeBytes) throw ModelIntegrityException("dimensione diversa da quella annunciata")
        if (bytes.toByteString().sha256().hex() != current.sha256.lowercase()) throw ModelIntegrityException("SHA-256 diverso")

        fs.createDirectories(dir)
        val file = dir / "${current.version}.onnx"
        writeAtomically(file) { fs.write(it) { write(bytes) } }
        // La modelUrl scade dopo 15 minuti: non serve salvarla.
        val meta = json.encodeToString(CurrentModelResponse.serializer(), current.copy(modelUrl = ""))
        writeAtomically(metaPath) { fs.write(it) { writeUtf8(meta) } }
        fs.list(dir).filter { it.name.endsWith(".onnx") && it != file }.forEach { fs.delete(it) }
        return InstalledModel(current, file.toString())
    }

    /** Scrive su un file temporaneo e poi lo sposta: un'interruzione non lascia mai un file a metà. */
    private fun writeAtomically(target: Path, write: (Path) -> Unit) {
        val tmp = target.parent!! / "${target.name}.tmp"
        write(tmp)
        fs.atomicMove(tmp, target)
    }

    private fun readInstalled(): InstalledModel? = runCatching {
        if (!fs.exists(metaPath)) return null
        val info = json.decodeFromString(CurrentModelResponse.serializer(), fs.read(metaPath) { readUtf8() })
        if (!VERSION.matches(info.version)) return null
        val file = dir / "${info.version}.onnx"
        if (!fs.exists(file)) return null
        // Il file si rilegge a ogni apertura (9 MB): un file rovinato o cambiato non arriva mai al runtime.
        val sha = fs.read(file) { readByteString() }.sha256().hex()
        if (sha != info.sha256.lowercase()) return null
        InstalledModel(info, file.toString())
    }.getOrNull()
}
