// ViewModel degli skipass dell'utente: lista paginata, quelli in coda o rifiutati dall'outbox, pagamento e annullamento.
package it.unical.geosentinel_mobile.ski.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.booking_cancel_refund_pending
import it.unical.geosentinel_mobile.api.model.SkiPassResponse
import it.unical.geosentinel_mobile.core.db.BookingOutcome
import it.unical.geosentinel_mobile.core.db.QueuedBooking
import it.unical.geosentinel_mobile.core.db.RefusedBooking
import it.unical.geosentinel_mobile.core.network.ApiError
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.network.safely
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.refuge.ui.toUiMessage
import it.unical.geosentinel_mobile.ski.data.SkiPassPayload
import it.unical.geosentinel_mobile.ski.data.SkiPassRepository
import it.unical.geosentinel_mobile.ski.data.isAwaitingPayment
import it.unical.geosentinel_mobile.ski.data.skiToday
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** Stato della lista degli skipass. */
data class MySkiPassesUiState(
    val items: List<SkiPassResponse> = emptyList(),
    val pending: List<QueuedBooking<SkiPassPayload>> = emptyList(),
    val rejected: List<RefusedBooking<SkiPassPayload>> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val refreshing: Boolean = false,
    val endReached: Boolean = false,
    val error: UiMessage? = null,
    /** Id dello skipass che si sta annullando. */
    val cancelling: String? = null,
    val cancelError: UiMessage? = null,
    /** Id dello skipass di cui sono aperte le azioni. */
    val opened: String? = null,
) {
    // toString scritto a mano: date e nomi non devono finire nei log.
    override fun toString() = "MySkiPassesUiState(items=${items.size}, pending=${pending.size}, rejected=${rejected.size}, loading=$loading, error=${error != null})"
}

/** Skipass da pagare, in arrivo (dal più vicino) e passati o annullati (dal più recente). */
data class SkiPassSections(val awaiting: List<SkiPassResponse>, val upcoming: List<SkiPassResponse>, val past: List<SkiPassResponse>)

/** Divide gli skipass rispetto a [today]: uno confermato resta in arrivo fino all'ultimo giorno compreso. */
internal fun List<SkiPassResponse>.passSections(today: LocalDate): SkiPassSections {
    val awaiting = filter { it.isAwaitingPayment }.sortedBy { it.paymentExpiresAt }
    val upcoming = filter { it.status == SkiPassResponse.Status.CONFIRMED && it.lastDay >= today }.sortedBy { it.firstDay }
    val ids = (awaiting + upcoming).map { it.id }.toSet()
    return SkiPassSections(awaiting, upcoming, filterNot { it.id in ids }.sortedByDescending { it.firstDay })
}

/**
 * ViewModel del segmento "Skipass" della scheda Rifugi. Si può annullare solo ciò che il server dice `cancellable`.
 *
 * @param ownerId restituisce l'id dell'utente loggato, chiesto ogni volta che serve.
 */
class MySkiPassesViewModel(
    private val passes: SkiPassRepository,
    private val ownerId: suspend () -> String?,
    private val today: () -> LocalDate = ::skiToday,
) : ViewModel() {

    private val _state = MutableStateFlow(MySkiPassesUiState())
    val state: StateFlow<MySkiPassesUiState> = _state.asStateFlow()

    private var nextPage = 0
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            val owner = ownerId() ?: return@launch
            launch { passes.observePending(owner).collect { list -> _state.update { it.copy(pending = list) } } }
            launch { passes.observeRejected(owner).collect { list -> _state.update { it.copy(rejected = list) } } }
        }
    }

    /** Skipass caricati, divisi per gruppi. */
    fun sections(items: List<SkiPassResponse>): SkiPassSections = items.passSections(today())

    /** Rilegge la prima pagina e rimanda quelli in coda: si chiama a ogni apertura del segmento. */
    fun reload() {
        if (_state.value.refreshing) return
        load(reset = true)
        resend()
    }

    /** "Tira per aggiornare". */
    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        load(reset = true)
        resend()
    }

    /** Pagina successiva, arrivando in fondo alla lista. */
    fun loadMore() {
        val current = _state.value
        if (current.loading || current.loadingMore || current.refreshing || current.endReached || current.error != null) return
        _state.update { it.copy(loadingMore = true) }
        load(reset = false)
    }

    /** Riprova dopo un errore. */
    fun retry() {
        val current = _state.value
        if (current.loading || current.loadingMore || current.refreshing) return
        val reset = current.items.isEmpty()
        _state.update { if (reset) it.copy(loading = true) else it.copy(loadingMore = true) }
        load(reset)
    }

    /** Chiude l'avviso di un rifiuto. */
    fun dismissRejected(key: String) {
        viewModelScope.launch { passes.dismissRejected(key) }
    }

    /** Apre le azioni dello skipass [id], o le chiude con null. */
    fun open(id: String?) = _state.update { it.copy(opened = id) }

    /** Annulla lo skipass [id]. */
    fun cancel(id: String) {
        if (_state.value.cancelling != null) return
        _state.update { it.copy(cancelling = id, cancelError = null) }
        viewModelScope.launch {
            val result = safely { passes.cancel(id) }
            _state.update { state ->
                result.fold(
                    onSuccess = { state.copy(items = state.items.map { if (it.id == id) it.copy(status = SkiPassResponse.Status.CANCELLED, cancellable = false) else it }, cancelling = null) },
                    onFailure = { error ->
                        // 503: il server ha già registrato l'annullamento e lo completa da solo.
                        val pending = ((error as? ApiException)?.error as? ApiError.Server)?.status == 503
                        state.copy(cancelling = null, cancelError = if (pending) UiMessage(Res.string.booking_cancel_refund_pending) else error.toUiMessage())
                    },
                )
            }
        }
    }

    private fun resend() {
        viewModelScope.launch {
            val owner = ownerId() ?: return@launch
            if (passes.resendPending(owner).any { it is BookingOutcome.Booked }) {
                // Si aspetta il caricamento in corso, che potrebbe essere partito prima che lo skipass esistesse.
                loadJob?.join()
                load(reset = true)
            }
        }
    }

    private fun load(reset: Boolean) {
        loadJob?.cancel()
        _state.update { it.copy(error = null) }
        loadJob = viewModelScope.launch {
            val page = if (reset) 0 else nextPage
            val result = safely { passes.mine(page) }
            result.onSuccess { nextPage = page + 1 }
            _state.update { state ->
                val idle = state.copy(loading = false, loadingMore = false, refreshing = false)
                result.fold(
                    onSuccess = { paged ->
                        // Pagine a offset: uno skipass nuovo sposta gli altri, e la pagina dopo può ripeterne uno.
                        val items = if (reset) paged.content else (state.items + paged.content).distinctBy { it.id }
                        idle.copy(items = items, endReached = page + 1 >= paged.page.totalPages || paged.content.isEmpty(), error = null)
                    },
                    onFailure = { idle.copy(error = it.toUiMessage()) },
                )
            }
            result.onSuccess { paged -> syncAwaiting(paged.content) }
        }
    }

    /** Aggiorna quelli da pagare, per esempio dopo un riavvio durante il pagamento. */
    private fun syncAwaiting(items: List<SkiPassResponse>) {
        items.filter { it.isAwaitingPayment }.forEach { pass ->
            viewModelScope.launch {
                safely { passes.syncPayment(pass.id) }.onSuccess { updated ->
                    _state.update { state -> state.copy(items = state.items.map { if (it.id == updated.id) updated else it }) }
                }
            }
        }
    }
}
