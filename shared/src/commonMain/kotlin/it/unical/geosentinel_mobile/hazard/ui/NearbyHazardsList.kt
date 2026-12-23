// Contenuto della scheda "Pericoli" nel foglio "Vicino a te" della mappa.
package it.unical.geosentinel_mobile.hazard.ui

import it.unical.geosentinel_mobile.core.ui.Fading
import it.unical.geosentinel_mobile.core.ui.FadingColumn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.hazards_distance
import geosentinel_mobile.shared.generated.resources.hazards_loading
import geosentinel_mobile.shared.generated.resources.hazards_nearby_empty
import geosentinel_mobile.shared.generated.resources.trail_retry
import geosentinel_mobile.shared.generated.resources.trails_nearby_waiting
import it.unical.geosentinel_mobile.api.model.HazardResponse
import it.unical.geosentinel_mobile.core.location.GeoPoint
import it.unical.geosentinel_mobile.core.location.distanceTo
import it.unical.geosentinel_mobile.core.location.toGeoPoint
import it.unical.geosentinel_mobile.core.ui.resolve
import it.unical.geosentinel_mobile.trail.ui.color
import it.unical.geosentinel_mobile.trail.ui.label
import org.jetbrains.compose.resources.stringResource
import it.unical.geosentinel_mobile.core.ui.AppIcons

/**
 * Scheda "Pericoli" del foglio "Vicino a te" (il foglio è in MapScreen). Mostra un indicatore mentre attende la
 * posizione o carica, un messaggio con "Riprova" in caso di errore e poi la lista dei pericoli dal più vicino, nell'ordine
 * restituito dal server. Il tocco su una riga chiama [onSelect].
 */
@Composable
fun NearbyHazardsList(nearby: NearbyHazards, onSelect: (HazardResponse) -> Unit, onRetry: () -> Unit) {
    Column {
        Fading(nearby, key = { it::class }) { nearby ->
            when (nearby) {
                NearbyHazards.WaitingForFix, NearbyHazards.Loading -> Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 16.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(16.dp))
                    Text(
                        stringResource(if (nearby == NearbyHazards.WaitingForFix) Res.string.trails_nearby_waiting else Res.string.hazards_loading),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                is NearbyHazards.Failed -> Column(Modifier.padding(horizontal = 20.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                    Text(nearby.message.resolve(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.trail_retry), fontWeight = FontWeight.SemiBold)
                    }
                }
                is NearbyHazards.Loaded -> if (nearby.hazards.isEmpty()) {
                    Text(
                        stringResource(Res.string.hazards_nearby_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                } else {
                    FadingColumn(Modifier.heightIn(max = 480.dp)) {
                        items(nearby.hazards, key = { it.id }) { hazard ->
                            HazardRow(hazard, from = nearby.from, onClick = { onSelect(hazard) })
                            HorizontalDivider(Modifier.padding(start = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
                NearbyHazards.Hidden -> Unit
            }
        }
    }
}

/**
 * Riga della lista: tipo, distanza da [from] e gravità scritta a parole, perché il colore del triangolo da solo non
 * basta per l'accessibilità. Il tocco chiama [onClick], che sulla mappa centra la vista sul pericolo.
 */
@Composable
private fun HazardRow(hazard: HazardResponse, from: GeoPoint, onClick: () -> Unit) {
    val distance = distanceLabel(from.distanceTo(hazard.location.toGeoPoint()))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Icona decorativa: la gravità è scritta nel testo sotto.
        Icon(AppIcons.Alert, contentDescription = null, tint = hazard.severity.color(), modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(hazard.type.label()), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(Res.string.hazards_distance, distance) + " · " + stringResource(hazard.severity.label()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
