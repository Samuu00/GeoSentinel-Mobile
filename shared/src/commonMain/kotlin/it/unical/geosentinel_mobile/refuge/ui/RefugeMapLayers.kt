// Livelli della mappa che disegnano i rifugi come card toccabili, o come sola icona dove la card non ci sta.
package it.unical.geosentinel_mobile.refuge.ui

import it.unical.geosentinel_mobile.core.ui.theme.isDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.refuge_cell_beds
import it.unical.geosentinel_mobile.core.ui.theme.MapLabelInkLight
import it.unical.geosentinel_mobile.core.ui.theme.MapMutedDark
import it.unical.geosentinel_mobile.core.ui.theme.MapMutedLight
import it.unical.geosentinel_mobile.trail.data.ElevationRepository
import it.unical.geosentinel_mobile.trail.ui.drawMapPlate
import org.jetbrains.compose.resources.pluralStringResource
import org.koin.compose.koinInject
import org.maplibre.compose.expressions.dsl.case
import org.maplibre.compose.expressions.dsl.switch
import org.maplibre.compose.util.DpPadding
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import it.unical.geosentinel_mobile.core.ui.theme.MapLabelInkDark
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import it.unical.geosentinel_mobile.api.model.RefugeResponse
import it.unical.geosentinel_mobile.core.location.toGeoPoint
import it.unical.geosentinel_mobile.core.location.toPosition
import it.unical.geosentinel_mobile.core.ui.theme.MarkerRefuge
import it.unical.geosentinel_mobile.trail.ui.fadeInFrom
import it.unical.geosentinel_mobile.trail.ui.idClickHandler
import it.unical.geosentinel_mobile.trail.ui.rememberBadge
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.feature
import org.maplibre.compose.expressions.dsl.image
import org.maplibre.compose.expressions.dsl.interpolate
import org.maplibre.compose.expressions.dsl.linear
import org.maplibre.compose.expressions.dsl.zoom
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.util.MaplibreComposable
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.Point

/**
 * Disegna i rifugi sulla mappa come card con la casa, il nome e sotto quota e posti letto; dove una card non trova spazio
 * resta la sola placchetta con la casa, e avvicinandosi la card compare. Vetro scuro nel tema scuro, chiaro in quello
 * chiaro. Toccare un rifugio chiama [onRefugeClick] con il suo id.
 */
@Composable
@MaplibreComposable
fun RefugeMarkers(refuges: List<RefugeResponse>, onRefugeClick: (String) -> Unit) {
    val features = remember(refuges) {
        refuges.map { refuge ->
            Feature(geometry = Point(refuge.location.toGeoPoint().toPosition()), properties = buildJsonObject { put("id", refuge.id) })
        }
    }
    val source = rememberGeoJsonSource(GeoJsonData.Features(FeatureCollection(features)))
    val onClick = remember(onRefugeClick) { idClickHandler(onRefugeClick) }
    val dark = isDarkTheme()
    val ink = if (dark) MapLabelInkDark else MarkerRefuge
    val badge = rememberBadge(Icons.Filled.Home, ink)
    val from = RefugeMapViewModel.MinZoom
    // Collisioni attive in tutti e due i livelli. I rifugi sono disegnati dopo i POI, quindi hanno la precedenza; e le card
    // l'hanno sulle placchette, che così restano solo dove la card non è entrata.
    SymbolLayer(
        id = "rifugi",
        source = source,
        minZoom = from.toFloat(),
        iconImage = image(badge, DpSize(34.dp, 34.dp)),
        iconSize = interpolate(linear(), zoom(), from to const(0.8f), 13 to const(1f)),
        iconOpacity = fadeInFrom(from),
        onClick = onClick,
        hitPadding = 6.dp,
    )
    if (refuges.isEmpty()) return
    val cards = rememberCards(refuges, dark)
    SymbolLayer(
        id = "rifugi-card",
        source = source,
        minZoom = from.toFloat(),
        iconImage = switch(
            feature["id"],
            *cards.map { (id, card) -> case(id, image(card, card.size)) }.toTypedArray(),
            fallback = image(badge, DpSize(34.dp, 34.dp)),
        ),
        iconPadding = const(DpPadding(4.dp, 4.dp, 4.dp, 4.dp)),
        iconOpacity = fadeInFrom(from),
        onClick = onClick,
    )
}

