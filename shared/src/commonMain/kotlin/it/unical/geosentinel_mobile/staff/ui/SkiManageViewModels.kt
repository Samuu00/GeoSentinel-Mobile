// ViewModel della gestione di un impianto sciistico: impostazioni (stagione, prezzo, posti) e apertura o chiusura fino a
// una data. Le modifiche mandano la versione letta; se qualcun altro ha modificato l'impianto si ricarica.
package it.unical.geosentinel_mobile.staff.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.ski_manage_reloaded
import geosentinel_mobile.shared.generated.resources.ski_settings_capacity_sold
import it.unical.geosentinel_mobile.api.model.SkiResortOverrideRequest
import it.unical.geosentinel_mobile.api.model.SkiResortResponse
import it.unical.geosentinel_mobile.api.model.UpdateSkiResortSettingsRequest
import it.unical.geosentinel_mobile.core.network.ApiError
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.core.ui.centsToEuroInput
import it.unical.geosentinel_mobile.core.ui.parseEuroToCents
import it.unical.geosentinel_mobile.ski.data.MAX_SKI_DAYS_AHEAD
import it.unical.geosentinel_mobile.ski.data.SkiRepository
import it.unical.geosentinel_mobile.ski.data.skiToday
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlinx.datetime.plus

/** Legge l'impianto aggiornato dal server: per modificarlo serve la versione attuale, la cache non basta. */
private suspend fun SkiRepository.fresh(id: String): Result<SkiResortResponse> = refresh(id).mapCatching { observe(id).first()!!.value }

private fun Throwable.slug(): String? = ((this as? ApiException)?.error as? ApiError.Conflict)?.slug

/** "GG/MM" o "G/M" in "MM-DD"; null se non è un giorno dell'anno. */
internal fun parseDayMonth(text: String): String? {
    val parts = text.trim().split('/')
    if (parts.size != 2) return null
    val day = parts[0].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull() ?: return null
    // Anno bisestile: il 29 febbraio è un giorno valido.
    val date = runCatching { LocalDate(2028, month, day) }.getOrNull() ?: return null
    return date.toString().drop(5)
}

/** "MM-DD" nel formato del campo, "GG/MM". */
internal fun dayMonthInput(value: String?): String = value?.split('-')?.takeIf { it.size == 2 }?.let { (month, day) -> "$day/$month" } ?: ""

/** Stato del form delle impostazioni. */
data class SkiSettingsUiState(
    /** Impianto come l'ha dato il server; null finché si carica. */
    val resort: SkiResortResponse? = null,
    val loadError: UiMessage? = null,
    val start: String = "",
    val end: String = "",
    val price: String = "",
    val capacity: String = "",
    val busy: Boolean = false,
    val saved: Boolean = false,
    val error: UiMessage? = null,
) {
    val startValid: Boolean get() = start.isBlank() || parseDayMonth(start) != null
    val endValid: Boolean get() = end.isBlank() || parseDayMonth(end) != null
    /** Inizio e fine vanno insieme. */
    val seasonPaired: Boolean get() = start.isBlank() == end.isBlank()
    val priceValid: Boolean get() = price.isBlank() || parseEuroToCents(price) != null
    val capacityValid: Boolean get() = capacity.isBlank() || capacity.toIntOrNull()?.let { it in 1..100_000 } == true
    val canSave: Boolean get() = resort != null && !busy && startValid && endValid && seasonPaired && priceValid && capacityValid
}

/** ViewModel di stagione, prezzo e posti dell'impianto [resortId]. */
class SkiSettingsViewModel(private val resortId: String, private val ski: SkiRepository) : ViewModel() {
    private val _state = MutableStateFlow(SkiSettingsUiState())
    val state: StateFlow<SkiSettingsUiState> = _state.asStateFlow()

    init {
        load()
    }

    /** Legge l'impianto dal server e riempie i campi. */
    fun load() {
        _state.update { it.copy(loadError = null) }
        viewModelScope.launch {
            ski.fresh(resortId).fold(
                onSuccess = { resort -> _state.update { it.filledWith(resort) } },
                onFailure = { error -> _state.update { it.copy(loadError = error.toUiMessage()) } },
            )
        }
    }

    private fun SkiSettingsUiState.filledWith(resort: SkiResortResponse) = copy(
        resort = resort,
        start = dayMonthInput(resort.seasonStart),
        end = dayMonthInput(resort.seasonEnd),
        price = centsToEuroInput(resort.pricePerDayCents),
        capacity = resort.dailyCapacity?.toString() ?: "",
    )

    fun onStart(text: String) = edit { copy(start = text.dayMonth()) }
    fun onEnd(text: String) = edit { copy(end = text.dayMonth()) }
    fun onPrice(text: String) = edit { copy(price = text.filter { it.isDigit() || it == ',' || it == '.' }.take(7)) }
    fun onCapacity(text: String) = edit { copy(capacity = text.filter(Char::isDigit).take(6)) }

    private fun String.dayMonth() = filter { it.isDigit() || it == '/' }.take(5)

    private fun edit(change: SkiSettingsUiState.() -> SkiSettingsUiState) {
        if (!_state.value.busy) _state.update { it.change().copy(saved = false, error = null) }
    }

