// Livelli della mappa per gli impianti sciistici: l'area con un contorno leggero da vicino e un bollino toccabile.
package it.unical.geosentinel_mobile.ski.ui

import it.unical.geosentinel_mobile.trail.ui.mapLabelInk
import it.unical.geosentinel_mobile.trail.ui.mapLabelHalo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import it.unical.geosentinel_mobile.api.model.GeoJsonPolygon
import it.unical.geosentinel_mobile.api.model.SkiResortResponse
import it.unical.geosentinel_mobile.core.location.toGeoPoint
import it.unical.geosentinel_mobile.core.location.toPosition
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.core.ui.theme.MarkerSki
import it.unical.geosentinel_mobile.trail.ui.fadeInFrom
import it.unical.geosentinel_mobile.trail.ui.idClickHandler
import it.unical.geosentinel_mobile.trail.ui.rememberBadge
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.maplibre.compose.expressions.dsl.asString
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.feature
import org.maplibre.compose.expressions.dsl.format
import org.maplibre.compose.expressions.dsl.image
import org.maplibre.compose.expressions.dsl.interpolate
import org.maplibre.compose.expressions.dsl.linear
import org.maplibre.compose.expressions.dsl.span
import org.maplibre.compose.expressions.dsl.textOffset
import org.maplibre.compose.expressions.dsl.zoom
import org.maplibre.compose.expressions.value.SymbolAnchor
import org.maplibre.compose.layers.FillLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.util.MaplibreComposable
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.Point
import org.maplibre.spatialk.geojson.Polygon
import org.maplibre.spatialk.geojson.Position

/** Zoom da cui si vede l'area. */
private const val AreaZoom = 12.0

/** Zoom da cui compare il nome sotto il bollino. */
private const val LabelZoom = 11.0

/** Anello esterno in posizioni `[lon, lat]`; null se non è un anello valido. */
private fun GeoJsonPolygon.ring(): List<Position>? = coordinates.firstOrNull()
    ?.mapNotNull { point -> if (point.size >= 2) Position(longitude = point[0], latitude = point[1]) else null }
    ?.takeIf { it.size >= 4 && it.first() == it.last() }

/** Aree degli impianti, appena colorate e con un contorno leggero. */
@Composable
@MaplibreComposable
fun SkiResortAreas(resorts: List<SkiResortResponse>) {
    val features = remember(resorts) {
        resorts.mapNotNull { it.area?.ring() }.map { Feature(geometry = Polygon(listOf(it)), properties = buildJsonObject {}) }
    }
    val source = rememberGeoJsonSource(GeoJsonData.Features(FeatureCollection(features)))
    FillLayer(
        id = "impianti-area",
        source = source,
        minZoom = AreaZoom.toFloat(),
        color = const(MarkerSki),
        opacity = interpolate(linear(), zoom(), AreaZoom to const(0f), AreaZoom + 0.6 to const(0.10f)),
    )
    LineLayer(
        id = "impianti-contorno",
        source = source,
        minZoom = AreaZoom.toFloat(),
        color = const(MarkerSki),
        width = const(1.5.dp),
        opacity = fadeInFrom(AreaZoom),
    )
}

/** Segnaposti degli impianti, nello stile dei rifugi, con il nome sotto da vicino. */
@Composable
@MaplibreComposable
fun SkiResortMarkers(resorts: List<SkiResortResponse>, mapIsDark: Boolean, onResortClick: (String) -> Unit) {
    val features = remember(resorts) {
        resorts.map { resort ->
            Feature(
                geometry = Point(resort.location.toGeoPoint().toPosition()),
                properties = buildJsonObject {
                    put("id", resort.id)
                    put("name", resort.name)
                },
            )
        }
    }
    val source = rememberGeoJsonSource(GeoJsonData.Features(FeatureCollection(features)))
    val onClick = remember(onResortClick) { idClickHandler(onResortClick) }
    val badge = rememberBadge(AppIcons.Snowflake, MarkerSki)
    val from = SkiMapViewModel.MinZoom
    SymbolLayer(
        id = "impianti",
        source = source,
        minZoom = from.toFloat(),
        iconImage = image(badge, DpSize(38.dp, 38.dp)),
        iconSize = interpolate(linear(), zoom(), from to const(0.65f), 13 to const(1f)),
        iconOpacity = fadeInFrom(from),
        // Collisioni attive, come per i rifugi.
        iconAllowOverlap = const(false),
        iconIgnorePlacement = const(false),
        onClick = onClick,
        hitPadding = 6.dp,
        textField = format(span(feature["name"].asString())),
        textFont = const(listOf("Noto Sans Bold")),
        textSize = const(12.sp),
        textColor = const(mapLabelInk(mapIsDark)),
        textHaloColor = const(mapLabelHalo(mapIsDark)),
        textHaloWidth = const(1.5.dp),
        textAnchor = const(SymbolAnchor.Top),
        textOffset = textOffset(0.em, 1.6.em),
        textMaxWidth = const(9.em),
        textOptional = const(true),
        textOpacity = fadeInFrom(LabelZoom),
    )
}
