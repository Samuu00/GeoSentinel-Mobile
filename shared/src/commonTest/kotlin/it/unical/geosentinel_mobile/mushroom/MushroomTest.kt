// Test dei funghi: corpo della creazione (privato di default), etichette di un posto, regola della stagione.
package it.unical.geosentinel_mobile.mushroom

import it.unical.geosentinel_mobile.mushroom.ui.danger
import it.unical.geosentinel_mobile.api.model.CreateSpotRequest
import it.unical.geosentinel_mobile.api.model.GeoPointDto
import it.unical.geosentinel_mobile.api.model.SpeciesResponse
import it.unical.geosentinel_mobile.api.model.SpotResponse
import it.unical.geosentinel_mobile.core.location.GeoPoint
import it.unical.geosentinel_mobile.mushroom.data.inSeason
import it.unical.geosentinel_mobile.mushroom.data.spotRequest
import it.unical.geosentinel_mobile.mushroom.ui.SpotBadge
import it.unical.geosentinel_mobile.mushroom.ui.spotBadges
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class MushroomTest {
    private val day = LocalDate(2026, 10, 3)

    @Test
    fun switchOffSendsPrivateAndBlankNoteIsDropped() {
        val body = Json.encodeToString(CreateSpotRequest.serializer(), spotRequest(GeoPoint(39.3, 16.5), null, day, "   ", public = false))
        assertTrue("\"visibility\":\"PRIVATE\"" in body, body)
        assertFalse("note" in body, body)
        val public = spotRequest(GeoPoint(39.3, 16.5), "boletus-edulis", day, " sotto il faggio ", public = true)
        assertEquals(CreateSpotRequest.Visibility.PUBLIC, public.visibility)
        assertEquals("sotto il faggio", public.note)
    }

    @Test
    fun hiddenSpotShowsParkLabelToOwnerEvenWhenPublicAgain() {
        val hiddenPrivate = spot(SpotResponse.Visibility.PRIVATE, hidden = true)
        assertEquals(listOf(SpotBadge.PRIVATE, SpotBadge.HIDDEN_BY_PARK), spotBadges(hiddenPrivate))
        assertEquals(listOf(SpotBadge.PUBLIC, SpotBadge.HIDDEN_BY_PARK), spotBadges(hiddenPrivate.copy(visibility = SpotResponse.Visibility.PUBLIC)))
        assertEquals(listOf(SpotBadge.PUBLIC), spotBadges(spot(SpotResponse.Visibility.PUBLIC, hidden = false)))
    }

    @Test
    fun seasonWrapsAroundTheYearAndAltitudeCountsOnlyWhenKnown() {
        val autumn = species("hygrophorus-russula", 9, 1)
        val summer = species("boletus-aereus", 5, 8, altitudeMin = 0, altitudeMax = 800)
        val catalog = listOf(autumn, summer)
        assertEquals(listOf(autumn), catalog.inSeason(1, null))
        assertEquals(listOf(autumn), catalog.inSeason(12, null))
        assertEquals(listOf(summer), catalog.inSeason(7, 500))
        assertEquals(emptyList(), catalog.inSeason(7, 1500))
        assertEquals(listOf(summer), catalog.inSeason(7, null))
    }

    private fun spot(visibility: SpotResponse.Visibility, hidden: Boolean) = SpotResponse(
        createdAt = Instant.parse("2026-10-03T10:00:00Z"),
        foundOn = day,
        hidden = hidden,
        id = "s1",
        location = GeoPointDto(lat = 39.3, lon = 16.5),
        mine = true,
        visibility = visibility,
    )

    @Test
    fun `le specie pericolose vengono prima`() {
        val order = SpeciesResponse.Edibility.entries.sortedBy { it.danger() }.take(2)
        assertEquals(listOf(SpeciesResponse.Edibility.DEADLY, SpeciesResponse.Edibility.TOXIC), order)
    }

    private fun species(code: String, from: Int, to: Int, altitudeMin: Int? = null, altitudeMax: Int? = null) = SpeciesResponse(
        code = code,
        commonNameIt = code,
        edibility = SpeciesResponse.Edibility.EDIBLE,
        lookalikeCodes = emptyList(),
        scientificName = code,
        seasonFromMonth = from,
        seasonToMonth = to,
        source = "test",
        altitudeMinM = altitudeMin,
        altitudeMaxM = altitudeMax,
    )
}
