// Foglio "Prenota skipass" che si apre sopra la pagina dell'impianto: calendario, sciatori, totale e conferma. Riusa
// calendario, contatore e biglietto del foglio dei rifugi.
package it.unical.geosentinel_mobile.ski.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.auth_cancel
import geosentinel_mobile.shared.generated.resources.booking_confirm
import geosentinel_mobile.shared.generated.resources.booking_confirm_and_pay
import geosentinel_mobile.shared.generated.resources.booking_pay_online
import geosentinel_mobile.shared.generated.resources.booking_price_breakdown
import geosentinel_mobile.shared.generated.resources.booking_total
import geosentinel_mobile.shared.generated.resources.ski_book
import geosentinel_mobile.shared.generated.resources.ski_day_closed
import geosentinel_mobile.shared.generated.resources.ski_day_first
import geosentinel_mobile.shared.generated.resources.ski_day_full
import geosentinel_mobile.shared.generated.resources.ski_day_inside
import geosentinel_mobile.shared.generated.resources.ski_day_last
import geosentinel_mobile.shared.generated.resources.ski_day_limit
import geosentinel_mobile.shared.generated.resources.ski_days_count
import geosentinel_mobile.shared.generated.resources.ski_done_body
import geosentinel_mobile.shared.generated.resources.ski_done_title
import geosentinel_mobile.shared.generated.resources.ski_free_passes
import geosentinel_mobile.shared.generated.resources.ski_max_days
import geosentinel_mobile.shared.generated.resources.ski_page_failed
import geosentinel_mobile.shared.generated.resources.ski_pay_there
import geosentinel_mobile.shared.generated.resources.ski_pick_first
import geosentinel_mobile.shared.generated.resources.ski_pick_last
import geosentinel_mobile.shared.generated.resources.ski_price_ask
import geosentinel_mobile.shared.generated.resources.ski_queued_body
import geosentinel_mobile.shared.generated.resources.ski_queued_title
import geosentinel_mobile.shared.generated.resources.ski_see_passes
import geosentinel_mobile.shared.generated.resources.ski_skiers
import geosentinel_mobile.shared.generated.resources.ski_skiers_count
import geosentinel_mobile.shared.generated.resources.ski_skiers_limit
import geosentinel_mobile.shared.generated.resources.trail_retry
import it.unical.geosentinel_mobile.api.model.SkiResortResponse
import it.unical.geosentinel_mobile.core.ui.FormErrorBanner
import it.unical.geosentinel_mobile.core.ui.GroupCard
import it.unical.geosentinel_mobile.core.ui.PrimaryPillButton
import it.unical.geosentinel_mobile.core.ui.formatEuro
import it.unical.geosentinel_mobile.core.ui.resolve
import it.unical.geosentinel_mobile.core.ui.stayTotalCents
import it.unical.geosentinel_mobile.core.ui.theme.warningTextColor
import it.unical.geosentinel_mobile.refuge.ui.BookingConfirmation
import it.unical.geosentinel_mobile.refuge.ui.BookingDone
import it.unical.geosentinel_mobile.refuge.ui.CalendarDay
import it.unical.geosentinel_mobile.refuge.ui.Stepper
import it.unical.geosentinel_mobile.refuge.ui.TwoWeekCalendar
import it.unical.geosentinel_mobile.refuge.ui.longLabel
import it.unical.geosentinel_mobile.refuge.ui.mondayOf
import it.unical.geosentinel_mobile.refuge.ui.shortLabel
import it.unical.geosentinel_mobile.ski.data.MAX_SKIERS
import it.unical.geosentinel_mobile.ski.data.MAX_SKI_DAYS
import it.unical.geosentinel_mobile.ski.data.skiToday
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Skipass per giorno da cui in giù il numero è in ambra. */
private const val FewPasses = 10

