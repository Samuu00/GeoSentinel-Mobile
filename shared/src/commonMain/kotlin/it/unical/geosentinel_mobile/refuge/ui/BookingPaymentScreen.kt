// Pagina "Come vuoi pagare?" di una prenotazione: riepilogo con il tempo che resta, scelta tra carta e PayPal,
// annullamento ed esito del pagamento.
package it.unical.geosentinel_mobile.refuge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.booking_awaiting_until
import geosentinel_mobile.shared.generated.resources.booking_cancel
import geosentinel_mobile.shared.generated.resources.booking_cancel_body
import geosentinel_mobile.shared.generated.resources.booking_cancel_title
import geosentinel_mobile.shared.generated.resources.booking_done_body
import geosentinel_mobile.shared.generated.resources.booking_done_title
import geosentinel_mobile.shared.generated.resources.booking_keep
import geosentinel_mobile.shared.generated.resources.booking_paid_body
import geosentinel_mobile.shared.generated.resources.booking_payment_body
import geosentinel_mobile.shared.generated.resources.booking_payment_checking
import geosentinel_mobile.shared.generated.resources.booking_payment_choose_title
import geosentinel_mobile.shared.generated.resources.booking_payment_expired_body
import geosentinel_mobile.shared.generated.resources.booking_payment_expired_title
import geosentinel_mobile.shared.generated.resources.booking_payment_loading
import geosentinel_mobile.shared.generated.resources.booking_payment_done_title
import geosentinel_mobile.shared.generated.resources.booking_payment_minutes_left
import geosentinel_mobile.shared.generated.resources.booking_status_refunded
import geosentinel_mobile.shared.generated.resources.booking_status_unknown
import geosentinel_mobile.shared.generated.resources.my_bookings_refuge_unknown
import it.unical.geosentinel_mobile.api.model.BookingResponse
import it.unical.geosentinel_mobile.api.model.StartCheckoutRequest
import it.unical.geosentinel_mobile.core.ui.ErrorState
import it.unical.geosentinel_mobile.core.ui.FormErrorBanner
import it.unical.geosentinel_mobile.core.ui.GroupCard
import it.unical.geosentinel_mobile.core.ui.GroupRow
import it.unical.geosentinel_mobile.core.ui.LargeTitlePage
import it.unical.geosentinel_mobile.core.ui.PageMaxWidth
import it.unical.geosentinel_mobile.core.ui.SkeletonRows
import it.unical.geosentinel_mobile.core.ui.rememberCheckoutLauncher
import it.unical.geosentinel_mobile.core.ui.resolve
import it.unical.geosentinel_mobile.refuge.data.isAwaitingPayment
import it.unical.geosentinel_mobile.rescue.ui.rememberNow
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Pagina di pagamento della prenotazione [bookingId], aperta dopo "Conferma e paga" e da "Paga ora". La pagina del
 * metodo scelto si apre nel browser di sistema; al ritorno lo stato lo dice il server: confermata, non completata
 * oppure ancora da pagare, e allora si resta qui e si può cambiare metodo.
 */
