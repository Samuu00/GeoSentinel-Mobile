// ViewModel del form "Nuovo posto dei funghi".
package it.unical.geosentinel_mobile.mushroom.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.error_generic
import geosentinel_mobile.shared.generated.resources.mushroom_limit_reached
import geosentinel_mobile.shared.generated.resources.mushroom_note_too_long
import it.unical.geosentinel_mobile.api.model.SpeciesResponse
import it.unical.geosentinel_mobile.core.location.GeoPoint
import it.unical.geosentinel_mobile.core.network.ApiError
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.core.ui.uiMessage
import it.unical.geosentinel_mobile.mushroom.data.MushroomRepository
import it.unical.geosentinel_mobile.mushroom.data.SPOT_NOTE_MAX
import it.unical.geosentinel_mobile.mushroom.data.spotRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * Stato del form. [public] parte spento: un posto nuovo è privato finché l'utente non sceglie altrimenti.
 *
 * @property done il posto è stato creato: la schermata si chiude.
 */
data class CreateSpotState(
    val location: GeoPoint,
    val speciesCode: String? = null,
    val foundOn: LocalDate,
    val note: String = "",
    val public: Boolean = false,
    val submitting: Boolean = false,
    val noteError: UiMessage? = null,
    val error: UiMessage? = null,
    val done: Boolean = false,
) {
    /** Per i log: niente posizione né nota. */
    override fun toString() = "CreateSpotState(species=$speciesCode, public=$public, submitting=$submitting, done=$done)"
}

/** Oltre quest'attesa un 429 della creazione è il limite dei 30 posti al giorno. */
private const val DAILY_LIMIT_MIN_WAIT_SECONDS = 3600L

class CreateSpotViewModel(
    start: GeoPoint,
    private val mushrooms: MushroomRepository,
    val today: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
) : ViewModel() {

    private val _state = MutableStateFlow(CreateSpotState(location = start, foundOn = today))
    val state: StateFlow<CreateSpotState> = _state.asStateFlow()

    /** Catalogo per la scelta della specie (facoltativa). */
    val species: StateFlow<List<SpeciesResponse>> = mushrooms.species.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch { mushrooms.refreshSpecies() }
    }

    fun onLocationChange(at: GeoPoint) = _state.update { it.copy(location = at) }
    /** Un secondo tocco sulla specie scelta la toglie. */
    fun onSpeciesChange(code: String) = _state.update { it.copy(speciesCode = code.takeUnless { c -> c == it.speciesCode }) }
    fun onDateChange(day: LocalDate) = _state.update { it.copy(foundOn = day) }
    fun onNoteChange(text: String) = _state.update { it.copy(note = text, noteError = null) }
    fun onPublicChange(public: Boolean) = _state.update { it.copy(public = public) }

    fun submit() {
        val s = _state.value
        if (s.submitting) return
        if (s.note.trim().length > SPOT_NOTE_MAX) {
            _state.update { it.copy(noteError = UiMessage(Res.string.mushroom_note_too_long, SPOT_NOTE_MAX)) }
            return
        }
        _state.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            mushrooms.create(spotRequest(s.location, s.speciesCode, s.foundOn, s.note, s.public))
                .onSuccess { _state.update { it.copy(submitting = false, done = true) } }
                .onFailure { e ->
                    val error = (e as? ApiException)?.error
                    // Il 429 del limite giornaliero ha un'attesa fino a mezzanotte: si dice "domani", non i secondi. Un 429
                    // breve viene invece dal rate limit generale e usa il messaggio di sempre.
                    val message = when {
                        error is ApiError.RateLimited && (error.retryAfterSeconds ?: 0) > DAILY_LIMIT_MIN_WAIT_SECONDS ->
                            UiMessage(Res.string.mushroom_limit_reached)
                        error != null -> error.uiMessage()
                        else -> UiMessage(Res.string.error_generic)
                    }
                    _state.update { it.copy(submitting = false, error = message) }
                }
        }
    }
}