/** Riga di riepilogo di uno skipass: giorni (uno solo se coincidono), quanti sono e sciatori. */
@Composable
internal fun skiLabel(first: LocalDate, last: LocalDate, skiers: Int): String {
    val days = (last.toEpochDays() - first.toEpochDays()).toInt() + 1
    val dates = if (days == 1) first.shortLabel() else "${first.shortLabel()} → ${last.shortLabel()}"
    return "$dates · " + pluralStringResource(Res.plurals.ski_days_count, days, days) + " · " +
        pluralStringResource(Res.plurals.ski_skiers_count, skiers, skiers)
}

/** Foglio "Prenota skipass". Le funzioni di chiusura si chiamano dopo l'animazione che lo nasconde. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SkiPassSheet(
    resort: SkiResortResponse,
    viewModel: BookSkiPassViewModel,
    onDismiss: () -> Unit,
    onBooked: () -> Unit,
    onOpenPasses: () -> Unit,
    onPay: (passId: String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        // Durante l'invio il foglio non si chiude trascinando: l'utente deve vedere com'è andata.
        confirmValueChange = { it != SheetValue.Hidden || !viewModel.state.value.submitting },
    )
    val scope = rememberCoroutineScope()
    val close: (then: () -> Unit) -> Unit = { then -> scope.launch { sheetState.hide() }.invokeOnCompletion { then() } }

    LaunchedEffect(state.toPay) {
        val id = state.toPay ?: return@LaunchedEffect
        try {
            sheetState.hide()
        } catch (_: CancellationException) {
            // Animazione interrotta da un gesto: si va avanti. Se la schermata è stata distrutta ci si ferma, e quella
            // nuova riparte da toPay.
            currentCoroutineContext().ensureActive()
        }
        viewModel.onPayOpened()
        onPay(id)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        AnimatedContent(
            targetState = state.done,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
            label = "skipass",
        ) { done ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 16.dp),
            ) {
                Column(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                    val first = state.first
                    val last = state.last
                    if (done == null || first == null || last == null) {
                        SkiPassForm(resort, state, viewModel, onCancel = { close(onDismiss) })
                    } else {
                        BookingConfirmation(
                            title = if (done == BookingDone.BOOKED) Res.string.ski_done_title else Res.string.ski_queued_title,
                            body = stringResource(if (done == BookingDone.BOOKED) Res.string.ski_done_body else Res.string.ski_queued_body),
                            success = true,
                            name = resort.name,
                            details = skiLabel(first, last, state.skiers),
                            totalCents = state.bookedTotalCents,
                            onDone = { close(onBooked) },
                            onOpenBookings = { close(onOpenPasses) },
                            openLabel = Res.string.ski_see_passes,
                        )
                    }
                }
            }
        }
    }
}

/** Form dello skipass: calendario, sciatori, riepilogo con il totale, errore e conferma. */
@Composable
private fun SkiPassForm(resort: SkiResortResponse, state: BookSkiPassUiState, viewModel: BookSkiPassViewModel, onCancel: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val today = remember { skiToday() }
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        TextButton(onClick = onCancel, enabled = !state.locked, modifier = Modifier.align(Alignment.CenterStart).heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.auth_cancel), style = MaterialTheme.typography.bodyLarge)
        }
        Text(
            stringResource(Res.string.ski_book),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.align(Alignment.Center).semantics { heading() },
        )
    }
    Text(
        resort.name,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
    )

    TwoWeekCalendar(
        state.pageStart,
        canGoBack = state.pageStart > mondayOf(today),
        canGoForward = viewModel.canGoForward(),
        onPage = viewModel::onPage,
    ) { date, compact, modifier ->
        SkiDayCell(date, state, today, compact, modifier) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            viewModel.onDayTapped(date)
        }
    }
    when {
        state.loadingPage -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp))
        state.pageError != null -> Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Text(
                stringResource(Res.string.ski_page_failed),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = viewModel::retryPage, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.trail_retry)) }
        }
        else -> Spacer(Modifier.height(8.dp))
    }

    Spacer(Modifier.height(16.dp))
    GroupCard {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.ski_skiers), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Stepper(
                value = state.skiers,
                canDecrease = state.skiers > 1,
                canIncrease = state.skiers < state.skiersCap,
                onChange = viewModel::onSkiersChange,
            )
        }
    }
    // Spiega perché il "+" non sale più: il giorno più pieno oppure il limite per prenotazione.
    val tightest = state.tightest
    val limit = when {
        state.skiers < state.skiersCap -> null
        tightest != null && tightest.availablePasses < MAX_SKIERS -> stringResource(Res.string.ski_day_limit, tightest.availablePasses, tightest.date.shortLabel())
        else -> stringResource(Res.string.ski_skiers_limit, MAX_SKIERS)
    }
    if (limit != null) {
        Text(limit, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, top = 8.dp))
    }

    Spacer(Modifier.height(24.dp))
    val first = state.first
    val last = state.last
    if (first != null && last != null) {
        Text(
            skiLabel(first, last, state.skiers),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    Text(
        stringResource(if (state.pickingLast) Res.string.ski_pick_last else Res.string.ski_pick_first) + " " + stringResource(Res.string.ski_max_days, MAX_SKI_DAYS),
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp),
    )
    if (first != null) SkiPriceSummary(resort, state.chosen.size, state.skiers)
    FormErrorBanner(state.error?.resolve())
    if (state.error != null) Spacer(Modifier.height(12.dp))
    PrimaryPillButton(
        stringResource(if (resort.onlinePayment) Res.string.booking_confirm_and_pay else Res.string.booking_confirm),
        onClick = viewModel::submit,
        enabled = first != null && state.chosen.all(state::fits),
        loading = state.submitting || state.toPay != null,
    )
}

