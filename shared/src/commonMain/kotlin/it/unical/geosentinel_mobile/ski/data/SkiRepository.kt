// Accesso agli impianti sciistici: API del backend e cache Room. Le letture sono pubbliche, anche per l'ospite; le
// modifiche sono del gestore e mandano in If-Match la versione letta nel corpo della risposta.
package it.unical.geosentinel_mobile.ski.data

import io.ktor.client.HttpClient
import io.ktor.http.encodeURLPathPart
import it.unical.geosentinel_mobile.api.SkiResortsApi
import it.unical.geosentinel_mobile.api.model.SkiResortOverrideRequest
import it.unical.geosentinel_mobile.api.model.SkiResortResponse
import it.unical.geosentinel_mobile.api.model.UpdateSkiResortSettingsRequest
import it.unical.geosentinel_mobile.core.location.GeoBounds
import it.unical.geosentinel_mobile.core.network.ApiError
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.network.Conditional
import it.unical.geosentinel_mobile.core.network.apiCall
import it.unical.geosentinel_mobile.core.network.conditionalGet
import it.unical.geosentinel_mobile.core.network.safely
import it.unical.geosentinel_mobile.ski.data.local.SkiResortDao
import it.unical.geosentinel_mobile.ski.data.local.SkiResortEntity
import it.unical.geosentinel_mobile.trail.data.Cached
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Instant

/** Raggio e risultati massimi della ricerca, secondo il server. */
const val MAX_SKI_RADIUS_METERS = 50_000.0
const val MAX_NEARBY_SKI_RESORTS = 50

/**
 * Repository degli impianti sciistici.
 *
 * @param now orologio iniettabile per i test.
 */
class SkiRepository(
    httpClient: () -> HttpClient,
    apiBaseUrl: String,
    private val dao: SkiResortDao,
    private val now: () -> Instant = { Clock.System.now() },
) {
    private val client by lazy(httpClient)
    private val baseUrl = apiBaseUrl.trimEnd('/')
    private val api by lazy { SkiResortsApi(apiBaseUrl, client) }
    private val json = Json { ignoreUnknownKeys = true }

    /** Osserva gli impianti della cache in [bounds]. */
    fun observeIn(bounds: GeoBounds): Flow<List<SkiResortResponse>> =
        dao.observeInBox(bounds.minLon, bounds.minLat, bounds.maxLon, bounds.maxLat).map { rows -> rows.mapNotNull { it.decode() } }

    /**
     * Scarica gli impianti di [area] e li salva. Restituisce true se la risposta era completa: allora quelli che il
     * server non ha più spariscono anche dalla cache.
     */
    suspend fun refreshIn(area: GeoBounds): Result<Boolean> = safely {
        val radius = area.radiusMeters
        apiCall {
            api.listNearbySkiResorts(lon = area.center.lon, lat = area.center.lat, radius = radius.coerceIn(1.0, MAX_SKI_RADIUS_METERS), limit = MAX_NEARBY_SKI_RESORTS)
        }.map { list ->
            val complete = list.size < MAX_NEARBY_SKI_RESORTS && radius <= MAX_SKI_RADIUS_METERS
            val rows = list.map { it.toEntity() }
            // Anche con una risposta parziale le righe salvate cambiano, quindi gli ETag si tolgono lo stesso.
            if (complete) dao.replaceInBox(area.minLon, area.minLat, area.maxLon, area.maxLat, rows) else rows.forEach { dao.save(it, etag = null) }
            complete
        }
    }

    /** Osserva l'impianto [id] con l'ora dell'ultima conferma; null se non è in cache. */
    fun observe(id: String): Flow<Cached<SkiResortResponse>?> =
        dao.observe(id).map { row -> row?.decode()?.let { Cached(it, row.updatedAt) } }

    /** Aggiorna l'impianto [id] con una GET condizionale; con 404 lo toglie dalla cache. */
    suspend fun refresh(id: String): Result<Unit> = safely {
        val etag = if (dao.exists(id)) dao.etagOf(SkiResortDao.etagKey(id)) else null
        val result = client.conditionalGet<SkiResortResponse>("$baseUrl/api/v1/ski-resorts/${id.encodeURLPathPart()}", etag)
        if ((result.exceptionOrNull() as? ApiException)?.error is ApiError.NotFound) dao.forget(id)
        result.map { response ->
            when (response) {
                is Conditional.Modified -> dao.save(response.body.toEntity(), response.etag)
                Conditional.NotModified -> dao.touch(id, now())
            }
        }
    }

    /** Disponibilità di [days] giorni da [from], in ordine di data. Il server ne accetta al massimo 31. */
    suspend fun availability(id: String, from: LocalDate, days: Int): Result<List<SkiDay>> =
        apiCall { api.getSkiPassAvailability(id, from = from, to = from.plus(DatePeriod(days = days - 1))) }
            .map { response -> response.days.map { SkiDay(it.date, it.open, it.availablePasses) } }

    /** Sostituisce stagione, prezzo e capienza, se la versione è ancora [version]. */
    suspend fun updateSettings(id: String, version: Long, request: UpdateSkiResortSettingsRequest): Result<SkiResortResponse> =
        saving { api.updateSkiResortSettings(id, ifMatch = "\"$version\"", updateSkiResortSettingsRequest = request) }

    /** Apre o chiude l'impianto fino a [until], o torna alla stagione con due null, se la versione è ancora [version]. */
    suspend fun setOverride(id: String, version: Long, status: SkiResortOverrideRequest.Status?, until: LocalDate?): Result<SkiResortResponse> =
        saving { api.setSkiResortOverride(id, ifMatch = "\"$version\"", skiResortOverrideRequest = SkiResortOverrideRequest(status = status, until = until)) }

    /** Salva in cache la risposta di una modifica, senza ETag: quello della GET è un altro. Se la cache fallisce la modifica è comunque riuscita. */
    private suspend fun saving(call: suspend () -> it.unical.geosentinel_mobile.api.infrastructure.HttpResponse<SkiResortResponse>): Result<SkiResortResponse> =
        safely { apiCall(call) }.onSuccess { resort -> safely { Result.success(dao.save(resort.toEntity(), etag = null)) } }

    private fun SkiResortResponse.toEntity() =
        SkiResortEntity(id, json.encodeToString(SkiResortResponse.serializer(), this), location.lat, location.lon, now())

    /** Una riga illeggibile (scritta da un'altra versione dell'app) si salta: la rete la riscriverà. */
    private fun SkiResortEntity.decode(): SkiResortResponse? = runCatching { this@SkiRepository.json.decodeFromString(SkiResortResponse.serializer(), json) }.getOrNull()
}
