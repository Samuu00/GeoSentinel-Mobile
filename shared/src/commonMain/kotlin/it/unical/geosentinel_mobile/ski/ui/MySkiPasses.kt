// Segmento "Skipass" della scheda Rifugi: da pagare, in arrivo e passati, con il foglio delle azioni e l'annullamento.
package it.unical.geosentinel_mobile.ski.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.booking_awaiting_until
import geosentinel_mobile.shared.generated.resources.booking_keep
import geosentinel_mobile.shared.generated.resources.booking_pay_now
import geosentinel_mobile.shared.generated.resources.booking_status_awaiting
import geosentinel_mobile.shared.generated.resources.booking_status_pending
import geosentinel_mobile.shared.generated.resources.booking_status_unknown
import geosentinel_mobile.shared.generated.resources.ski_cancel
import geosentinel_mobile.shared.generated.resources.ski_cancel_body
import geosentinel_mobile.shared.generated.resources.ski_cancel_body_refund
import geosentinel_mobile.shared.generated.resources.ski_cancel_title
import geosentinel_mobile.shared.generated.resources.ski_open_resort
import geosentinel_mobile.shared.generated.resources.ski_passes_awaiting
import geosentinel_mobile.shared.generated.resources.ski_passes_empty_body
import geosentinel_mobile.shared.generated.resources.ski_passes_empty_title
import geosentinel_mobile.shared.generated.resources.ski_passes_loading
import geosentinel_mobile.shared.generated.resources.ski_passes_open_map
import geosentinel_mobile.shared.generated.resources.ski_passes_past
import geosentinel_mobile.shared.generated.resources.ski_passes_upcoming
import geosentinel_mobile.shared.generated.resources.ski_status_cancelled
import geosentinel_mobile.shared.generated.resources.ski_status_refunded
import it.unical.geosentinel_mobile.api.model.SkiPassResponse
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.core.ui.EmptyState
import it.unical.geosentinel_mobile.core.ui.ErrorState
import it.unical.geosentinel_mobile.core.ui.FormErrorBanner
import it.unical.geosentinel_mobile.core.ui.GroupCard
import it.unical.geosentinel_mobile.core.ui.GroupDivider
import it.unical.geosentinel_mobile.core.ui.GroupRow
import it.unical.geosentinel_mobile.core.ui.LoadingMore
import it.unical.geosentinel_mobile.core.ui.PageMaxWidth
import it.unical.geosentinel_mobile.core.ui.PrimaryPillButton
import it.unical.geosentinel_mobile.core.ui.SectionHeader
import it.unical.geosentinel_mobile.core.ui.SkeletonRows
import it.unical.geosentinel_mobile.core.ui.TonalPillButton
import it.unical.geosentinel_mobile.core.ui.formatEuro
import it.unical.geosentinel_mobile.core.ui.groupedItem
import it.unical.geosentinel_mobile.core.ui.resolve
import it.unical.geosentinel_mobile.payment.ui.hourLabel
import it.unical.geosentinel_mobile.refuge.ui.BookingRow
import it.unical.geosentinel_mobile.refuge.ui.RejectedNotice
import it.unical.geosentinel_mobile.refuge.ui.Ticket
import it.unical.geosentinel_mobile.ski.data.isAwaitingPayment
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Elementi della lista degli skipass. "Paga ora" apre la pagina di pagamento ([onPay]); il tocco apre le azioni. */
internal fun LazyListScope.skiPassItems(state: MySkiPassesUiState, viewModel: MySkiPassesViewModel, onOpenMap: () -> Unit, onPay: (String) -> Unit) {
    state.cancelError?.let { error ->
        item(key = "ski-cancel-error") { Page(Modifier.padding(bottom = 8.dp)) { FormErrorBanner(error.resolve()) } }
    }
    state.rejected.forEach { rejected ->
        item(key = "ski-rejected-" + rejected.key) {
            val payload = rejected.payload
            RejectedNotice(payload.resortName + " · " + skiLabel(payload.firstDay, payload.lastDay, payload.skiers), rejected.error) {
                viewModel.dismissRejected(rejected.key)
            }
        }
    }
    val error = state.error
    when {
        state.items.isEmpty() && state.loading -> item(key = "ski-loading") {
            SkeletonRows(count = 3, thumb = false, loadingLabel = stringResource(Res.string.ski_passes_loading))
        }
        state.items.isEmpty() && error != null -> {
            pendingRows(state)
            item(key = "ski-error") { ErrorState(error.resolve(), onRetry = viewModel::retry) }
        }
        state.items.isEmpty() && state.pending.isEmpty() && state.rejected.isEmpty() -> item(key = "ski-empty") {
            EmptyState(stringResource(Res.string.ski_passes_empty_title), stringResource(Res.string.ski_passes_empty_body)) {
                TonalPillButton(stringResource(Res.string.ski_passes_open_map), onClick = onOpenMap)
            }
        }
        else -> {
            val sections = viewModel.sections(state.items)
            if (sections.awaiting.isNotEmpty()) {
                item(key = "ski-awaiting-title") { SectionHeader(stringResource(Res.string.ski_passes_awaiting)) }
                sections.awaiting.forEach { pass ->
                    item(key = "ski-awaiting-" + pass.id) {
                        val expiry = pass.paymentExpiresAt?.hourLabel()
                        Page(Modifier.padding(bottom = 12.dp)) {
                            Ticket(
                                name = pass.resortName,
                                details = pass.details(),
                                note = if (expiry != null) stringResource(Res.string.booking_awaiting_until, expiry) else stringResource(Res.string.booking_status_awaiting),
                                totalCents = pass.totalPriceCents,
                                modifier = Modifier.clickable(role = Role.Button) { viewModel.open(pass.id) },
                                actions = { PrimaryPillButton(stringResource(Res.string.booking_pay_now), onClick = { onPay(pass.id) }) },
                            )
                        }
                    }
                }
            }
            if (state.pending.isNotEmpty() || sections.upcoming.isNotEmpty()) {
                item(key = "ski-upcoming-title") { SectionHeader(stringResource(Res.string.ski_passes_upcoming)) }
                pendingRows(state)
                if (state.pending.isNotEmpty() && sections.upcoming.isNotEmpty()) item(key = "ski-gap") { Spacer(Modifier.height(12.dp)) }
                passRows("ski-upcoming", sections.upcoming, muted = false, onOpen = viewModel::open)
            }
            if (sections.past.isNotEmpty()) {
                item(key = "ski-past-title") { SectionHeader(stringResource(Res.string.ski_passes_past)) }
                passRows("ski-past", sections.past, muted = true, onOpen = viewModel::open)
            }
            when {
                state.loadingMore -> item(key = "ski-more") { LoadingMore() }
                error != null -> item(key = "ski-more-error") { ErrorState(error.resolve(), onRetry = viewModel::retry, compact = true) }
                !state.endReached -> item(key = "ski-more-trigger") {
                    LaunchedEffect(state.items.size) { viewModel.loadMore() }
                    Spacer(Modifier.height(1.dp))
                }
            }
        }
    }
}

