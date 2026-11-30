// ViewModel della pagina "Come vuoi pagare?": scelta tra carta e PayPal, controllo del pagamento al ritorno dal
// browser e annullamento della prenotazione.
package it.unical.geosentinel_mobile.refuge.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.booking_payment_cancel_pending
import geosentinel_mobile.shared.generated.resources.booking_payment_unavailable
import it.unical.geosentinel_mobile.api.model.BookingResponse
import it.unical.geosentinel_mobile.api.model.StartCheckoutRequest
import it.unical.geosentinel_mobile.core.network.ApiError
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.network.safely
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.refuge.data.BookingRepository
import it.unical.geosentinel_mobile.refuge.data.RefugeRepository
import it.unical.geosentinel_mobile.refuge.data.isAwaitingPayment
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Stato della pagina di pagamento. */
data class BookingPaymentUiState(
    /** Prenotazione come l'ha data il server; null mentre si carica. */
    val booking: BookingResponse? = null,
    val refugeName: String? = null,
    val loadError: UiMessage? = null,
    /** Metodo di cui si sta preparando la pagina: finché c'è, i pulsanti sono disattivati. */
    val opening: StartCheckoutRequest.Method? = null,
    /** Pagina da aprire adesso, una volta sola. */
    val checkoutToOpen: String? = null,
    /** Vero mentre si controlla il pagamento con il server. */
    val checking: Boolean = false,
    val cancelling: Boolean = false,
    /** L'utente ha annullato la prenotazione: si torna indietro. */
    val cancelled: Boolean = false,
    val error: UiMessage? = null,
) {
    /** Vero se c'è una richiesta che non va sovrapposta ad altre scelte. */
    val busy: Boolean get() = opening != null || cancelling || cancelled

    // toString scritto a mano: date, nomi e pagina di pagamento non devono finire nei log.
    override fun toString() = "BookingPaymentUiState(loaded=${booking != null}, opening=$opening, checking=$checking, error=${error != null})"
}

/**
 * ViewModel della pagina di pagamento della prenotazione [bookingId], aperta dal foglio "Prenota" e da "Paga ora".
 *
 * Ogni scelta chiede la pagina al server, che chiude quella del metodo precedente. Il ritorno dal browser non conferma
 * niente: conta solo lo stato letto dal server.
 */
class BookingPaymentViewModel(
    private val bookingId: String,
    private val bookings: BookingRepository,
    private val refuges: RefugeRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(BookingPaymentUiState())
    val state: StateFlow<BookingPaymentUiState> = _state.asStateFlow()

    // Controllo del pagamento in corso: una nuova scelta lo ferma.
    private var checkJob: Job? = null

    init {
        load()
    }

    /** Legge la prenotazione, o riprova dopo un errore. */
    fun load() {
        _state.update { it.copy(loadError = null) }
        viewModelScope.launch {
            safely { bookings.get(bookingId) }.fold(
                onSuccess = { found ->
                    // Se nel frattempo è arrivata una risposta più recente (ritorno dal browser) resta quella.
                    _state.update { it.copy(booking = it.booking ?: found) }
                    safely { refuges.get(found.refugeId) }.onSuccess { refuge -> _state.update { it.copy(refugeName = refuge.name) } }
                },
                onFailure = { error -> _state.update { it.copy(loadError = error.toUiMessage()) } },
            )
        }
    }

    /** Scelta del metodo: chiede la pagina al server e la apre, se si può ancora pagare. */
    fun choose(method: StartCheckoutRequest.Method) {
        val current = _state.value
        if (current.busy || current.booking?.isAwaitingPayment != true) return
        checkJob?.cancel()
        _state.update { it.copy(opening = method, checking = false, checkoutToOpen = null, error = null) }
        viewModelScope.launch {
            val result = safely { bookings.startCheckout(bookingId, method) }
            _state.update { state ->
                result.fold(
                    onSuccess = { booking ->
                        // Con due dispositivi in gara la pagina può essere di un altro metodo: non si apre.
                        val url = booking.checkoutUrl.takeIf { booking.isAwaitingPayment && booking.paymentMethod?.value == method.value }
                        state.copy(
                            booking = booking,
                            opening = null,
                            checkoutToOpen = url,
                            error = if (booking.isAwaitingPayment && url == null) UiMessage(Res.string.booking_payment_unavailable) else null,
                        )
                    },
                    onFailure = { error ->
                        if (error.isPaymentExpired()) {
                            state.copy(booking = state.booking?.copy(status = BookingResponse.Status.CANCELLED), opening = null)
                        } else {
                            state.copy(opening = null, error = error.toPaymentMessage())
                        }
                    },
                )
            }
        }
    }

    /** La UI ha aperto la pagina: non va riaperta da sola, per esempio dopo una rotazione. */
    fun onCheckoutOpened() = _state.update { it.copy(checkoutToOpen = null) }

    /** Ritorno dal browser: si chiede lo stato al server finché è definitivo. */
    fun onPaymentReturn() = check { bookings.awaitPayment(bookingId) }

    /** Il tempo è finito: il server dice se è scaduta o se era stata pagata in tempo. Un controllo in corso basta già. */
    fun onExpired() {
        if (checkJob?.isActive != true) check { bookings.awaitPayment(bookingId) }
    }

    private fun check(request: suspend () -> Result<BookingResponse>) {
        val current = _state.value
        if (current.busy || current.booking?.isAwaitingPayment == false) return
        checkJob?.cancel()
        _state.update { it.copy(checking = true, error = null) }
        checkJob = viewModelScope.launch {
            val result = safely { request() }
            _state.update { state ->
                result.fold(
                    onSuccess = { state.copy(booking = it, checking = false) },
                    onFailure = { state.copy(checking = false, error = it.toPaymentMessage()) },
                )
            }
        }
    }

    /** Annulla la prenotazione; se intanto era stata pagata, il server la rimborsa. */
    fun cancel() {
        val current = _state.value
        if (current.busy || current.booking?.isAwaitingPayment != true) return
        checkJob?.cancel()
        _state.update { it.copy(cancelling = true, checking = false, error = null) }
        viewModelScope.launch {
            val result = safely { bookings.cancel(bookingId) }
            _state.update { state ->
                result.fold(
                    onSuccess = { state.copy(cancelling = false, cancelled = true) },
                    onFailure = { error ->
                        // 503: il server ha già registrato l'annullamento e lo completa da solo.
                        val pending = ((error as? ApiException)?.error as? ApiError.Server)?.status == 503
                        state.copy(cancelling = false, error = if (pending) UiMessage(Res.string.booking_payment_cancel_pending) else error.toUiMessage())
                    },
                )
            }
        }
    }

    private fun Throwable.isPaymentExpired(): Boolean = ((this as? ApiException)?.error as? ApiError.Conflict)?.slug == "payment-expired"
}
