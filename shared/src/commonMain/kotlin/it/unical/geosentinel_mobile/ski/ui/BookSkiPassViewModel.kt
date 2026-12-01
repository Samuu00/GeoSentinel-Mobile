// ViewModel del foglio "Prenota skipass": calendario con i giorni aperti, primo e ultimo giorno, sciatori e invio
// tramite l'outbox.
package it.unical.geosentinel_mobile.ski.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.booking_no_profile
import geosentinel_mobile.shared.generated.resources.ski_first_day_past
import it.unical.geosentinel_mobile.core.db.BookingOutcome
import it.unical.geosentinel_mobile.core.network.safely
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.refuge.ui.BookingDone
import it.unical.geosentinel_mobile.refuge.ui.CALENDAR_PAGE_DAYS
import it.unical.geosentinel_mobile.refuge.ui.mondayOf
import it.unical.geosentinel_mobile.refuge.ui.toUiMessage
import it.unical.geosentinel_mobile.ski.data.MAX_SKIERS
import it.unical.geosentinel_mobile.ski.data.MAX_SKI_DAYS
import it.unical.geosentinel_mobile.ski.data.MAX_SKI_DAYS_AHEAD
import it.unical.geosentinel_mobile.ski.data.SkiDay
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
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** Giorni da [first] a [last], compresi. */
internal fun daysBetween(first: LocalDate, last: LocalDate): List<LocalDate> =
    (0..(last.toEpochDays() - first.toEpochDays()).toInt()).map { first.plus(DatePeriod(days = it)) }

/** Stato del foglio. [first] e [last] sono null finché non si sceglie un giorno aperto. */
data class BookSkiPassUiState(
    val first: LocalDate? = null,
    val last: LocalDate? = null,
    val skiers: Int = 1,
    /** Lunedì della pagina del calendario mostrata. */
    val pageStart: LocalDate,
    /** Giorni già letti dal server. */
    val days: Map<LocalDate, SkiDay> = emptyMap(),
    val loadingPage: Boolean = false,
    val pageError: UiMessage? = null,
    /** Vero dopo il primo giorno: il prossimo tocco sceglie l'ultimo. */
    val pickingLast: Boolean = false,
    val submitting: Boolean = false,
    val done: BookingDone? = null,
    /** Totale restituito dal server con lo skipass creato. */
    val bookedTotalCents: Int? = null,
    /** Skipass creato e da pagare online. */
    val toPay: String? = null,
    val error: UiMessage? = null,
) {
    /** Giorni scelti. */
    val chosen: List<LocalDate> get() = if (first != null && last != null) daysBetween(first, last) else emptyList()

    /** Vero se il giorno è aperto e ha posto. Un giorno non ancora letto non si sceglie: potrebbe essere chiuso. */
    fun fits(date: LocalDate): Boolean = days[date]?.fits(skiers) == true

    /** Giorno scelto con meno skipass. */
    val tightest: SkiDay? get() = chosen.mapNotNull { days[it] }.minByOrNull { it.availablePasses }

    /** Sciatori al massimo per i giorni scelti. */
    val skiersCap: Int get() = minOf(MAX_SKIERS, tightest?.availablePasses ?: MAX_SKIERS).coerceAtLeast(1)

    /** Vero se c'è un invio in corso o già un esito. */
    val locked: Boolean get() = submitting || done != null || toPay != null

    // toString scritto a mano: le date non devono finire nei log.
    override fun toString() = "BookSkiPassUiState(skiers=$skiers, submitting=$submitting, done=$done, error=${error != null})"
}

/**
 * ViewModel del foglio "Prenota skipass". Il primo tocco sceglie il primo giorno, il secondo l'ultimo (anche lo stesso):
 * da 1 a [MAX_SKI_DAYS] giorni di fila, tutti aperti. Lo invia tramite l'outbox, come le prenotazioni dei rifugi.
 *
 * @param ownerId restituisce l'id dell'utente loggato; null da ospite.
 * @param loadDays restituisce la disponibilità di `days` giorni a partire da `from`.
 */