/** Totale indicativo prima della conferma; fa fede quello del server. */
@Composable
private fun SkiPriceSummary(resort: SkiResortResponse, days: Int, skiers: Int) {
    val colors = MaterialTheme.colorScheme
    val price = resort.pricePerDayCents
    val total = stayTotalCents(price, days, skiers)
    GroupCard(Modifier.padding(bottom = 16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        ) {
            if (price == null || total == null) {
                Text(stringResource(Res.string.ski_price_ask), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                return@Row
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.booking_total), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(
                        Res.string.booking_price_breakdown,
                        formatEuro(price),
                        pluralStringResource(Res.plurals.ski_days_count, days, days),
                        pluralStringResource(Res.plurals.ski_skiers_count, skiers, skiers),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    stringResource(if (resort.onlinePayment) Res.string.booking_pay_online else Res.string.ski_pay_there),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(formatEuro(total), style = MaterialTheme.typography.headlineSmall, color = colors.primary)
        }
    }
}

/** Giorno del calendario: si tocca solo se aperto e con posto. Un giorno chiuso non ha numero, uno esaurito un trattino. */
@Composable
private fun SkiDayCell(date: LocalDate, state: BookSkiPassUiState, today: LocalDate, compact: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val day = state.days[date]?.takeIf { date >= today }
    val free = day?.availablePasses ?: 0
    val first = state.first
    val last = state.last
    val inside = first != null && last != null && date > first && date < last
    val isFirst = date == first
    val isLast = date == last
    val availability = when {
        day == null -> null
        !day.open -> stringResource(Res.string.ski_day_closed)
        free <= 0 -> stringResource(Res.string.ski_day_full)
        else -> pluralStringResource(Res.plurals.ski_free_passes, free, free)
    }
    val role = when {
        isFirst -> stringResource(Res.string.ski_day_first)
        isLast -> stringResource(Res.string.ski_day_last)
        inside -> stringResource(Res.string.ski_day_inside)
        else -> null
    }
    CalendarDay(
        date = date,
        today = today,
        description = listOfNotNull(date.longLabel(), availability, role).joinToString(", "),
        enabled = date >= today && state.fits(date) && !state.locked,
        endpoint = isFirst || isLast,
        bandLeft = inside || isLast && !isFirst,
        bandRight = inside || isFirst && !isLast,
        label = if (compact || day == null || !day.open) null else if (free <= 0) "—" else free.toString(),
        labelColor = if (free <= 0) colors.onSurfaceVariant else if (free <= FewPasses) warningTextColor() else colors.primary,
        onClick = onClick,
        modifier = modifier,
    )
}
