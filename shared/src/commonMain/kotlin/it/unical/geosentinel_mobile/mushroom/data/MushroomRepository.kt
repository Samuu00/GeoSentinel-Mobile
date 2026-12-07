// Accesso ai funghi: catalogo delle specie (pubblico, salvato in DataStore con il suo ETag per l'uso offline) e posti
// segnalati dagli utenti (solo dalla rete, mai in cache: sono dati personali e cambiano utente con il login).
package it.unical.geosentinel_mobile.mushroom.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import io.ktor.client.HttpClient
import it.unical.geosentinel_mobile.api.MushroomSpotsApi
import it.unical.geosentinel_mobile.api.model.ChangeSpotVisibilityRequest
import it.unical.geosentinel_mobile.api.model.CreateSpotRequest
import it.unical.geosentinel_mobile.api.model.GeoPointDto
import it.unical.geosentinel_mobile.api.model.PagedModelSpotPostResponse
import it.unical.geosentinel_mobile.api.model.PagedModelSpotResponse
import it.unical.geosentinel_mobile.api.model.SpeciesResponse
import it.unical.geosentinel_mobile.api.model.SpotResponse
import it.unical.geosentinel_mobile.core.location.GeoPoint
import it.unical.geosentinel_mobile.core.network.Conditional
import it.unical.geosentinel_mobile.core.network.apiCall
import it.unical.geosentinel_mobile.core.network.conditionalGet
import it.unical.geosentinel_mobile.core.network.safely
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Posti per pagina in "I miei posti". */
const val MY_SPOTS_PAGE_SIZE = 20

/** Post per pagina nella pagina di un posto. */
const val SPOT_POSTS_PAGE_SIZE = 10

/** Raggio e risultati massimi dei posti sulla mappa, secondo il server. */
const val MAX_SPOTS_RADIUS_METERS = 50_000.0
const val MAX_NEARBY_SPOTS = 50

/** Lunghezza massima della nota, come nel DDL. */
const val SPOT_NOTE_MAX = 500

/**
 * Specie in stagione nel mese [month] (1–12) alla quota [altitudeM], con la stessa regola del server
 * (`MushroomSpecies.isInSeason`): la stagione può scavalcare l'anno (settembre–gennaio) e la quota conta solo se
 * entrambe sono note. Si calcola sul telefono, così la card funziona anche offline con il catalogo salvato.
 */
fun List<SpeciesResponse>.inSeason(month: Int, altitudeM: Int?): List<SpeciesResponse> = filter { s ->
    val from = s.seasonFromMonth
    val to = s.seasonToMonth
    val inMonths = if (from <= to) month in from..to else month >= from || month <= to
    inMonths && (altitudeM == null || ((s.altitudeMinM ?: Int.MIN_VALUE) <= altitudeM && altitudeM <= (s.altitudeMaxM ?: Int.MAX_VALUE)))
}

/** Corpo della creazione: l'interruttore "Visibile a tutti" spento vuol dire `PRIVATE`; una nota vuota non si manda. */
fun spotRequest(at: GeoPoint, speciesCode: String?, foundOn: LocalDate, note: String, public: Boolean) = CreateSpotRequest(
    location = GeoPointDto(lat = at.lat, lon = at.lon),
    foundOn = foundOn,
    visibility = if (public) CreateSpotRequest.Visibility.PUBLIC else CreateSpotRequest.Visibility.PRIVATE,
    note = note.trim().ifEmpty { null },
    speciesCode = speciesCode,
)

/** Repository dei funghi. */
class MushroomRepository(
    httpClient: () -> HttpClient,
    apiBaseUrl: String,
    private val dataStore: DataStore<Preferences>,
) {
    private val client by lazy(httpClient)
    private val baseUrl = apiBaseUrl.trimEnd('/')
    private val spots by lazy { MushroomSpotsApi(apiBaseUrl, client) }
    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(SpeciesResponse.serializer())

    /** Catalogo salvato; vuoto finché non è mai arrivato. Una copia illeggibile (di un'altra versione) vale vuota. */
    val species: Flow<List<SpeciesResponse>> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs -> prefs[CATALOG]?.let { runCatching { json.decodeFromString(listSerializer, it) }.getOrNull() }.orEmpty() }

    /** Aggiorna il catalogo con una GET condizionale: con 304 resta la copia salvata. */
    suspend fun refreshSpecies(): Result<Unit> = safely {
        // L'ETag si manda solo se la copia salvata si legge: altrimenti un 304 lascerebbe il catalogo vuoto per sempre.
        val saved = dataStore.data.catch { emit(emptyPreferences()) }.first()
        val etag = saved[CATALOG_ETAG]?.takeIf { species.first().isNotEmpty() }
        client.conditionalGet<List<SpeciesResponse>>("$baseUrl/api/v1/mushrooms/species", etag).map { response ->
            // Un catalogo vuoto non sostituisce quello salvato: si perderebbero gli avvisi sulle specie mortali.
            if (response is Conditional.Modified && response.body.isNotEmpty()) {
                dataStore.edit { prefs ->
                    prefs[CATALOG] = json.encodeToString(listSerializer, response.body)
                    if (response.etag != null) prefs[CATALOG_ETAG] = response.etag else prefs.remove(CATALOG_ETAG)
                }
            }
        }
    }

    /** Posti visibili attorno a [center]: i propri, più quelli pubblici e non nascosti degli altri. */
    suspend fun nearby(center: GeoPoint, radiusMeters: Double): Result<List<SpotResponse>> =
        apiCall { spots.listNearbyMushroomSpots(lon = center.lon, lat = center.lat, radius = radiusMeters.coerceIn(1.0, MAX_SPOTS_RADIUS_METERS), limit = MAX_NEARBY_SPOTS) }

    suspend fun create(request: CreateSpotRequest): Result<SpotResponse> = apiCall { spots.createMushroomSpot(request) }

    /** Una pagina dei propri posti, dal più recente; l'id fa da spareggio come sul server. */
    suspend fun mine(page: Int): Result<PagedModelSpotResponse> =
        apiCall { spots.listMyMushroomSpots(page = page, size = MY_SPOTS_PAGE_SIZE, sort = listOf("createdAt,desc")) }

    suspend fun setPublic(id: String, public: Boolean): Result<SpotResponse> = apiCall {
        spots.changeMushroomSpotVisibility(
            id,
            ChangeSpotVisibilityRequest(if (public) ChangeSpotVisibilityRequest.Visibility.PUBLIC else ChangeSpotVisibilityRequest.Visibility.PRIVATE),
        )
    }

    suspend fun delete(id: String): Result<Unit> = apiCall { spots.deleteMushroomSpot(id) }

    /** Il posto, se l'utente lo vede (altrimenti 404). */
    suspend fun get(id: String): Result<SpotResponse> = apiCall { spots.getMushroomSpot(id) }

    /** Una pagina di post del posto (diario se privato, feed se pubblico), dal più recente. */
    suspend fun posts(id: String, page: Int): Result<PagedModelSpotPostResponse> =
        apiCall { spots.listMushroomSpotPosts(id, page = page, size = SPOT_POSTS_PAGE_SIZE, sort = listOf("createdAt,desc")) }

    /** Il gestore del parco nasconde un posto pubblico. */
    suspend fun hide(id: String): Result<SpotResponse> = apiCall { spots.hideMushroomSpot(id) }

    private companion object {
        val CATALOG = stringPreferencesKey("mushroom_species")
        val CATALOG_ETAG = stringPreferencesKey("mushroom_species_etag")
    }
}
