// Schermata "Riconosci un fungo" (M16): una foto dalla fotocamera o dalla galleria, analizzata sul telefono dal
// modello scaricato dal backend. Mostra le specie più simili con la loro pericolosità e un avviso fisso: il
// risultato è solo un aiuto, mai un via libera al consumo. La parola "commestibile" qui non compare mai.
package it.unical.geosentinel_mobile.mushroom.ui

import it.unical.geosentinel_mobile.core.ui.panel
import it.unical.geosentinel_mobile.core.ui.Fading
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import geosentinel_mobile.shared.generated.resources.mushroom_warning
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_photo_analysed
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_not_recognized_title
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_another_photo
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_another_from_gallery
import it.unical.geosentinel_mobile.mushroom.data.RgbImage
import it.unical.geosentinel_mobile.mushroom.data.toImageBitmap
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.mushroom_add_photo
import geosentinel_mobile.shared.generated.resources.mushroom_confidence_high
import geosentinel_mobile.shared.generated.resources.mushroom_confidence_low
import geosentinel_mobile.shared.generated.resources.mushroom_confidence_medium
import geosentinel_mobile.shared.generated.resources.mushroom_danger_deadly
import geosentinel_mobile.shared.generated.resources.mushroom_danger_none
import geosentinel_mobile.shared.generated.resources.mushroom_danger_not_assessed
import geosentinel_mobile.shared.generated.resources.mushroom_danger_toxic
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_analysing
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_candidates
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_others
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_warning_body
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_warning_deadly
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_warning_toxic
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_warning_deadly_lookalike
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_warning_toxic_lookalike
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_disclaimer
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_disclaimer_title
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_intro
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_loading
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_lookalikes
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_not_recognized
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_photo_section
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_source
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_title
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_unavailable
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_unsupported
import geosentinel_mobile.shared.generated.resources.mushroom_take_photo
import geosentinel_mobile.shared.generated.resources.trail_retry
import it.unical.geosentinel_mobile.api.model.ModelClassResponse
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.core.ui.GroupCard
import it.unical.geosentinel_mobile.core.ui.GroupDivider
import it.unical.geosentinel_mobile.core.ui.GroupHeader
import it.unical.geosentinel_mobile.core.ui.GroupRow
import it.unical.geosentinel_mobile.core.ui.InfoChip
import it.unical.geosentinel_mobile.core.ui.LargeTitlePage
import it.unical.geosentinel_mobile.core.ui.StatusChip
import it.unical.geosentinel_mobile.core.ui.PageMaxWidth
import it.unical.geosentinel_mobile.core.ui.PrimaryPillButton
import it.unical.geosentinel_mobile.core.ui.resolve
import it.unical.geosentinel_mobile.core.ui.theme.EmergencyOnRed
import it.unical.geosentinel_mobile.core.ui.theme.EmergencyRed
import it.unical.geosentinel_mobile.core.ui.theme.emergencyTextColor
import it.unical.geosentinel_mobile.media.ui.rememberCameraCapture
import it.unical.geosentinel_mobile.media.ui.rememberPhotoPicker
import it.unical.geosentinel_mobile.mushroom.data.Candidate
import it.unical.geosentinel_mobile.mushroom.data.Confidence
import it.unical.geosentinel_mobile.mushroom.data.DangerLevel
import it.unical.geosentinel_mobile.mushroom.data.Recognition
import it.unical.geosentinel_mobile.mushroom.data.dangerLevel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun RecognizeMushroomScreen(onBack: () -> Unit) {
    val viewModel = koinViewModel<RecognizeMushroomViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pickPhoto = rememberPhotoPicker(viewModel::analyse)
    val takePhoto = rememberCameraCapture(viewModel::analyse)

    LargeTitlePage(
        title = stringResource(Res.string.mushroom_recognize_title),
        subtitle = stringResource(Res.string.mushroom_recognize_intro),
        onBack = onBack,
    ) {
        item(key = "content") {
            Column(Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp)) {
                Disclaimer()
                Fading(state.model, key = { it::class }) { model ->
                    Column(Modifier.fillMaxWidth()) {
                        when (model) {
                            ModelState.Loading -> Waiting(stringResource(Res.string.mushroom_recognize_loading))
                            ModelState.Unsupported -> Note(stringResource(Res.string.mushroom_recognize_unsupported))
                            ModelState.Unavailable -> Note(stringResource(Res.string.mushroom_recognize_unavailable))
                            is ModelState.Failed -> {
                                Note(model.message.resolve(), isError = true)
                                PrimaryPillButton(stringResource(Res.string.trail_retry), onClick = viewModel::loadModel, fill = false)
                            }
                            is ModelState.Ready -> {
                                GroupHeader(stringResource(Res.string.mushroom_recognize_photo_section))
                                GroupCard {
                                    takePhoto?.let {
                                        GroupRow(stringResource(Res.string.mushroom_take_photo), onClick = it, icon = AppIcons.Camera, enabled = !state.analysing, chevron = false)
                                        GroupDivider(16.dp)
                                    }
                                    GroupRow(stringResource(Res.string.mushroom_add_photo), onClick = pickPhoto, icon = AppIcons.Plus, enabled = !state.analysing, chevron = false)
                                }
                                when {
                                    state.analysing -> Waiting(stringResource(Res.string.mushroom_recognize_analysing))
                                    state.error != null -> Note(state.error!!.resolve(), isError = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Il risultato si apre da solo in un foglio sopra la pagina, così non resta fuori dallo schermo.
    // Un foglio nuovo per ogni risultato: se uno sparisse senza onDismiss, il successivo si apre comunque.
    state.result?.let { result ->
        key(result) {
            ResultSheet(result, state.photo, onDismiss = viewModel::dismissResult, onAnotherPhoto = { then -> viewModel.dismissResult(); then() }, pickPhoto = pickPhoto, takePhoto = takePhoto)
        }
    }
}

/** Avviso sempre visibile in cima, prima di qualunque risultato. */
@Composable
private fun Disclaimer() {
    Column(
        Modifier.fillMaxWidth().padding(top = 16.dp)
            .panel()
            .padding(16.dp),
    ) {
        Text(stringResource(Res.string.mushroom_recognize_disclaimer_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
        Text(stringResource(Res.string.mushroom_recognize_disclaimer), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
    }
}

/**
 * Foglio del risultato: la foto analizzata, la specie più simile, il suo avviso di pericolo, le altre specie
 * simili e il richiamo all'ASL. Si chiude trascinando o con i pulsanti per un'altra foto.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResultSheet(
    result: Recognition,
    photo: RgbImage?,
    onDismiss: () -> Unit,
    onAnotherPhoto: (then: () -> Unit) -> Unit,
    pickPhoto: () -> Unit,
    takePhoto: (() -> Unit)?,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Prima si chiude il foglio con la sua animazione, poi si apre la fotocamera o la galleria.
    val another = { open: () -> Unit -> scope.launch { sheetState.hide() }.invokeOnCompletion { onAnotherPhoto(open) } }
    val bitmap = remember(photo) { photo?.toImageBitmap() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        ) {
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                if (bitmap != null) {
                    Image(
                        bitmap,
                        contentDescription = stringResource(Res.string.mushroom_recognize_photo_analysed),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(220.dp).clip(MaterialTheme.shapes.large),
                    )
                }
                val first = result.candidates.first()
                Text(
                    if (result.recognized) first.species.displayName else stringResource(Res.string.mushroom_recognize_not_recognized_title),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(top = 20.dp).semantics { heading() },
                )
                if (result.recognized) {
                    CandidateDetails(first, Modifier.padding(top = 4.dp), chips = true)
                } else {
                    Text(
                        stringResource(Res.string.mushroom_recognize_not_recognized),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                DangerWarning(first)
                // La specie riconosciuta è già in testa: qui restano le altre. Senza riconoscimento ci sono tutte.
                val others = if (result.recognized) result.candidates.drop(1) else result.candidates
                if (others.isNotEmpty()) {
                    GroupHeader(stringResource(if (result.recognized) Res.string.mushroom_recognize_others else Res.string.mushroom_recognize_candidates))
                    GroupCard {
                        others.forEachIndexed { i, c ->
                            if (i > 0) GroupDivider(16.dp)
                            CandidateRow(c)
                        }
                    }
                }
                Text(
                    stringResource(Res.string.mushroom_warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp, bottom = 20.dp),
                )
                if (takePhoto != null) {
                    PrimaryPillButton(stringResource(Res.string.mushroom_recognize_another_photo), onClick = { another(takePhoto) }, icon = AppIcons.Camera)
                    TextButton(onClick = { another(pickPhoto) }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Text(stringResource(Res.string.mushroom_recognize_another_from_gallery))
                    }
                } else {
                    PrimaryPillButton(stringResource(Res.string.mushroom_recognize_another_from_gallery), onClick = { another(pickPhoto) }, icon = AppIcons.Plus)
                }
            }
        }
    }
}

private fun names(species: List<ModelClassResponse>) = species.joinToString(", ") { it.displayName }

private val ModelClassResponse.displayName get() = commonNameIt ?: scientificName

/** Una delle altre specie simili: nome a sinistra, somiglianza a destra, il resto sotto. */
@Composable
private fun CandidateRow(c: Candidate) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(c.species.displayName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).alignByBaseline())
            Text(
                stringResource(c.confidence.label()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
            )
        }
        CandidateDetails(c)
    }
}

/**
 * Nome scientifico, pericolosità, sosia e fonte di una specie.
 *
 * Mai il verde del tema: sembrerebbe un via libera.
 *
 * @param chips `true` per la specie in testa, che mostra anche la somiglianza come etichetta
 */
@Composable
private fun CandidateDetails(c: Candidate, modifier: Modifier = Modifier, chips: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (c.species.commonNameIt != null) {
            Text(c.species.scientificName, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant)
        }
        val dangerous = c.danger == DangerLevel.DEADLY || c.danger == DangerLevel.TOXIC
        if (dangerous || chips) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 8.dp),
            ) {
                if (c.danger == DangerLevel.DEADLY) StatusChip(stringResource(Res.string.mushroom_danger_deadly), emergencyTextColor(), icon = AppIcons.Alert)
                if (c.danger == DangerLevel.TOXIC) StatusChip(stringResource(Res.string.mushroom_danger_toxic), colors.error, icon = AppIcons.Alert)
                if (chips) InfoChip(stringResource(c.confidence.label()))
            }
        }
        if (!dangerous) {
            Text(
                stringResource(if (c.danger == DangerLevel.NONE_REPORTED) Res.string.mushroom_danger_none else Res.string.mushroom_danger_not_assessed),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (c.lookalikes.isNotEmpty()) {
            Text(stringResource(Res.string.mushroom_recognize_lookalikes, names(c.lookalikes)), style = MaterialTheme.typography.bodyMedium)
        }
        Text(stringResource(Res.string.mushroom_recognize_source, c.species.source), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

private fun Confidence.label() = when (this) {
    Confidence.HIGH -> Res.string.mushroom_confidence_high
    Confidence.MEDIUM -> Res.string.mushroom_confidence_medium
    Confidence.LOW -> Res.string.mushroom_confidence_low
}

/**
 * Avviso sulla sola specie più simile: rosso se è mortale o ha un sosia mortale, prugna se si parla di tossiche. Le
 * altre specie hanno la loro etichetta nella riga.
 */
@Composable
private fun DangerWarning(first: Candidate) {
    val deadlyLookalike = first.lookalikes.any { it.dangerLevel() == DangerLevel.DEADLY }
    val title = when {
        first.danger == DangerLevel.DEADLY -> Res.string.mushroom_recognize_warning_deadly
        first.danger == DangerLevel.TOXIC -> Res.string.mushroom_recognize_warning_toxic
        deadlyLookalike -> Res.string.mushroom_recognize_warning_deadly_lookalike
        first.lookalikes.isNotEmpty() -> Res.string.mushroom_recognize_warning_toxic_lookalike
        else -> return
    }
    val colors = MaterialTheme.colorScheme
    val red = first.danger == DangerLevel.DEADLY || deadlyLookalike
    val content = if (red) EmergencyOnRed else colors.onErrorContainer
    Column(
        Modifier.fillMaxWidth().padding(top = 16.dp)
            .background(if (red) EmergencyRed else colors.errorContainer, MaterialTheme.shapes.medium)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = content, modifier = Modifier.semantics { heading() })
        Text(stringResource(Res.string.mushroom_recognize_warning_body), style = MaterialTheme.typography.bodyMedium, color = content)
    }
}

@Composable
private fun Waiting(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 20.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun Note(text: String, isError: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(vertical = 16.dp),
    )
}
