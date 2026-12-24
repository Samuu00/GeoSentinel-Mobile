// Card "Funghi in stagione" della scheda del sentiero: specie del mese alla quota del sentiero, con l'avviso fisso e il
// link alle regole della raccolta. Usa il catalogo salvato, quindi funziona anche offline.
package it.unical.geosentinel_mobile.mushroom.ui

import it.unical.geosentinel_mobile.core.ui.InfoChip
import it.unical.geosentinel_mobile.core.ui.GroupRow
import it.unical.geosentinel_mobile.core.ui.GroupDivider
import it.unical.geosentinel_mobile.core.ui.GroupCard
import androidx.compose.ui.Alignment
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import geosentinel_mobile.shared.generated.resources.mushroom_show_all
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import it.unical.geosentinel_mobile.core.ui.theme.warningTextColor
import it.unical.geosentinel_mobile.core.ui.theme.warningSoftColor
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.core.ui.StatusChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushroomSeasonCard(altitudeM: Int?, modifier: Modifier = Modifier) {
    val repository = koinInject<MushroomRepository>()
    LaunchedEffect(Unit) { repository.refreshSpecies() }
    val catalog by repository.species.collectAsState(initial = emptyList())
    if (catalog.isEmpty()) return
    val month = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()).month.number }
    val inSeason = remember(catalog, month, altitudeM) { catalog.inSeason(month, altitudeM).sortedBy { it.edibility.danger() } }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val byCode = remember(catalog) { catalog.associateBy { it.code } }
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current

    Column(modifier.fillMaxWidth()) {
        Text(stringResource(Res.string.mushroom_season_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp).semantics { heading() })
        GroupCard {
            if (inSeason.isEmpty()) {
                Text(stringResource(Res.string.mushroom_none_in_season), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                GroupDivider()
            }
            // Nella pagina solo le prime, che sono le più pericolose; l'elenco completo si apre in un foglio, così la
            // scheda del sentiero non si allunga.
            inSeason.take(PreviewSpecies).forEach { species ->
                SpeciesRow(species, lookalikes = species.lookalikeCodes.mapNotNull { byCode[it]?.commonNameIt }, compact = true)
                GroupDivider()
            }
            if (inSeason.size > PreviewSpecies) {
                GroupRow(stringResource(Res.string.mushroom_show_all), onClick = { showAll = true }, value = inSeason.size.toString())
                GroupDivider()
            }
            GroupRow(stringResource(Res.string.mushroom_rules_link), onClick = { runCatching { uriHandler.openUri(MushroomRulesUrl) } })
        }
        // Avviso fisso, sempre visibile: la commestibilità da sola non autorizza a raccogliere né a mangiare.
        Text(stringResource(Res.string.mushroom_warning), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
        Text(stringResource(Res.string.mushroom_rules), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
    }

    if (showAll) {
        ModalBottomSheet(onDismissRequest = { showAll = false }, containerColor = colors.background) {
            LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
                item {
                    Text(stringResource(Res.string.mushroom_season_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() })
                    Text(stringResource(Res.string.mushroom_warning), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
                itemsIndexed(inSeason, key = { _, species -> species.code }) { index, species ->
                    if (index > 0) GroupDivider()
                    SpeciesRow(species, lookalikes = species.lookalikeCodes.mapNotNull { byCode[it]?.commonNameIt })
                }
            }
        }
    }
}

/** Quante specie si vedono nella pagina, senza aprire il foglio. */
private const val PreviewSpecies = 3

/** Ordine per pericolosità: prima le mortali, poi le tossiche. Un valore sconosciuto sta subito dopo, per prudenza. */
internal fun SpeciesResponse.Edibility.danger(): Int = when (this) {
    SpeciesResponse.Edibility.DEADLY -> 0
    SpeciesResponse.Edibility.TOXIC -> 1
    SpeciesResponse.Edibility.unknown_default_open_api -> 2
    SpeciesResponse.Edibility.NOT_EDIBLE -> 3
    SpeciesResponse.Edibility.EDIBLE -> 4
}

/**
 * Una specie: nome, nome scientifico se diverso, habitat, commestibilità e, per le mortali, le specie simili. Con [compact]
 * (nella pagina) senza habitat.
 */
@Composable
private fun SpeciesRow(species: SpeciesResponse, lookalikes: List<String>, compact: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    // Il rosso solo per le specie mortali, come i pericoli CRITICAL; le tossiche in ambra con il simbolo di pericolo.
    val (background, content) = when (species.edibility) {
        SpeciesResponse.Edibility.DEADLY -> EmergencyRed to EmergencyOnRed
        SpeciesResponse.Edibility.TOXIC -> warningSoftColor() to warningTextColor()
        else -> colors.surfaceContainerHighest to colors.onSurface
    }
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        // Con il testo grande l'etichetta va a capo sotto il nome invece di stringerlo.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(species.commonNameIt, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            val label = stringResource(species.edibility.label())
            if (species.edibility.danger() <= 1) StatusChip(label, content, icon = AppIcons.Alert, container = background) else InfoChip(label)
        }
        species.subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant) }
        if (!compact) species.habitat?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
        if (lookalikes.isNotEmpty()) {
            Text(stringResource(Res.string.mushroom_lookalikes, lookalikes.joinToString()), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
