// Elementi dell'interfaccia disegnati sopra la mappa principale: in alto la barra di ricerca con l'avatar dell'utente,
// il foglio di ricerca e, in basso, il foglio "Vicino a te" con le card dei sentieri dell'area visibile.
package it.unical.geosentinel_mobile.trail.ui

import it.unical.geosentinel_mobile.core.ui.panel
import it.unical.geosentinel_mobile.core.ui.theme.isDarkTheme
import androidx.compose.ui.unit.Dp
import it.unical.geosentinel_mobile.core.ui.daylightLeftLabel
import org.jetbrains.compose.resources.pluralStringResource
import geosentinel_mobile.shared.generated.resources.near_me_refuges_count
import geosentinel_mobile.shared.generated.resources.near_me_trails_count
import it.unical.geosentinel_mobile.core.ui.FadingColumn
import it.unical.geosentinel_mobile.core.ui.FloatingSurface
import it.unical.geosentinel_mobile.core.ui.GlassSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.map_search_empty
import geosentinel_mobile.shared.generated.resources.map_search_hint
import geosentinel_mobile.shared.generated.resources.map_search_refuge
import geosentinel_mobile.shared.generated.resources.map_search_scope
import geosentinel_mobile.shared.generated.resources.map_search_trail
import geosentinel_mobile.shared.generated.resources.nav_profile
import geosentinel_mobile.shared.generated.resources.near_me_title
import geosentinel_mobile.shared.generated.resources.near_peek_open
import geosentinel_mobile.shared.generated.resources.trail_eyebrow
import geosentinel_mobile.shared.generated.resources.trail_length_km
import geosentinel_mobile.shared.generated.resources.trails_zoom_in_hint
import it.unical.geosentinel_mobile.api.model.PoiResponse
import it.unical.geosentinel_mobile.api.model.RefugeResponse
import it.unical.geosentinel_mobile.api.model.TrailSummaryResponse
import it.unical.geosentinel_mobile.core.location.GeoPoint
import it.unical.geosentinel_mobile.core.location.distanceTo
import it.unical.geosentinel_mobile.core.location.toGeoPoint
import it.unical.geosentinel_mobile.core.location.toPositions
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.media.ui.AvatarPhoto
import androidx.compose.animation.animateContentSize
import geosentinel_mobile.shared.generated.resources.near_peek_collapse
import geosentinel_mobile.shared.generated.resources.near_peek_expand
import it.unical.geosentinel_mobile.core.ui.FormTextField
import it.unical.geosentinel_mobile.core.ui.IconTile
import it.unical.geosentinel_mobile.core.ui.daylightShortLabel
import it.unical.geosentinel_mobile.core.ui.islandShadow
import it.unical.geosentinel_mobile.core.ui.rememberDaylight
import it.unical.geosentinel_mobile.core.ui.theme.MarkerRefuge
import it.unical.geosentinel_mobile.core.ui.theme.warningTextColor
import org.jetbrains.compose.resources.stringResource

/**
 * Barra in alto sulla mappa: la capsula "Cerca sentieri, rifugi, cime", che apre la ricerca con [onSearch], e accanto
 * il tondo dell'utente, che apre il Profilo con [onProfile]. Il tondo mostra l'iniziale [initial] e, se c'è, la foto
 * profilo [avatarMediaId] sopra.
 */
@Composable
internal fun MapTopBar(onSearch: () -> Unit, onProfile: () -> Unit, initial: Char?, avatarMediaId: String?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GlassSurface(Modifier.weight(1f).widthIn(max = 520.dp), elevation = MapControlElevation) {
            Row(
                Modifier
                    .heightIn(min = 52.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onSearch)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Search, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(Res.string.map_search_hint), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(12.dp))
        val label = stringResource(Res.string.nav_profile)
        Box(
            Modifier
                .size(52.dp)
                .islandShadow(CircleShape, MapControlElevation)
                .clip(CircleShape)
                .background(colors.tertiary)
                .clickable(role = Role.Button, onClick = onProfile)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            if (initial != null) {
                Text(initial.uppercase(), style = MaterialTheme.typography.titleMedium, color = colors.onTertiary)
            } else {
                Icon(AppIcons.User, contentDescription = null, tint = colors.onTertiary, modifier = Modifier.size(22.dp))
            }
            // La foto profilo si disegna sopra l'iniziale, come nella schermata del Profilo.
            avatarMediaId?.let { AvatarPhoto(it, 52.dp) }
        }
    }
}

/** Un risultato della ricerca: un sentiero, un rifugio o un POI tra quelli già caricati sulla mappa. */
internal sealed interface MapSearchHit {
    /** Nome mostrato e confrontato con la ricerca. */
    val name: String

