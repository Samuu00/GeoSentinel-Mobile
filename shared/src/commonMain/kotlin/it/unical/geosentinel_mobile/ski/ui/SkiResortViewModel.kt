// ViewModel della pagina di un impianto sciistico: dati dalla cache aggiornati dalla rete e disponibilità dei prossimi
// giorni.
package it.unical.geosentinel_mobile.ski.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.ski_reason_closed_until
import geosentinel_mobile.shared.generated.resources.ski_reason_in_season
import geosentinel_mobile.shared.generated.resources.ski_reason_not_configured
import geosentinel_mobile.shared.generated.resources.ski_reason_offline
import geosentinel_mobile.shared.generated.resources.ski_reason_open_until
import geosentinel_mobile.shared.generated.resources.ski_reason_out_of_season
import it.unical.geosentinel_mobile.api.model.SkiResortResponse
import it.unical.geosentinel_mobile.core.network.ApiError
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.network.safely
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.refuge.ui.toUiMessage
import it.unical.geosentinel_mobile.ski.data.SkiDay
import it.unical.geosentinel_mobile.ski.data.SkiRepository
import it.unical.geosentinel_mobile.ski.data.SkiZone
import it.unical.geosentinel_mobile.ski.data.skiToday
import it.unical.geosentinel_mobile.trail.ui.Section
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource

/** Giorni mostrati nella pagina a partire da oggi. */
const val SKI_STRIP_DAYS = 14

/** Stato mostrato di un impianto. */
enum class ShownStatus { OPEN, CLOSED, UNKNOWN }

/** Stato con il motivo; [until] è la data da inserire nel testo del motivo, se serve. */
data class ResortStatus(val status: ShownStatus, val reason: StringResource?, val until: LocalDate? = null)

/**
 * Stato da mostrare. Il server lo calcola per il giorno della risposta: se la copia salvata non è di oggi ([today]) non
 * vale più, e un impianto chiuso non deve risultare aperto solo perché manca la rete.
 */
fun SkiResortResponse.shownStatus(confirmedOn: LocalDate, today: LocalDate): ResortStatus {
    if (confirmedOn != today) return ResortStatus(ShownStatus.UNKNOWN, Res.string.ski_reason_offline)
    val manager = statusReason == SkiResortResponse.StatusReason.MANAGER && overrideUntil != null
    return when (status) {
        SkiResortResponse.Status.OPEN ->
            if (manager) ResortStatus(ShownStatus.OPEN, Res.string.ski_reason_open_until, overrideUntil)
            else ResortStatus(ShownStatus.OPEN, Res.string.ski_reason_in_season)
        SkiResortResponse.Status.CLOSED ->
            if (manager) ResortStatus(ShownStatus.CLOSED, Res.string.ski_reason_closed_until, overrideUntil)
            else ResortStatus(ShownStatus.CLOSED, Res.string.ski_reason_out_of_season)
        SkiResortResponse.Status.UNKNOWN -> ResortStatus(ShownStatus.UNKNOWN, Res.string.ski_reason_not_configured)
        SkiResortResponse.Status.unknown_default_open_api -> ResortStatus(ShownStatus.UNKNOWN, null)
    }
}

/** Stato della pagina. [resort] è null finché non c'è né in cache né dalla rete. */
data class SkiResortUiState(
    val resort: SkiResortResponse? = null,
    val status: ResortStatus = ResortStatus(ShownStatus.UNKNOWN, null),
    val error: UiMessage? = null,
    val days: Section<List<SkiDay>> = Section.Loading,
) {
    /** "Prenota" compare solo se nei prossimi giorni c'è un giorno aperto con posti: fuori stagione no. */
    val canBook: Boolean
        get() = resort?.dailyCapacity != null && (days as? Section.Loaded)?.value?.any { it.fits(1) } == true
}

/** ViewModel della pagina dell'impianto [resortId]. */
class SkiResortViewModel(
    private val resortId: String,
    private val ski: SkiRepository,
    private val today: () -> LocalDate = ::skiToday,
) : ViewModel() {

    private val _state = MutableStateFlow(SkiResortUiState())
    val state: StateFlow<SkiResortUiState> = _state.asStateFlow()

    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            ski.observe(resortId).collect { cached ->
                _state.update {
                    it.copy(
                        resort = cached?.value,
                        status = cached?.let { c -> c.value.shownStatus(c.updatedAt.toLocalDateTime(SkiZone).date, today()) }
                            ?: ResortStatus(ShownStatus.UNKNOWN, null),
                    )
                }
            }
        }
    }

    /** Rilegge impianto e giorni; si chiama a ogni ritorno sulla pagina. */
    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _state.update { it.copy(error = null) }
            launch {
                ski.refresh(resortId).onFailure { failure ->
                    // Con una copia in cache la pagina resta; senza (o se l'impianto non esiste più) c'è l'errore.
                    val gone = (failure as? ApiException)?.error is ApiError.NotFound
                    if (gone || _state.value.resort == null) _state.update { it.copy(error = failure.toUiMessage()) }
                }
            }
            val days = safely { ski.availability(resortId, today(), SKI_STRIP_DAYS) }
            _state.update { state ->
                state.copy(days = days.fold({ Section.Loaded(it) }, { Section.Failed(it.toUiMessage()) }))
            }
        }
    }
}