/** Colonna con i margini della pagina. */
@Composable
private fun Page(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp)) { content() }
}

/** Skipass in coda: non hanno ancora un id e non si aprono. */
private fun LazyListScope.pendingRows(state: MySkiPassesUiState) {
    itemsIndexed(state.pending, key = { _, row -> "ski-pending-" + row.key }) { index, row ->
        Page {
            Box(Modifier.groupedItem(first = index == 0, last = index == state.pending.lastIndex)) {
                Column {
                    if (index > 0) GroupDivider(84.dp)
                    BookingRow(
                        name = row.payload.resortName,
                        day = row.payload.firstDay,
                        details = skiLabel(row.payload.firstDay, row.payload.lastDay, row.payload.skiers),
                        status = stringResource(Res.string.booking_status_pending),
                        pending = true,
                        onClick = null,
                    )
                }
            }
        }
    }
}

/** Righe di skipass in una card unica. */
private fun LazyListScope.passRows(group: String, rows: List<SkiPassResponse>, muted: Boolean, onOpen: (String) -> Unit) {
    itemsIndexed(rows, key = { _, pass -> "$group-" + pass.id }) { index, pass ->
        Page {
            Box(Modifier.groupedItem(first = index == 0, last = index == rows.lastIndex)) {
                Column {
                    if (index > 0) GroupDivider(84.dp)
                    BookingRow(
                        name = pass.resortName,
                        day = pass.firstDay,
                        details = pass.details() + (pass.totalPriceCents?.let { " · " + formatEuro(it) } ?: ""),
                        status = pass.statusLabel(),
                        muted = muted,
                        onClick = { onOpen(pass.id) },
                    )
                }
            }
        }
    }
}

