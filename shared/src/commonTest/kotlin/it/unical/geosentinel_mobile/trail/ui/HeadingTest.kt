// Soglia della bussola: il fascio della posizione si muove solo se il telefono gira davvero.
package it.unical.geosentinel_mobile.trail.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.maplibre.spatialk.units.Bearing
import org.maplibre.spatialk.units.extensions.degrees

class HeadingTest {
    @Test
    fun `le oscillazioni piccole si ignorano anche a cavallo del nord`() {
        assertFalse(turnedEnough(Bearing.North, Bearing.North + 1.degrees))
        assertFalse(turnedEnough(Bearing.North - 1.degrees, Bearing.North + 1.degrees))
        assertTrue(turnedEnough(Bearing.North - 2.degrees, Bearing.North + 2.degrees))
        assertTrue(turnedEnough(Bearing.East, Bearing.North))
    }
}
