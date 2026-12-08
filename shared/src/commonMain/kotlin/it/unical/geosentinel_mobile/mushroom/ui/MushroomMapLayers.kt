// Posti dei funghi sulla mappa principale: i bollini, la card del posto toccato e il menu della pressione lunga.
package it.unical.geosentinel_mobile.mushroom.ui

import it.unical.geosentinel_mobile.core.ui.PrimaryPillButton
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.mushroom_badge_hidden
import geosentinel_mobile.shared.generated.resources.mushroom_badge_private
import geosentinel_mobile.shared.generated.resources.mushroom_badge_public
import geosentinel_mobile.shared.generated.resources.mushroom_found_on
import geosentinel_mobile.shared.generated.resources.mushroom_hide
import geosentinel_mobile.shared.generated.resources.mushroom_menu_add_spot
import geosentinel_mobile.shared.generated.resources.mushroom_menu_route
import geosentinel_mobile.shared.generated.resources.mushroom_open_spot
import geosentinel_mobile.shared.generated.resources.mushroom_species_unknown
import geosentinel_mobile.shared.generated.resources.poi_close
import it.unical.geosentinel_mobile.api.model.SpeciesResponse
import it.unical.geosentinel_mobile.api.model.SpotResponse
import it.unical.geosentinel_mobile.core.location.toGeoPoint
import it.unical.geosentinel_mobile.core.location.toPosition
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.core.ui.TonalPillButton
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.core.ui.islandShadow
import it.unical.geosentinel_mobile.core.ui.resolve
import it.unical.geosentinel_mobile.core.ui.theme.MarkerMushroom
import it.unical.geosentinel_mobile.trail.ui.fadeInFrom
import it.unical.geosentinel_mobile.trail.ui.idClickHandler
import it.unical.geosentinel_mobile.trail.ui.rememberBadge
import it.unical.geosentinel_mobile.trail.ui.TrailMapViewModel
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.jetbrains.compose.resources.stringResource
import org.maplibre.compose.expressions.dsl.const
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

/** Bollini dei posti. Le collisioni restano attive come per i rifugi: da lontano non coprono i sentieri. */
@Composable
@MaplibreComposable
fun MushroomSpotMarkers(spots: List<SpotResponse>, onSpotClick: (String) -> Unit) {
    val features = remember(spots) {
        spots.map { spot ->
            Feature(geometry = Point(spot.location.toGeoPoint().toPosition()), properties = buildJsonObject { put("id", spot.id) })
        }
    }
    val source = rememberGeoJsonSource(GeoJsonData.Features(FeatureCollection(features)))
    val onClick = remember(onSpotClick) { idClickHandler(onSpotClick) }
    val badge = rememberBadge(AppIcons.Mushroom, MarkerMushroom)
    val from = TrailMapViewModel.MinTrailZoom
    SymbolLayer(
        id = "posti-funghi",
        source = source,
        minZoom = from.toFloat(),
        iconImage = image(badge, DpSize(34.dp, 34.dp)),
        iconSize = interpolate(linear(), zoom(), from to const(0.65f), 13 to const(1f)),
        iconOpacity = fadeInFrom(from),
        iconAllowOverlap = const(false),
        iconIgnorePlacement = const(false),
        onClick = onClick,
        hitPadding = 6.dp,
    )
}

/**
 * Card del posto toccato. Il gestore del parco vede "Nascondi" sui posti pubblici degli altri non ancora nascosti;
 * il proprietario gestisce i suoi da "I miei posti".
 */