/** Foglio delle azioni e conferma dell'annullamento. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SkiPassDialogs(state: MySkiPassesUiState, viewModel: MySkiPassesViewModel, onPay: (String) -> Unit, onOpenResort: (String) -> Unit) {
    var confirming by rememberSaveable { mutableStateOf<String?>(null) }
    val opened = state.opened?.let { id -> state.items.firstOrNull { it.id == id } }
    if (opened != null) {
        val sheetState = rememberModalBottomSheetState()
        val scope = rememberCoroutineScope()
        val close: (() -> Unit) -> Unit = { then ->
            scope.launch { sheetState.hide() }.invokeOnCompletion {
                viewModel.open(null)
                then()
            }
        }
        ModalBottomSheet(onDismissRequest = { viewModel.open(null) }, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.background) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
                Column(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                    Ticket(opened.resortName, opened.details(), note = opened.statusLabel(), totalCents = opened.totalPriceCents)
                    Spacer(Modifier.height(16.dp))
                    if (opened.isAwaitingPayment) {
                        PrimaryPillButton(stringResource(Res.string.booking_pay_now), onClick = { close { onPay(opened.id) } })
                        Spacer(Modifier.height(16.dp))
                    }
                    GroupCard {
                        GroupRow(stringResource(Res.string.ski_open_resort), icon = AppIcons.Snowflake, onClick = { close { onOpenResort(opened.resortId) } })
                    }
                    if (opened.cancellable) {
                        Spacer(Modifier.height(16.dp))
                        GroupCard {
                            GroupRow(
                                stringResource(Res.string.ski_cancel),
                                color = MaterialTheme.colorScheme.error,
                                chevron = false,
                                enabled = state.cancelling == null,
                                onClick = { close { confirming = opened.id } },
                            )
                        }
                    }
                }
            }
        }
    }
    confirming?.let { id ->
        val refunds = state.items.any { it.id == id && it.paidOnline }
        AlertDialog(
            onDismissRequest = { confirming = null },
            title = { Text(stringResource(Res.string.ski_cancel_title)) },
            text = { Text(stringResource(if (refunds) Res.string.ski_cancel_body_refund else Res.string.ski_cancel_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirming = null
                    viewModel.cancel(id)
                }) { Text(stringResource(Res.string.ski_cancel), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirming = null }) { Text(stringResource(Res.string.booking_keep)) } },
        )
    }
}

@Composable
private fun SkiPassResponse.details(): String = skiLabel(firstDay, lastDay, skiers)

/** Stato da scrivere accanto: null per quelli confermati, che sono il caso normale. */
@Composable
private fun SkiPassResponse.statusLabel(): String? = when (status) {
    SkiPassResponse.Status.CONFIRMED -> null
    SkiPassResponse.Status.PENDING_PAYMENT -> stringResource(Res.string.booking_status_awaiting)
    SkiPassResponse.Status.CANCELLED -> stringResource(if (paidOnline) Res.string.ski_status_refunded else Res.string.ski_status_cancelled)
    SkiPassResponse.Status.unknown_default_open_api -> stringResource(Res.string.booking_status_unknown)
}
