// Schermata "Nuovo posto dei funghi", aperta dal menu della pressione lunga sulla mappa.
package it.unical.geosentinel_mobile.mushroom.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.auth_cancel
import geosentinel_mobile.shared.generated.resources.auth_confirm
import geosentinel_mobile.shared.generated.resources.mushroom_create_body
import geosentinel_mobile.shared.generated.resources.mushroom_create_date
import geosentinel_mobile.shared.generated.resources.mushroom_create_location
import geosentinel_mobile.shared.generated.resources.mushroom_create_location_hint
import geosentinel_mobile.shared.generated.resources.mushroom_create_note
import geosentinel_mobile.shared.generated.resources.mushroom_create_public
import geosentinel_mobile.shared.generated.resources.mushroom_create_public_hint
import geosentinel_mobile.shared.generated.resources.mushroom_create_save
import geosentinel_mobile.shared.generated.resources.mushroom_create_species
import geosentinel_mobile.shared.generated.resources.mushroom_create_species_hint
import geosentinel_mobile.shared.generated.resources.mushroom_create_title
import geosentinel_mobile.shared.generated.resources.report_description_count
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.unical.geosentinel_mobile.core.location.GeoPoint
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.core.ui.FormScaffold
import it.unical.geosentinel_mobile.core.ui.FormTextField
import it.unical.geosentinel_mobile.core.ui.PrimaryPillButton
import it.unical.geosentinel_mobile.core.ui.resolve
import it.unical.geosentinel_mobile.hazard.ui.Field
import it.unical.geosentinel_mobile.hazard.ui.LocationPicker
import it.unical.geosentinel_mobile.mushroom.data.SPOT_NOTE_MAX
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Zoom della mappa del form: abbastanza vicino da mettere il segnaposto sul punto giusto. */
private const val SpotZoom = 16.0

/** Data più vecchia accettata dal server. */
private val MinFoundOn = LocalDate(2000, 1, 1)

/**
 * Form del posto: posizione (dal punto premuto, spostabile), specie facoltativa dal catalogo, data del ritrovamento,
 * nota e "Visibile a tutti" (spento = privato). Si chiude da sé quando il posto è creato.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateSpotScreen(start: GeoPoint, onBack: () -> Unit, onCreated: () -> Unit) {
    val viewModel = koinViewModel<CreateSpotViewModel> { parametersOf(start) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val species by viewModel.species.collectAsStateWithLifecycle()
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.done) { if (state.done) onCreated() }

    FormScaffold(
        onBack = onBack,
        title = Res.string.mushroom_create_title,
        body = Res.string.mushroom_create_body,
        error = state.error?.resolve(),
        actions = { PrimaryPillButton(stringResource(Res.string.mushroom_create_save), onClick = viewModel::submit, loading = state.submitting) },
    ) {
        Field(Res.string.mushroom_create_location, error = null) {
            LocationPicker(start, SpotZoom, onLocationChange = viewModel::onLocationChange, hint = Res.string.mushroom_create_location_hint)
        }
        Field(Res.string.mushroom_create_species, error = null) {
            Column {
                Text(stringResource(Res.string.mushroom_create_species_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    species.forEach { s ->
                        FilterChip(
                            selected = s.code == state.speciesCode,
                            onClick = { viewModel.onSpeciesChange(s.code) },
                            label = { Text(s.commonNameIt, style = MaterialTheme.typography.bodyMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.heightIn(min = 40.dp),
                        )
                    }
                }
            }
        }
        // Campo in sola lettura: un riquadro sopra apre il calendario.
        Box {
            FormTextField(
                value = formatDay(state.foundOn),
                onValueChange = {},
                label = stringResource(Res.string.mushroom_create_date),
                readOnly = true,
                trailing = { Icon(AppIcons.Calendar, contentDescription = null, modifier = Modifier.padding(end = 4.dp)) },
            )
            Box(Modifier.matchParentSize().clickable(onClickLabel = stringResource(Res.string.mushroom_create_date), role = Role.Button) { pickingDate = true })
        }
        FormTextField(
            value = state.note,
            onValueChange = viewModel::onNoteChange,
            label = stringResource(Res.string.mushroom_create_note),
            error = state.noteError?.resolve(),
            supporting = stringResource(Res.string.report_description_count, state.note.trim().length, SPOT_NOTE_MAX),
            singleLine = false,
            minLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(value = state.public, role = Role.Switch, onValueChange = viewModel::onPublicChange),
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(Res.string.mushroom_create_public), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(Res.string.mushroom_create_public_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // Il tocco lo gestisce la riga intera, per l'accessibilità un solo elemento.
            Switch(checked = state.public, onCheckedChange = null)
        }
    }

    if (pickingDate) {
        val today = viewModel.today
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.foundOn.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis.toDay() in MinFoundOn..today
                override fun isSelectableYear(year: Int): Boolean = year in MinFoundOn.year..today.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { viewModel.onDateChange(it.toDay()) }
                    pickingDate = false
                }) { Text(stringResource(Res.string.auth_confirm)) }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text(stringResource(Res.string.auth_cancel)) } },
        ) { DatePicker(pickerState) }
    }
}

/** Il DatePicker lavora in mezzanotti UTC: si converte in UTC per non spostare il giorno con il fuso del telefono. */
private fun Long.toDay(): LocalDate = Instant.fromEpochMilliseconds(this).toLocalDateTime(TimeZone.UTC).date
