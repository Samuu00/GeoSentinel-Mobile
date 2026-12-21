// Meteo della zona e rischio meteo sui sentieri. I dati li prepara ogni ora il worker del backend da Open-Meteo.
package it.unical.geosentinel_mobile.weather.data

import io.ktor.client.HttpClient
import it.unical.geosentinel_mobile.api.WeatherApi
import it.unical.geosentinel_mobile.api.model.LocalWeatherResponse
import it.unical.geosentinel_mobile.api.model.TrailWeatherRiskResponse
import it.unical.geosentinel_mobile.core.location.GeoPoint
import it.unical.geosentinel_mobile.core.network.ApiError
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.network.apiCall
import it.unical.geosentinel_mobile.core.network.safely
import it.unical.geosentinel_mobile.trail.ui.DefaultArea
import kotlin.math.round
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest

/**
 * Repository del meteo. Niente cache su disco: in montagna una previsione vecchia può ingannare, quindi senza rete o
 * senza dati recenti (404) il meteo semplicemente non c'è.
 */
class WeatherRepository(httpClient: () -> HttpClient, apiBaseUrl: String) {
    private val api by lazy { WeatherApi(apiBaseUrl, httpClient()) }

    private val place = MutableStateFlow(DefaultArea.toCell())
    private val _local = MutableStateFlow<LocalWeatherResponse?>(null)

    /** Meteo dell'ora in corso nella zona, null se non disponibile. */
    val local: StateFlow<LocalWeatherResponse?> = _local.asStateFlow()

    /** Sposta la zona nella posizione [at] dell'utente; finché non è nota vale l'area predefinita. */
    fun moveTo(at: GeoPoint) {
        place.value = at.toCell()
    }

    /** Tiene aggiornato [local] finché la coroutine è attiva: dura quanto l'app in primo piano. */
    suspend fun follow(): Nothing = place.collectLatest { at ->
        while (true) {
            val result = safely { apiCall { api.getLocalWeather(at.lat, at.lon) } }
            _local.value = result.getOrNull()
            val noData = (result.exceptionOrNull() as? ApiException)?.error is ApiError.NotFound
            delay(if (result.isSuccess || noData) RefreshEvery else RetryEvery)
        }
    }

    /** Rischio meteo di oggi e domani sul sentiero [trailId]. */
    suspend fun trailRisk(trailId: String): Result<TrailWeatherRiskResponse> = safely { apiCall { api.getTrailWeatherRisk(trailId) } }

    private companion object {
        /** Il worker aggiorna i dati ogni ora, ma l'ora in corso cambia a ogni ora piena. */
        val RefreshEvery = 15.minutes
        val RetryEvery = 1.minutes
    }
}

/**
 * Arrotonda al decimo di grado (circa 10 km), la misura delle celle del worker: al server non arriva la posizione
 * precisa e piccoli spostamenti non fanno ripartire la richiesta.
 */
internal fun GeoPoint.toCell() = GeoPoint(lat = round(lat * 10) / 10, lon = round(lon * 10) / 10)