class BookSkiPassViewModel(
    private val resortId: String,
    private val resortName: String,
    private val passes: SkiPassRepository,
    private val ownerId: suspend () -> String?,
    private val today: () -> LocalDate = ::skiToday,
    private val loadDays: suspend (from: LocalDate, days: Int) -> Result<List<SkiDay>>,
) : ViewModel() {

    private val _state = MutableStateFlow(BookSkiPassUiState(pageStart = mondayOf(today())))
    val state: StateFlow<BookSkiPassUiState> = _state.asStateFlow()

    private var pageJob: Job? = null
    // Giorno da scegliere appena si leggono i posti: quello toccato nella pagina o, se null, il primo libero.
    private var pending: LocalDate? = null
    private var pickOnLoad = false

    /** Prepara il foglio: [day] è il giorno toccato nella pagina, null per il primo libero. I posti si rileggono. */
    fun open(day: LocalDate?) {
        // Uno skipass da pagare non ancora aperto (per esempio dopo una rotazione) ha la precedenza sul form.
        if (_state.value.submitting || _state.value.toPay != null) return
        val start = day?.takeIf { it >= today() } ?: today()
        pending = day
        pickOnLoad = true
        _state.update {
            it.copy(first = null, last = null, skiers = 1, pickingLast = false, pageStart = mondayOf(start), days = emptyMap(), done = null,
                bookedTotalCents = null, error = null)
        }
        loadPage(mondayOf(start))
    }

    /** Tocco su un giorno del calendario. Un terzo tocco, o un giorno precedente, ricomincia. */
    fun onDayTapped(date: LocalDate) {
        val current = _state.value
        if (current.locked || date < today() || !current.fits(date)) return
        pickOnLoad = false
        val first = current.first
        if (current.pickingLast && first != null && date >= first) {
            val span = daysBetween(first, date)
            if (span.size <= MAX_SKI_DAYS && span.all(current::fits)) {
                edit { copy(last = date, pickingLast = false) }
                return
            }
        }
        edit { copy(first = date, last = date, pickingLast = true) }
    }

    /** Vero se si può andare alla pagina successiva: oltre l'anticipo massimo il server rifiuta. */
    fun canGoForward(): Boolean = _state.value.pageStart.plus(DatePeriod(days = CALENDAR_PAGE_DAYS)) <= lastBookable()

    /** Sposta il calendario di due settimane. */
    fun onPage(forward: Boolean) {
        val next = _state.value.pageStart.plus(DatePeriod(days = if (forward) CALENDAR_PAGE_DAYS else -CALENDAR_PAGE_DAYS))
        if (next < mondayOf(today()) || forward && !canGoForward()) return
        _state.update { it.copy(pageStart = next) }
        loadPage(next)
    }

    /** Riprova a leggere la pagina mostrata. */
    fun retryPage() = loadPage(_state.value.pageStart)

    /** Imposta gli sciatori, tra 1 e il massimo per i giorni scelti. */
    fun onSkiersChange(value: Int) = edit { copy(skiers = value.coerceIn(1, skiersCap)) }

    /** Invia la prenotazione. */
    fun submit() {
        val current = _state.value
        val first = current.first
        val last = current.last
        // Ogni invio genera una chiave nuova: un doppio tocco creerebbe un secondo skipass.
        if (current.locked || first == null || last == null) return
        if (first < today()) {
            _state.update { it.copy(error = UiMessage(Res.string.ski_first_day_past)) }
            return
        }
        _state.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            val owner = ownerId()
            if (owner == null) {
                _state.update { it.copy(submitting = false, error = UiMessage(Res.string.booking_no_profile)) }
                return@launch
            }
            val outcome = passes.book(owner, SkiPassPayload(resortId, resortName, first, last, current.skiers))
            _state.update { state ->
                when (outcome) {
                    is BookingOutcome.Booked ->
                        if (outcome.booking.isAwaitingPayment) state.copy(submitting = false, toPay = outcome.booking.id)
                        else state.copy(submitting = false, done = BookingDone.BOOKED, bookedTotalCents = outcome.booking.totalPriceCents)
                    BookingOutcome.Queued -> state.copy(submitting = false, done = BookingDone.QUEUED)
                    is BookingOutcome.Rejected -> state.copy(submitting = false, error = outcome.cause.toUiMessage())
                }
            }
            // Dopo un rifiuto i posti o i giorni aperti sono cambiati: si rileggono.
            if (outcome is BookingOutcome.Rejected) {
                _state.update { it.copy(days = emptyMap()) }
                loadPage(_state.value.pageStart)
            }
        }
    }

    /** La UI sta aprendo la pagina di pagamento. */
    fun onPayOpened() = _state.update { it.copy(toPay = null) }

    private fun lastBookable(): LocalDate = today().plus(DatePeriod(days = MAX_SKI_DAYS_AHEAD))

    /** Legge i giorni della pagina da [start], solo da oggi in poi. */
    private fun loadPage(start: LocalDate) {
        val from = maxOf(start, today())
        val count = (start.toEpochDays() + CALENDAR_PAGE_DAYS - from.toEpochDays()).toInt()
        if (count <= 0) return
        pageJob?.cancel()
        if (daysBetween(from, from.plus(DatePeriod(days = count - 1))).all { it in _state.value.days }) {
            _state.update { it.copy(loadingPage = false, pageError = null) }
            return
        }
        _state.update { it.copy(loadingPage = true, pageError = null) }
        pageJob = viewModelScope.launch {
            safely { loadDays(from, count) }.fold(
                onSuccess = { list ->
                    _state.update { state -> state.copy(days = state.days + list.associateBy { it.date }, loadingPage = false) }
                    pickOnLoad()
                },
                onFailure = { error -> _state.update { it.copy(loadingPage = false, pageError = error.toUiMessage()) } },
            )
        }
    }

    /** Sceglie il giorno chiesto all'apertura, o il primo libero tra quelli letti. */
    private fun pickOnLoad() {
        if (!pickOnLoad) return
        pickOnLoad = false
        val current = _state.value
        val day = pending?.takeIf(current::fits) ?: current.days.keys.filter { it >= today() && current.fits(it) }.minOrNull() ?: return
        edit { copy(first = day, last = day, pickingLast = true) }
    }

    private fun edit(change: BookSkiPassUiState.() -> BookSkiPassUiState) {
        if (_state.value.locked) return
        _state.update { it.change().copy(error = null) }
    }
}
