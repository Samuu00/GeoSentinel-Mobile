// Livello della mappa MapLibre che disegna i pericoli come triangoli colorati per gravità.
package it.unical.geosentinel_mobile.hazard.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import it.unical.geosentinel_mobile.core.ui.theme.MapMutedLight
import it.unical.geosentinel_mobile.trail.ui.rememberBadge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import it.unical.geosentinel_mobile.api.model.HazardResponse
import it.unical.geosentinel_mobile.core.location.toGeoPoint
import it.unical.geosentinel_mobile.core.location.toPosition
import it.unical.geosentinel_mobile.core.ui.theme.EmergencyRed
import it.unical.geosentinel_mobile.core.ui.theme.TrailWarning
import it.unical.geosentinel_mobile.trail.ui.FadeZoom
import it.unical.geosentinel_mobile.trail.ui.idClickHandler
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.maplibre.compose.expressions.dsl.case
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.feature
import org.maplibre.compose.expressions.dsl.image
import org.maplibre.compose.expressions.dsl.interpolate
import org.maplibre.compose.expressions.dsl.linear
import org.maplibre.compose.expressions.dsl.switch
import org.maplibre.compose.expressions.dsl.zoom
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.util.MaplibreComposable
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.Point

/** Dimensione del segnaposto di un pericolo. */
private val HazardBadge = DpSize(34.dp, 34.dp)

/**
 * Disegna i pericoli [hazards] sulla mappa come placchette con il triangolo, colorate in base alla gravità come nella lista:
 * piena e rossa solo per `CRITICAL`, triangolo arancio per `HIGH` e grigio per le altre. Il colore non è l'unica
 * informazione: card e lista riportano la gravità a parole. Le proprie segnalazioni ancora in verifica sono attenuate.
 * Il tocco su un triangolo chiama [onHazardClick] con l'id del pericolo.
 */
@Composable
@MaplibreComposable
fun HazardMarkers(hazards: List<HazardResponse>, mapIsDark: Boolean, onHazardClick: (String) -> Unit) {
    val features = remember(hazards) {
        hazards.map { hazard ->
            Feature(
                geometry = Point(hazard.location.toGeoPoint().toPosition()),
                properties = buildJsonObject {
                    put("id", hazard.id)
                    put("severity", hazard.severity.value)
                    put("status", hazard.status.value)
                },
            )
        }
    }
    val source = rememberGeoJsonSource(GeoJsonData.Features(FeatureCollection(features)))
    val onClick = remember(onHazardClick) { idClickHandler(onHazardClick) }
    val critical = rememberBadge(Icons.Filled.Warning, EmergencyRed, solid = true)
    val high = rememberBadge(Icons.Filled.Warning, TrailWarning)
    val other = rememberBadge(Icons.Filled.Warning, MapMutedLight)
    val from = HazardMapViewModel.MinZoom
    SymbolLayer(
        id = "pericoli",
        source = source,
        minZoom = from.toFloat(),
        // Triangoli più piccoli da lontano: restano tutti visibili (un pericolo non va mai nascosto), ma si
        // sovrappongono meno.
        iconSize = interpolate(linear(), zoom(), from to const(0.6f), 13 to const(1f)),
        iconImage = switch(
            feature["severity"],
            case(HazardResponse.Severity.CRITICAL.value, image(critical, HazardBadge)),
            case(HazardResponse.Severity.HIGH.value, image(high, HazardBadge)),
            fallback = image(other, HazardBadge),
        ),
        // Opacità: tutti i triangoli compaiono in dissolvenza oltre la soglia di zoom; le proprie segnalazioni ancora in
        // verifica restano attenuate a metà (la card lo dice a parole).
        iconOpacity = interpolate(
            linear(),
            zoom(),
            from to const(0f),
            from + FadeZoom to switch(feature["status"], case(HazardResponse.Status.SUBMITTED.value, const(0.5f)), fallback = const(1f)),
        ),
        // Collisioni disattivate: i pericoli sono pochi (il server ne restituisce al massimo 50) e uno nascosto da
        // un'etichetta sarebbe un problema di sicurezza.
        iconAllowOverlap = const(true),
        iconIgnorePlacement = const(true),
        onClick = onClick,
    )
}