    /** Risultato che corrisponde a un sentiero. */
    data class Trail(val trail: TrailSummaryResponse) : MapSearchHit { override val name get() = trail.name }
    /** Risultato che corrisponde a un rifugio. */
    data class Refuge(val refuge: RefugeResponse) : MapSearchHit { override val name get() = refuge.name }
    /** Risultato che corrisponde a un punto di interesse. */
    data class Poi(val poi: PoiResponse) : MapSearchHit { override val name get() = poi.name }
}

/**
 * Cerca [query] nei nomi di sentieri, rifugi e POI, ignorando maiuscole e accenti. Restituisce al massimo 30 risultati:
 * prima quelli il cui nome inizia con il testo cercato, poi quelli che lo contengono, a parità dal nome più corto.
 */
internal fun searchMap(query: String, trails: List<TrailSummaryResponse>, refuges: List<RefugeResponse>, pois: List<PoiResponse>): List<MapSearchHit> {
    val needle = query.fold()
    if (needle.isBlank()) return emptyList()
    val all = trails.map { MapSearchHit.Trail(it) } + refuges.map { MapSearchHit.Refuge(it) } + pois.map { MapSearchHit.Poi(it) }
    return all
        .filter { it.name.fold().contains(needle) }
        .sortedWith(compareBy({ !it.name.fold().startsWith(needle) }, { it.name.length }))
        .take(30)
}

/** I [count] sentieri che partono più vicino a [center]. */
internal fun List<TrailSummaryResponse>.closestTo(center: GeoPoint, count: Int): List<TrailSummaryResponse> =
    sortedBy { it.path.toPositions().firstOrNull()?.toGeoPoint()?.distanceTo(center) ?: Double.MAX_VALUE }.take(count)

/** Normalizza un testo per la ricerca: minuscolo, senza spazi ai bordi e senza le vocali accentate italiane. */
private fun String.fold(): String = lowercase().trim()
    .replace('à', 'a').replace('è', 'e').replace('é', 'e').replace('ì', 'i').replace('ò', 'o').replace('ù', 'u')