@Composable
fun BookingPaymentScreen(bookingId: String, onBack: () -> Unit, onOpenBookings: () -> Unit) {
    val viewModel = koinViewModel<BookingPaymentViewModel>(key = "payment-$bookingId") { parametersOf(bookingId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirming by rememberSaveable { mutableStateOf(false) }

    val openCheckout = rememberCheckoutLauncher(onReturn = viewModel::onPaymentReturn)
    LaunchedEffect(state.checkoutToOpen) {
        state.checkoutToOpen?.let { url ->
            viewModel.onCheckoutOpened()
            openCheckout(url)
        }
    }
    LaunchedEffect(state.cancelled) { if (state.cancelled) onBack() }

    val booking = state.booking
    val refugeName = state.refugeName ?: stringResource(Res.string.my_bookings_refuge_unknown)
    val expiresAt = booking?.paymentExpiresAt
    LaunchedEffect(expiresAt) {
        if (expiresAt != null) {
            delay(expiresAt - Clock.System.now())
            viewModel.onExpired()
        }
    }

    LargeTitlePage(title = stringResource(if (booking == null || booking.isAwaitingPayment) Res.string.booking_payment_choose_title else Res.string.booking_payment_done_title), onBack = onBack) {
        when {
            booking == null -> item(key = "loading") {
                val loadError = state.loadError
                if (loadError != null) {
                    ErrorState(loadError.resolve(), onRetry = viewModel::load)
                } else {
                    SkeletonRows(count = 3, loadingLabel = stringResource(Res.string.booking_payment_loading))
                }
            }
            booking.status == BookingResponse.Status.CONFIRMED -> item(key = "done") {
                PageColumn {
                    BookingConfirmation(
                        title = Res.string.booking_done_title,
                        body = stringResource(if (booking.paidOnline) Res.string.booking_paid_body else Res.string.booking_done_body),
                        success = true,
                        refugeName = refugeName,
                        checkIn = booking.checkIn,
                        checkOut = booking.checkOut,
                        guests = booking.guests,
                        totalCents = booking.totalPriceCents,
                        onDone = onBack,
                        onOpenBookings = onOpenBookings,
                    )
                }
            }
            booking.status == BookingResponse.Status.CANCELLED -> item(key = "expired") {
                PageColumn {
                    BookingConfirmation(
                        title = if (booking.paidOnline) Res.string.booking_status_refunded else Res.string.booking_payment_expired_title,
                        // Annullata da un'altra parte dopo averla pagata: i soldi tornano indietro.
                        body = if (booking.paidOnline) null else stringResource(Res.string.booking_payment_expired_body),
                        success = false,
                        refugeName = refugeName,
                        checkIn = booking.checkIn,
                        checkOut = booking.checkOut,
                        guests = booking.guests,
                        totalCents = booking.totalPriceCents,
                        onDone = onBack,
                        onOpenBookings = onOpenBookings,
                    )
                }
            }
            !booking.isAwaitingPayment -> item(key = "unknown") {
                PageColumn {
                    BookingConfirmation(
                        title = Res.string.booking_status_unknown,
                        body = null,
                        success = false,
                        refugeName = refugeName,
                        checkIn = booking.checkIn,
                        checkOut = booking.checkOut,
                        guests = booking.guests,
                        totalCents = booking.totalPriceCents,
                        onDone = onBack,
                        onOpenBookings = onOpenBookings,
                    )
                }
            }
            else -> item(key = "choose") {
                PageColumn {
                    MethodChoice(refugeName, booking, state, onChoose = viewModel::choose, onCancel = { confirming = true })
                }
            }
        }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(Res.string.booking_cancel_title)) },
            text = { Text(stringResource(Res.string.booking_cancel_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    viewModel.cancel()
                }) { Text(stringResource(Res.string.booking_cancel), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(Res.string.booking_keep)) } },
        )
    }
}

/** Colonna con i margini e la larghezza massima delle pagine. */
@Composable
private fun PageColumn(content: @Composable () -> Unit) {
    Column(Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp)) { content() }
}

/** Riepilogo con il tempo che resta, i due pulsanti dei metodi e l'annullamento. */
@Composable
private fun MethodChoice(
    refugeName: String,
    booking: BookingResponse,
    state: BookingPaymentUiState,
    onChoose: (StartCheckoutRequest.Method) -> Unit,
    onCancel: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val expiresAt = booking.paymentExpiresAt
    StayTicket(
        refugeName = refugeName,
        checkIn = booking.checkIn,
        checkOut = booking.checkOut,
        guests = booking.guests,
        note = expiresAt?.let { minutesLeft(it) },
        totalCents = booking.totalPriceCents,
    )
    Spacer(Modifier.height(20.dp))
    FormErrorBanner(state.error?.resolve())
    if (state.error != null) Spacer(Modifier.height(12.dp))
    if (state.checking) {
        Text(
            stringResource(Res.string.booking_payment_checking),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    MethodButtons(state, onChoose)
    if (expiresAt != null) {
        Text(
            stringResource(Res.string.booking_payment_body, expiresAt.hourLabel()),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
        )
    }
    Spacer(Modifier.height(8.dp))
    GroupCard {
        GroupRow(stringResource(Res.string.booking_cancel), color = colors.error, chevron = false, enabled = !state.busy, onClick = onCancel)
    }
}

/** I pulsanti dei metodi, uno sopra l'altro. */
@Composable
private fun MethodButtons(state: BookingPaymentUiState, onChoose: (StartCheckoutRequest.Method) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(StartCheckoutRequest.Method.CARD, StartCheckoutRequest.Method.PAYPAL).forEach { method ->
            PaymentMethodButton(method, loading = state.opening == method, enabled = !state.busy, onClick = { onChoose(method) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Tempo che resta per pagare, arrotondato al minuto in su e aggiornato ogni mezzo minuto. */
@Composable
private fun minutesLeft(expiresAt: Instant): String {
    val minutes = ((expiresAt - rememberNow()).inWholeSeconds.coerceAtLeast(0) + 59).toInt() / 60
    return if (minutes == 0) {
        stringResource(Res.string.booking_awaiting_until, expiresAt.hourLabel())
    } else {
        pluralStringResource(Res.plurals.booking_payment_minutes_left, minutes, minutes)
    }
}

/** Ora del telefono nel formato "09:05". */
internal fun Instant.hourLabel(): String = toLocalDateTime(TimeZone.currentSystemDefault()).time
    .let { "${it.hour.toString().padStart(2, '0')}:${it.minute.toString().padStart(2, '0')}" }
