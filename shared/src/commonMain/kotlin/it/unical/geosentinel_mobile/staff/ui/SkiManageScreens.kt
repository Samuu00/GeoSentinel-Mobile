// Schermate del gestore di un impianto sciistico: stagione, prezzo e posti; apertura o chiusura fino a una data.
package it.unical.geosentinel_mobile.staff.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.ski_manage_override
import geosentinel_mobile.shared.generated.resources.ski_manage_settings
import geosentinel_mobile.shared.generated.resources.ski_override_body
import geosentinel_mobile.shared.generated.resources.ski_override_closed
import geosentinel_mobile.shared.generated.resources.ski_override_open
import geosentinel_mobile.shared.generated.resources.ski_override_season
import geosentinel_mobile.shared.generated.resources.ski_override_until
import geosentinel_mobile.shared.generated.resources.ski_override_until_invalid
import geosentinel_mobile.shared.generated.resources.ski_override_until_pick
import geosentinel_mobile.shared.generated.resources.ski_settings_body
import geosentinel_mobile.shared.generated.resources.ski_settings_capacity
import geosentinel_mobile.shared.generated.resources.ski_settings_capacity_invalid
import geosentinel_mobile.shared.generated.resources.ski_settings_date_invalid
import geosentinel_mobile.shared.generated.resources.ski_settings_end
import geosentinel_mobile.shared.generated.resources.ski_settings_price
import geosentinel_mobile.shared.generated.resources.ski_settings_save
import geosentinel_mobile.shared.generated.resources.ski_settings_saved
import geosentinel_mobile.shared.generated.resources.ski_settings_season_both
import geosentinel_mobile.shared.generated.resources.ski_settings_start
import geosentinel_mobile.shared.generated.resources.staff_price_invalid
import it.unical.geosentinel_mobile.auth.ui.BirthDatePickerDialog
import it.unical.geosentinel_mobile.core.ui.ErrorState
import it.unical.geosentinel_mobile.core.ui.FormScaffold
import it.unical.geosentinel_mobile.core.ui.FormTextField
import it.unical.geosentinel_mobile.core.ui.LoadingMore
import it.unical.geosentinel_mobile.core.ui.PrimaryPillButton
import it.unical.geosentinel_mobile.core.ui.SegmentedControl
import it.unical.geosentinel_mobile.core.ui.resolve
import it.unical.geosentinel_mobile.refuge.ui.shortLabel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Stagione, prezzo e posti dell'impianto [resortId]. */
@Composable
fun SkiSettingsScreen(resortId: String, onBack: () -> Unit) {
    val viewModel = koinViewModel<SkiSettingsViewModel>(key = "ski-settings-$resortId") { parametersOf(resortId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    FormScaffold(
        onBack = onBack,
        title = Res.string.ski_manage_settings,
        body = Res.string.ski_settings_body,
        error = state.error?.resolve(),
        actions = { PrimaryPillButton(stringResource(Res.string.ski_settings_save), onClick = viewModel::save, enabled = state.canSave, loading = state.busy) },
    ) {
        if (state.resort == null) {
            Loading(state.loadError?.resolve(), viewModel::load)
            return@FormScaffold
        }
        val dateError = stringResource(Res.string.ski_settings_date_invalid)
        val pairError = if (state.seasonPaired) null else stringResource(Res.string.ski_settings_season_both)
        FormTextField(
            value = state.start,
            onValueChange = viewModel::onStart,
            label = stringResource(Res.string.ski_settings_start),
            error = if (state.startValid) pairError else dateError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        )
        FormTextField(
            value = state.end,
            onValueChange = viewModel::onEnd,
            label = stringResource(Res.string.ski_settings_end),
            error = if (state.endValid) pairError else dateError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        )
        FormTextField(
            value = state.price,
            onValueChange = viewModel::onPrice,
            label = stringResource(Res.string.ski_settings_price),
            error = if (state.priceValid) null else stringResource(Res.string.staff_price_invalid),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        FormTextField(
            value = state.capacity,
            onValueChange = viewModel::onCapacity,
            label = stringResource(Res.string.ski_settings_capacity),
            error = if (state.capacityValid) null else stringResource(Res.string.ski_settings_capacity_invalid),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        if (state.saved) Saved()
    }
}

/** Apertura o chiusura dell'impianto [resortId] fino a una data. */
@Composable
fun SkiOverrideScreen(resortId: String, onBack: () -> Unit) {
    val viewModel = koinViewModel<SkiOverrideViewModel>(key = "ski-override-$resortId") { parametersOf(resortId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var picking by rememberSaveable { mutableStateOf(false) }
    FormScaffold(
        onBack = onBack,
        title = Res.string.ski_manage_override,
        body = Res.string.ski_override_body,
        error = state.error?.resolve(),
        actions = { PrimaryPillButton(stringResource(Res.string.ski_settings_save), onClick = viewModel::save, enabled = state.canSave, loading = state.busy) },
    ) {
        if (state.resort == null) {
            Loading(state.loadError?.resolve(), viewModel::load)
            return@FormScaffold
        }
        SegmentedControl(
            options = listOf(stringResource(Res.string.ski_override_season), stringResource(Res.string.ski_override_open), stringResource(Res.string.ski_override_closed)),
            selected = state.choice.ordinal,
            onSelect = { viewModel.onChoice(SkiOverrideChoice.entries[it]) },
        )
        if (state.choice != SkiOverrideChoice.SEASON) {
            val pickLabel = stringResource(Res.string.ski_override_until_pick)
            Box {
                FormTextField(
                    value = state.until?.let { "${it.shortLabel()}/${it.year}" } ?: "",
                    onValueChange = {},
                    label = stringResource(Res.string.ski_override_until),
                    readOnly = true,
                    error = if (state.untilValid) null else stringResource(Res.string.ski_override_until_invalid),
                )
                // Riquadro trasparente che rende tutto il campo un pulsante, come la data di nascita.
                Box(Modifier.matchParentSize().clickable(onClickLabel = pickLabel, role = Role.Button) { picking = true })
            }
        }
        if (state.saved) Saved()
    }
    if (picking) {
        BirthDatePickerDialog(
            title = Res.string.ski_override_until_pick,
            onPicked = {
                picking = false
                viewModel.onUntil(it)
            },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun Loading(error: String?, onRetry: () -> Unit) {
    if (error == null) LoadingMore() else ErrorState(error, onRetry = onRetry, compact = true)
}

@Composable
private fun Saved() {
    Text(
        stringResource(Res.string.ski_settings_saved),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}