/**
 * Foglio di ricerca che sale dal basso: un campo di testo e, sotto, i risultati tra ciò che la mappa ha già caricato
 * nell'area. Il backend non offre una ricerca per nome, quindi la ricerca avviene sul dispositivo e la UI lo dichiara
 * ("Nell'area della mappa"). Il tocco su un risultato chiama [onPick].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapSearchSheet(
    trails: List<TrailSummaryResponse>,
    refuges: List<RefugeResponse>,
    pois: List<PoiResponse>,
    center: GeoPoint,
    onPick: (MapSearchHit) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    // Prima di scrivere si propongono i sentieri più vicini al centro della mappa.
    val hits = remember(query, trails, refuges, pois) {
        if (query.isBlank()) trails.closestTo(center, 8).map { MapSearchHit.Trail(it) } else searchMap(query, trails, refuges, pois)
    }
    // Il campo riceve subito il focus, così la tastiera si apre insieme al foglio.
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.background,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            FormTextField(
                value = query,
                onValueChange = { query = it },
                label = stringResource(Res.string.map_search_hint),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            Text(
                stringResource(if (query.isBlank()) Res.string.near_me_title else Res.string.map_search_scope),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, top = 20.dp, bottom = 8.dp),
            )
            if (query.isNotBlank() && hits.isEmpty()) {
                Text(
                    stringResource(Res.string.map_search_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(6.dp),
                )
            }
            FadingColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
                itemsIndexed(hits, key = { _, hit -> hit::class.simpleName + hit.name + hit.hashCode() }) { index, hit ->
                    if (index > 0) HorizontalDivider(Modifier.padding(start = 56.dp), color = colors.outlineVariant)
                    SearchRow(hit) { onPick(hit) }
                }
            }
        }
    }
}

/** Riga di un risultato: icona e colore del tipo, nome e tipo scritto a parole. */
@Composable
private fun SearchRow(hit: MapSearchHit, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (icon, tint, kind) = when (hit) {
        is MapSearchHit.Trail -> Triple(AppIcons.Route, markerInk(TrailState.of(hit.trail.status.value).color(), isDarkTheme()), stringResource(Res.string.map_search_trail))
        is MapSearchHit.Refuge -> Triple(AppIcons.House, markerInk(MarkerRefuge, isDarkTheme()), stringResource(Res.string.map_search_refuge))
        is MapSearchHit.Poi -> Triple(hit.poi.type.icon(), markerInk(hit.poi.type.markerColor(), isDarkTheme()), stringResource(hit.poi.type.label()))
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon as ImageVector, tint = tint, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(hit.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(kind, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

/** Il pannello è attaccato al bordo inferiore: sono tondi solo gli angoli in alto. */
private val PeekShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/**
 * Foglio "Vicino a te": un pannello basso sopra la barra di navigazione con il titolo, l'ora del tramonto e i sentieri
 * dell'area visibile in card che scorrono in orizzontale, ordinati per distanza del loro punto di partenza da [center]
 * (al massimo 12). Si chiude con la maniglia o con la freccia ([expanded], ricordato tra un avvio e l'altro) e resta
 * una sola capsula, per lasciare libera la mappa. Il titolo apre con [onOpenNearMe] il foglio completo, con le schede
 * Sentieri e Pericoli intorno alla posizione. Il pannello arriva fino al bordo dello schermo e passa sotto la barra, alta
 * [bottomInset]; sotto il titolo dice quanti rifugi ([refuges]) e sentieri ci sono sulla mappa. [zoomTooLow] segnala che a questo zoom i sentieri non si caricano.
 */
@Composable
internal fun NearMePeek(
    trails: List<TrailSummaryResponse>,
    refuges: Int,
    bottomInset: Dp,
    center: GeoPoint,
    zoomTooLow: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenTrail: (String) -> Unit,
    onOpenNearMe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val sorted = remember(trails) { trails.closestTo(center, 12) }
    val openLabel = stringResource(Res.string.near_peek_open)
    val toggleLabel = stringResource(if (expanded) Res.string.near_peek_collapse else Res.string.near_peek_expand)
    FloatingSurface(modifier.fillMaxWidth(), shape = PeekShape, elevation = MapControlElevation, border = null) {
        // L'animazione sta dentro, altrimenti taglierebbe l'ombra del foglio.
        Column(Modifier.animateContentSize().padding(bottom = bottomInset + if (expanded) 12.dp else 8.dp)) {
            if (expanded) {
                // Maniglia del foglio: un tocco lo chiude.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clickable(onClickLabel = toggleLabel, role = Role.Button, onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.width(36.dp).height(5.dp).background(colors.onSurface.copy(alpha = 0.35f), CircleShape))
                }
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpenNearMe)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(Res.string.near_me_title),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                modifier = Modifier.semantics { heading() },
                            )
                            Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.onSurface, modifier = Modifier.padding(start = 2.dp).size(20.dp))
                        }
                        val counts = listOfNotNull(
                            refuges.takeIf { it > 0 && !zoomTooLow }?.let { pluralStringResource(Res.plurals.near_me_refuges_count, it, it) },
                            trails.size.takeIf { it > 0 && !zoomTooLow }?.let { pluralStringResource(Res.plurals.near_me_trails_count, it, it) },
                        )
                        if (counts.isNotEmpty()) {
                            Text(counts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    val daylight = rememberDaylight()
                    daylightShortLabel(daylight)?.let { label ->
                        Icon(if (daylight.remaining != null) AppIcons.Sunset else AppIcons.Sunrise, contentDescription = null, modifier = Modifier.size(20.dp))
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            daylightLeftLabel(daylight)?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                        }
                    }
                }
                // Pulsante apri/chiudi: la direzione della freccia indica dove si sposterà il foglio.
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onToggle)
                        .semantics { contentDescription = toggleLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (expanded) AppIcons.ChevronDown else AppIcons.ChevronUp,
                        contentDescription = null,
                        tint = colors.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            if (expanded) {
                if (sorted.isEmpty()) {
                    Text(
                        stringResource(Res.string.trails_zoom_in_hint).takeIf { zoomTooLow } ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(sorted, key = { _, trail -> trail.id }) { _, trail ->
                            PeekTrailCard(trail) { onOpenTrail(trail.id) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Card di un sentiero nel foglio "Vicino a te": numero e nome del sentiero, lunghezza e stato con un pallino colorato.
 */
@Composable
private fun PeekTrailCard(trail: TrailSummaryResponse, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val state = TrailState.of(trail.status.value)
    val (number, title) = remember(trail.name) { splitTrailName(trail.name) }
    val stateColor = when (state) {
        TrailState.OPEN -> colors.primary
        TrailState.WARNING -> warningTextColor()
        else -> state.color()
    }
    Column(
        Modifier
            .width(184.dp)
            .heightIn(min = 132.dp)
            .panel(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
    ) {
        // Solo con il numero: "Sentiero" da solo, ripetuto su ogni card, non direbbe nulla.
        if (number != null) {
            Text(
                stringResource(Res.string.trail_eyebrow) + " $number",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.weight(1f, fill = false).height(8.dp))
        Text(
            stringResource(Res.string.trail_length_km, formatKm(trail.lengthM)),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Box(Modifier.size(8.dp).background(state.color(), CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(state.label), style = MaterialTheme.typography.labelMedium, color = stateColor)
        }
    }
}

