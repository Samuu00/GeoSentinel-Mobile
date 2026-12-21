// Meteo: categorie dei codici WMO, giorni mostrati, e repository contro il backend finto (dati, 404, offline).
package it.unical.geosentinel_mobile.weather

import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.weather_today
import geosentinel_mobile.shared.generated.resources.weather_tomorrow
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import it.unical.geosentinel_mobile.api.model.TrailWeatherRiskResponse
import it.unical.geosentinel_mobile.api.model.WeatherRiskDayResponse.Level
import it.unical.geosentinel_mobile.api.model.WeatherRiskDayResponse.Reasons
import it.unical.geosentinel_mobile.core.location.GeoPoint
import it.unical.geosentinel_mobile.core.session.FakeBackend
import it.unical.geosentinel_mobile.core.session.TEST_BASE_URL
import it.unical.geosentinel_mobile.core.session.sessionWith
import it.unical.geosentinel_mobile.weather.data.WeatherRepository
import it.unical.geosentinel_mobile.weather.ui.Sky
import it.unical.geosentinel_mobile.weather.ui.label
import it.unical.geosentinel_mobile.weather.ui.shownDays
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherTest {
    private val backend = FakeBackend()
    /** Coordinate chieste, nell'ordine. */
    private val asked = mutableListOf<Pair<String?, String?>>()
    /** Risposta della rotta: null = 404. */
    private var body: String? = LOCAL

    private suspend fun TestScope.repository(): WeatherRepository {
        backend.extraRoutes = { request, _ ->
            if ("/weather" !in request.url.encodedPath) null else {
                asked += request.url.parameters["lat"] to request.url.parameters["lon"]
                body?.let { respond(it, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
            }
        }
        val (_, client) = sessionWith(backend)
        return WeatherRepository({ client }, TEST_BASE_URL)
    }

    @Test
    fun `ogni codice WMO ha la sua categoria e uno sconosciuto nessuna`() {
        assertEquals(Sky.CLEAR, Sky.of(0))
        assertEquals(Sky.CLOUDY, Sky.of(3))
        assertEquals(Sky.FOG, Sky.of(48))
        assertEquals(Sky.RAIN, Sky.of(61))
        assertEquals(Sky.SNOW, Sky.of(75))
        assertEquals(Sky.RAIN, Sky.of(82))
        assertEquals(Sky.SNOW, Sky.of(86))
        assertEquals(Sky.THUNDERSTORM, Sky.of(95))
        assertNull(Sky.of(42))
    }

    @Test
    fun `il rischio del sentiero mostra solo oggi e domani con un livello conosciuto`() = runTest {
        body = RISK
        val risk: TrailWeatherRiskResponse = repository().trailRisk("t1").getOrThrow()

        val days = risk.shownDays(LocalDate(2026, 12, 21))
        assertEquals(listOf(Res.string.weather_today, Res.string.weather_tomorrow), days.map { it.first })
        assertEquals(listOf(Level.HIGH, Level.LOW), days.map { it.second.level })
        assertEquals(listOf(Reasons.WIND, Reasons.unknown_default_open_api), days.first().second.reasons)
        assertNull(Reasons.unknown_default_open_api.label(), "un motivo nuovo non si mostra e non fa cadere l'app")
        // Passata la mezzanotte il giorno prima sparisce, e il livello sconosciuto del 23 non compare.
        assertEquals(listOf(Res.string.weather_today), risk.shownDays(LocalDate(2026, 12, 22)).map { it.first })
    }

    @Test
    fun `la zona parte dal parco poi segue la posizione arrotondata`() = runTest {
        val weather = repository()
        backgroundScope.launch { weather.follow() }
        runCurrent()
        assertNotNull(weather.local.value)

        weather.moveTo(GeoPoint(lat = 39.3123, lon = 16.4187))
        runCurrent()
        assertEquals("39.3" to "16.4", asked.last(), "la posizione precisa non parte")
        val count = asked.size
        weather.moveTo(GeoPoint(lat = 39.3001, lon = 16.4301))
        runCurrent()
        assertEquals(count, asked.size, "stessa cella, nessuna richiesta")
    }

    @Test
    fun `senza dati o senza rete il meteo sparisce e poi torna`() = runTest {
        val weather = repository()
        backgroundScope.launch { weather.follow() }
        runCurrent()
        assertNotNull(weather.local.value)

        body = null
        advanceTimeBy(16.minutes)
        runCurrent()
        assertNull(weather.local.value)

        body = LOCAL
        advanceTimeBy(16.minutes)
        runCurrent()
        assertEquals(4.4, weather.local.value?.temperature)

        backend.offline = true
        advanceTimeBy(17.minutes)
        runCurrent()
        assertNull(weather.local.value)
        assertTrue(weather.trailRisk("t1").isFailure)
    }

    private companion object {
        const val LOCAL = """{"computedAt":"2026-12-21T20:00:00Z","time":"2026-12-21T21:00","temperature":4.4,"windSpeed":12.0,"windGust":20.0,"snowfall":0.0,"weatherCode":3}"""
        const val RISK = """{"computedAt":"2026-12-21T20:00:00Z","days":[
            {"date":"2026-12-22","level":"LOW","reasons":[]},
            {"date":"2026-12-21","level":"HIGH","reasons":["WIND","METEORITE"]},
            {"date":"2026-12-23","level":"BOH","reasons":[]}]}"""
    }
}
