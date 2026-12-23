// Schermata "Riconosci un fungo" (M16): una foto dalla fotocamera o dalla galleria, analizzata sul telefono dal
// modello scaricato dal backend. Mostra le specie più simili con la loro pericolosità e un avviso fisso: il
// risultato è solo un aiuto, mai un via libera al consumo. La parola "commestibile" qui non compare mai.
package it.unical.geosentinel_mobile.mushroom.ui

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
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_result_title
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_not_recognized_title
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_another_photo
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_another_from_gallery
import it.unical.geosentinel_mobile.mushroom.data.RgbImage
import it.unical.geosentinel_mobile.mushroom.data.toImageBitmap
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.Color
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
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_deadly_body
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_deadly_title
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_disclaimer
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_disclaimer_title
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_intro
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_loading
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_lookalikes
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_not_recognized
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_photo_section
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_source
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_title
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_toxic_body
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_toxic_title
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
import it.unical.geosentinel_mobile.core.ui.LargeTitlePage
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
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.medium)
            .padding(16.dp),
    ) {
        Text(stringResource(Res.string.mushroom_recognize_disclaimer_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
        Text(stringResource(Res.string.mushroom_recognize_disclaimer), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
    }
}

/**
 * Foglio del risultato: la foto analizzata, gli avvisi sulle specie pericolose (prima di tutto il resto), le specie più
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (bitmap != null) {
                        Image(
                            bitmap,
                            contentDescription = stringResource(Res.string.mushroom_recognize_photo_analysed),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(88.dp).clip(MaterialTheme.shapes.medium),
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(if (result.recognized) Res.string.mushroom_recognize_result_title else Res.string.mushroom_recognize_not_recognized_title),
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (result.recognized) {
                            // Mai il verde del tema sul nome: sembrerebbe un via libera. Rosso se la specie è mortale.
                            val first = result.candidates.first()
                            Text(
                                first.species.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (first.danger == DangerLevel.DEADLY) emergencyTextColor() else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                // L'avviso sulle mortali precede tutto, anche se la prima specie è innocua o sotto la soglia.
                if (result.deadlyAmongTop.isNotEmpty()) {
                    Alert(
                        stringResource(Res.string.mushroom_recognize_deadly_title),
                        stringResource(Res.string.mushroom_recognize_deadly_body, names(result.deadlyAmongTop)),
                        EmergencyRed, EmergencyOnRed,
                    )
                }
                if (result.toxicAmongTop.isNotEmpty()) {
                    Alert(
                        stringResource(Res.string.mushroom_recognize_toxic_title),
                        stringResource(Res.string.mushroom_recognize_toxic_body, names(result.toxicAmongTop)),
                        MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                if (!result.recognized) Note(stringResource(Res.string.mushroom_recognize_not_recognized))
                GroupHeader(stringResource(Res.string.mushroom_recognize_candidates))
                GroupCard {
                    result.candidates.forEachIndexed { i, c ->
                        if (i > 0) GroupDivider(16.dp)
                        CandidateRow(c)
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

@Composable
private fun CandidateRow(c: Candidate) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(c.species.displayName, style = MaterialTheme.typography.titleMedium)
        if (c.species.commonNameIt != null) {
            Text(c.species.scientificName, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(
                    when (c.confidence) {
                        Confidence.HIGH -> Res.string.mushroom_confidence_high
                        Confidence.MEDIUM -> Res.string.mushroom_confidence_medium
                        Confidence.LOW -> Res.string.mushroom_confidence_low
                    },
                ),
                style = MaterialTheme.typography.labelLarge,
            )
            val (label, color) = when (c.danger) {
                DangerLevel.DEADLY -> Res.string.mushroom_danger_deadly to EmergencyRed
                DangerLevel.TOXIC -> Res.string.mushroom_danger_toxic to colors.error
                DangerLevel.NOT_ASSESSED -> Res.string.mushroom_danger_not_assessed to colors.onSurfaceVariant
                DangerLevel.NONE_REPORTED -> Res.string.mushroom_danger_none to colors.onSurfaceVariant
            }
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = color)
        }
        if (c.lookalikes.isNotEmpty()) {
            Text(stringResource(Res.string.mushroom_recognize_lookalikes, names(c.lookalikes)), style = MaterialTheme.typography.bodyMedium)
        }
        Text(stringResource(Res.string.mushroom_recognize_source, c.species.source), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun Alert(title: String, body: String, background: Color, content: Color) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp).background(background, MaterialTheme.shapes.medium).padding(16.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = content, modifier = Modifier.semantics { heading() })
        Text(body, style = MaterialTheme.typography.bodyMedium, color = content, modifier = Modifier.padding(top = 4.dp))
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
