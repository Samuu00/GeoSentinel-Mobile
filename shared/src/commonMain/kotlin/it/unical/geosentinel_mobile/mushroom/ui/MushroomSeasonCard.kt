// Card "Funghi in stagione" della scheda del sentiero: specie del mese alla quota del sentiero, con l'avviso fisso e il
// link alle regole della raccolta. Usa il catalogo salvato, quindi funziona anche offline.
package it.unical.geosentinel_mobile.mushroom.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.mushroom_lookalikes
import geosentinel_mobile.shared.generated.resources.mushroom_none_in_season
import geosentinel_mobile.shared.generated.resources.mushroom_rules
import geosentinel_mobile.shared.generated.resources.mushroom_rules_link
import geosentinel_mobile.shared.generated.resources.mushroom_season_title
import geosentinel_mobile.shared.generated.resources.mushroom_warning
import it.unical.geosentinel_mobile.api.model.SpeciesResponse
import it.unical.geosentinel_mobile.core.ui.theme.EmergencyOnRed
import it.unical.geosentinel_mobile.core.ui.theme.EmergencyRed
import it.unical.geosentinel_mobile.mushroom.data.MushroomRepository
import it.unical.geosentinel_mobile.mushroom.data.inSeason
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Clock

/**
 * Legge regionale sulla raccolta in Calabria (L.R. 30/2001, testo coordinato), dal sito del Consiglio regionale. Le
 * fonti sono in M13 del piano del backend; l'app non riassume la legge a memoria.
 */
const val MushroomRulesUrl = "https://www.consiglioregionale.calabria.it/upload/istruttoria/legge-regionale-26-11-2001-n-30-calabria.pdf"

/**
 * Card della stagione. [altitudeM] è la quota media del sentiero, null se il profilo non è arrivato (allora conta solo
 * il mese). Senza catalogo salvato e senza rete la card non compare.
 */
@Composable
fun MushroomSeasonCard(altitudeM: Int?, modifier: Modifier = Modifier) {
    val repository = koinInject<MushroomRepository>()
    LaunchedEffect(Unit) { repository.refreshSpecies() }
    val catalog by repository.species.collectAsState(initial = emptyList())
    if (catalog.isEmpty()) return
    val month = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()).month.number }
    val inSeason = remember(catalog, month, altitudeM) { catalog.inSeason(month, altitudeM) }
    val byCode = remember(catalog) { catalog.associateBy { it.code } }
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current

    Column(modifier.fillMaxWidth()) {
        Text(stringResource(Res.string.mushroom_season_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp).semantics { heading() })
        Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerLow) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (inSeason.isEmpty()) {
                    Text(stringResource(Res.string.mushroom_none_in_season), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                inSeason.forEachIndexed { index, species ->
                    if (index > 0) HorizontalDivider(color = colors.outlineVariant)
                    SpeciesRow(species, lookalikes = species.lookalikeCodes.mapNotNull { byCode[it]?.commonNameIt })
                }
                // Avviso fisso, sempre visibile: la commestibilità da sola non autorizza a raccogliere né a mangiare.
                Text(stringResource(Res.string.mushroom_warning), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(Res.string.mushroom_rules), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(MushroomRulesUrl) } },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(Res.string.mushroom_rules_link)) }
            }
        }
    }
}

/** Una specie: nome, nome scientifico se diverso, habitat, commestibilità e, per le mortali, le specie simili. */
@Composable
private fun SpeciesRow(species: SpeciesResponse, lookalikes: List<String>) {
    val colors = MaterialTheme.colorScheme
    val deadly = species.edibility == SpeciesResponse.Edibility.DEADLY
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(species.commonNameIt, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        species.subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant) }
        species.habitat?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
        // Il rosso solo per le specie mortali: è un'informazione di sicurezza come i pericoli CRITICAL.
        val (background, content) = if (deadly) EmergencyRed to EmergencyOnRed else colors.surfaceContainerHighest to colors.onSurface
        Text(
            stringResource(species.edibility.label()),
            style = MaterialTheme.typography.labelMedium,
            color = content,
            modifier = Modifier.padding(top = 4.dp).clip(CircleShape).background(background).padding(horizontal = 10.dp, vertical = 4.dp),
        )
        if (lookalikes.isNotEmpty()) {
            Text(stringResource(Res.string.mushroom_lookalikes, lookalikes.joinToString()), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