@Composable
fun MushroomSpotCard(
    spot: SpotResponse,
    species: SpeciesResponse?,
    canHide: Boolean,
    busy: Boolean,
    message: UiMessage?,
    onHide: () -> Unit,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLowest,
        modifier = modifier.widthIn(max = 420.dp).islandShadow(MaterialTheme.shapes.large).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).background(MarkerMushroom, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Mushroom, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    SpotTitle(species)
                    Text(stringResource(Res.string.mushroom_found_on, formatDay(spot.foundOn)), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(30.dp).background(colors.surfaceContainerHighest, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Close, contentDescription = stringResource(Res.string.poi_close), tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Column(Modifier.padding(end = 12.dp)) {
                spot.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp)) }
                SpotBadgeRow(spot, Modifier.padding(top = 10.dp))
                message?.let { Text(it.resolve(), style = MaterialTheme.typography.bodySmall, color = colors.error, modifier = Modifier.padding(top = 8.dp)) }
                // Diario (posto proprio e privato) o feed (posto pubblico) nella pagina del posto.
                Spacer(Modifier.size(12.dp))
                // Azione principale della card: pulsante pieno, così non si confonde con le etichette di stato sopra.
                PrimaryPillButton(stringResource(Res.string.mushroom_open_spot), onClick = onOpen)
                if (canHide && !spot.mine && !spot.hidden && spot.visibility == SpotResponse.Visibility.PUBLIC) {
                    Spacer(Modifier.size(12.dp))
                    TonalPillButton(stringResource(Res.string.mushroom_hide), onClick = onHide, enabled = !busy)
                }
            }
        }
    }
}

/** Nome della specie e, se diverso, il nome scientifico in corsivo; "Specie non indicata" senza specie. */
@Composable
internal fun SpotTitle(species: SpeciesResponse?) {
    Text(species?.commonNameIt ?: stringResource(Res.string.mushroom_species_unknown), style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    species?.subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

/**
 * Etichette di stato del posto (privato o pubblico, nascosto dal parco): solo bordo e icona, senza riempimento, così non
 * sembrano pulsanti accanto alle azioni della card.
 */
@Composable
internal fun SpotBadgeRow(spot: SpotResponse, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        spotBadges(spot).forEach { badge ->
            val (text, icon, content) = when (badge) {
                SpotBadge.PRIVATE -> Triple(Res.string.mushroom_badge_private, AppIcons.Lock, colors.onSurfaceVariant)
                SpotBadge.PUBLIC -> Triple(Res.string.mushroom_badge_public, AppIcons.Users, colors.onSurfaceVariant)
                SpotBadge.HIDDEN_BY_PARK -> Triple(Res.string.mushroom_badge_hidden, AppIcons.Alert, colors.error)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .border(1.dp, if (badge == SpotBadge.HIDDEN_BY_PARK) colors.error else colors.outlineVariant, CircleShape)
                    .padding(start = 8.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
            ) {
                Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(14.dp))
                Text(stringResource(text), style = MaterialTheme.typography.labelMedium, color = content, modifier = Modifier.padding(start = 5.dp))
            }
        }
    }
}

/**
 * Menu della pressione lunga sulla mappa, aperto nel punto premuto ([at], dall'angolo in alto a sinistra della mappa):
 * percorso fin lì oppure un nuovo posto dei funghi.
 */
@Composable
fun MapPressMenu(at: DpOffset?, onRoute: () -> Unit, onAddSpot: () -> Unit, onDismiss: () -> Unit) {
    Box(Modifier.padding(start = at?.x ?: 0.dp, top = at?.y ?: 0.dp)) {
        DropdownMenu(expanded = at != null, onDismissRequest = onDismiss) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.mushroom_menu_route)) },
                leadingIcon = { Icon(AppIcons.Route, contentDescription = null) },
                onClick = onRoute,
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.mushroom_menu_add_spot)) },
                leadingIcon = { Icon(AppIcons.Mushroom, contentDescription = null) },
                onClick = onAddSpot,
            )
        }
    }
}

/** Data come "gg/mm/aaaa". */
internal fun formatDay(day: LocalDate): String =
    "${day.day.toString().padStart(2, '0')}/${day.month.ordinal.plus(1).toString().padStart(2, '0')}/${day.year}"