/** Larghezza massima del nome in una card: oltre si tronca. */
private val CardTextWidth = 148.dp

/** Le card dei rifugi, per id. Quella di un rifugio si ridisegna solo se cambiano i suoi dati o il tema. */
@Composable
private fun rememberCards(refuges: List<RefugeResponse>, dark: Boolean): Map<String, CardPainter> {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val house = rememberVectorPainter(Icons.Filled.Home)
    val density = LocalDensity.current
    val type = MaterialTheme.typography
    // I rifugi importati non hanno la quota: si ricava dai dati di elevazione, come nella pagina del rifugio. Si aspettano
    // tutte, così le card si ridisegnano una volta sola.
    val elevation = koinInject<ElevationRepository>()
    val altitudes by produceState(emptyMap<String, Int>(), refuges) {
        value = refuges.mapNotNull { refuge -> (refuge.altitudeM ?: value[refuge.id] ?: elevation.metersAt(refuge.location.toGeoPoint()))?.let { refuge.id to it } }.toMap()
    }
    return refuges.associate { refuge ->
        val beds = pluralStringResource(Res.plurals.refuge_cell_beds, refuge.capacity, refuge.capacity)
        val details = listOfNotNull((refuge.altitudeM ?: altitudes[refuge.id])?.let { "${formatThousands(it)} m" }, beds).joinToString(" · ")
        refuge.id to remember(refuge.name, details, dark, density, type) {
            // Oltre 1,3 volte il testo coprirebbe la mappa: nome e dati si leggono grandi nella pagina del rifugio.
            val capped = Density(density.density, density.fontScale.coerceAtMost(1.3f))
            fun line(text: String, style: TextStyle, color: Color) = measurer.measure(
                text, style.copy(color = color), TextOverflow.Ellipsis, maxLines = 1, softWrap = false,
                constraints = Constraints(maxWidth = with(capped) { CardTextWidth.roundToPx() }), density = capped,
            )
            CardPainter(
                house,
                name = line(refuge.name, type.labelMedium.copy(fontWeight = FontWeight.SemiBold), if (dark) MapLabelInkDark else MapLabelInkLight),
                details = line(details, type.labelSmall.copy(fontWeight = FontWeight.Normal), if (dark) MapMutedDark else MapMutedLight),
                dark = dark,
                density = density,
            )
        }
    }
}

/** Card di un rifugio: casa a sinistra, nome e dati su due righe allineate. */
private class CardPainter(
    private val house: Painter,
    private val name: TextLayoutResult,
    private val details: TextLayoutResult,
    private val dark: Boolean,
    density: Density,
) : Painter() {
    val size: DpSize = with(density) {
        DpSize(maxOf(name.size.width, details.size.width).toDp() + TextStart + 12.dp, (name.size.height + details.size.height).toDp() + 13.dp)
    }
    override val intrinsicSize: Size get() = Size.Unspecified

    override fun DrawScope.onDraw() {
        drawMapPlate(dark, corner = 10.dp.toPx())
        val icon = 20.dp.toPx()
        translate(9.dp.toPx(), (size.height - 1.dp.toPx() - icon) / 2) {
            with(house) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(if (dark) MapLabelInkDark else MarkerRefuge)) }
        }
        val top = 6.dp.toPx()
        drawText(name, topLeft = Offset(TextStart.toPx(), top))
        drawText(details, topLeft = Offset(TextStart.toPx(), top + name.size.height))
    }
}

/** Dove comincia il testo della card, dopo la casa. */
private val TextStart = 36.dp