    /** Salva tutti i campi; uno vuoto toglie il valore. */
    fun save() {
        val current = _state.value
        val resort = current.resort
        if (!current.canSave || resort == null) return
        _state.update { it.copy(busy = true, saved = false, error = null) }
        viewModelScope.launch {
            val request = UpdateSkiResortSettingsRequest(
                dailyCapacity = current.capacity.toIntOrNull(),
                pricePerDayCents = if (current.price.isBlank()) null else parseEuroToCents(current.price),
                seasonEnd = parseDayMonth(current.end),
                seasonStart = parseDayMonth(current.start),
            )
            ski.updateSettings(resortId, resort.version, request).fold(
                onSuccess = { updated -> _state.update { it.filledWith(updated).copy(busy = false, saved = true) } },
                onFailure = { error ->
                    val fresh = if (error.slug() == "concurrent-modification") ski.fresh(resortId).getOrNull() else null
                    _state.update { state ->
                        when {
                            fresh != null -> state.filledWith(fresh).copy(busy = false, error = UiMessage(Res.string.ski_manage_reloaded))
                            error.slug() == "capacity-exceeded" -> state.copy(busy = false, error = UiMessage(Res.string.ski_settings_capacity_sold))
                            else -> state.copy(busy = false, error = error.toUiMessage())
                        }
                    }
                },
            )
        }
    }
}

/** Scelta del gestore: lasciar valere la stagione, aprire o chiudere. */
enum class SkiOverrideChoice { SEASON, OPEN, CLOSED }

/** Stato della schermata "Apri o chiudi". */
data class SkiOverrideUiState(
    val resort: SkiResortResponse? = null,
    val loadError: UiMessage? = null,
    val choice: SkiOverrideChoice = SkiOverrideChoice.SEASON,
    val until: LocalDate? = null,
    val untilValid: Boolean = true,
    val busy: Boolean = false,
    val saved: Boolean = false,
    val error: UiMessage? = null,
) {
    val canSave: Boolean get() = resort != null && !busy && (choice == SkiOverrideChoice.SEASON || until != null && untilValid)
}

/** ViewModel dell'apertura o chiusura manuale dell'impianto [resortId]. */
class SkiOverrideViewModel(
    private val resortId: String,
    private val ski: SkiRepository,
    private val today: () -> LocalDate = ::skiToday,
) : ViewModel() {
    private val _state = MutableStateFlow(SkiOverrideUiState())
    val state: StateFlow<SkiOverrideUiState> = _state.asStateFlow()

    init {
        load()
    }

    /** Legge l'impianto dal server. */
    fun load() {
        _state.update { it.copy(loadError = null) }
        viewModelScope.launch {
            ski.fresh(resortId).fold(
                onSuccess = { resort -> _state.update { it.filledWith(resort) } },
                onFailure = { error -> _state.update { it.copy(loadError = error.toUiMessage()) } },
            )
        }
    }

    private fun SkiOverrideUiState.filledWith(resort: SkiResortResponse): SkiOverrideUiState {
        val manual = resort.statusReason == SkiResortResponse.StatusReason.MANAGER
        return copy(
            resort = resort,
            choice = when {
                manual && resort.status == SkiResortResponse.Status.OPEN -> SkiOverrideChoice.OPEN
                manual && resort.status == SkiResortResponse.Status.CLOSED -> SkiOverrideChoice.CLOSED
                else -> SkiOverrideChoice.SEASON
            },
            until = resort.overrideUntil ?: today(),
            untilValid = true,
        )
    }

    fun onChoice(choice: SkiOverrideChoice) = edit { copy(choice = choice) }

    fun onUntil(date: LocalDate) =
        edit { copy(until = date, untilValid = date >= today() && date <= today().plus(DatePeriod(days = MAX_SKI_DAYS_AHEAD))) }

    private fun edit(change: SkiOverrideUiState.() -> SkiOverrideUiState) {
        if (!_state.value.busy) _state.update { it.change().copy(saved = false, error = null) }
    }

    /** Salva la scelta. */
    fun save() {
        val current = _state.value
        val resort = current.resort
        if (!current.canSave || resort == null) return
        _state.update { it.copy(busy = true, saved = false, error = null) }
        viewModelScope.launch {
            val status = when (current.choice) {
                SkiOverrideChoice.SEASON -> null
                SkiOverrideChoice.OPEN -> SkiResortOverrideRequest.Status.OPEN
                SkiOverrideChoice.CLOSED -> SkiResortOverrideRequest.Status.CLOSED
            }
            ski.setOverride(resortId, resort.version, status, current.until.takeIf { status != null }).fold(
                onSuccess = { updated -> _state.update { it.filledWith(updated).copy(busy = false, saved = true) } },
                onFailure = { error ->
                    val fresh = if (error.slug() == "concurrent-modification") ski.fresh(resortId).getOrNull() else null
                    _state.update { state ->
                        if (fresh != null) state.filledWith(fresh).copy(busy = false, error = UiMessage(Res.string.ski_manage_reloaded))
                        else state.copy(busy = false, error = error.toUiMessage())
                    }
                },
            )
        }
    }
}
