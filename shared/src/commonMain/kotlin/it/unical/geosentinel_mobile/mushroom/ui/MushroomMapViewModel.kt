// ViewModel del livello "Posti dei funghi" sulla mappa: legge i posti visibili all'utente solo dalla rete, senza cache.
package it.unical.geosentinel_mobile.mushroom.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.error_generic
import it.unical.geosentinel_mobile.api.model.SpotResponse
import it.unical.geosentinel_mobile.core.location.GeoBounds
import it.unical.geosentinel_mobile.core.location.within
import it.unical.geosentinel_mobile.core.network.ApiError
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.core.ui.uiMessage
import it.unical.geosentinel_mobile.mushroom.data.MushroomRepository
import it.unical.geosentinel_mobile.trail.ui.TrailMapViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * Stato del livello.
 *
 * @property spots i posti dell'area inquadrata.
 * @property selected il posto toccato, di cui si mostra la card.
 * @property busy "Nascondi" in corso.
 * @property message esito di un'azione da mostrare nella card (per esempio un errore di "Nascondi").
 */
data class MushroomMapState(
    val spots: List<SpotResponse> = emptyList(),
    val selected: SpotResponse? = null,
    val busy: Boolean = false,
    val message: UiMessage? = null,
) {
    /** Per i log: solo il numero dei posti, mai posizioni o note. */
    override fun toString() = "MushroomMapState(spots=${spots.size}, selected=${selected != null}, busy=$busy)"
}

/**
 * Posti sulla mappa. Il livello è spento di default e c'è solo per l'utente loggato: [setOwner] riceve l'id
 * dell'utente (null = spento) e a ogni cambio svuota tutto, così dopo un cambio di account non restano i posti
 * privati di quello precedente.
 */
class MushroomMapViewModel(private val mushrooms: MushroomRepository) : ViewModel() {

    private val _state = MutableStateFlow(MushroomMapState())
    val state: StateFlow<MushroomMapState> = _state.asStateFlow()

    private var owner: String? = null
    private var lastView: GeoBounds? = null
    private var loadJob: Job? = null

    /** Accende il livello per [userId], o lo spegne con null. */
    fun setOwner(userId: String?) {
        if (userId == owner) return
        owner = userId
        loadJob?.cancel()
        _state.value = MushroomMapState()
        if (userId != null) lastView?.let { load(it, debounce = false) }
    }

    /**
     * Chiamata quando la mappa si ferma; sotto lo zoom dei sentieri non si carica nulla. [limit] è lo stesso degli altri
     * livelli (i 50 km attorno all'utente, o al centro della mappa senza posizione): si cerca solo nella parte della vista
     * che ci sta dentro, e se la vista ne è tutta fuori la mappa non mostra posti, come per i sentieri.
     */
    fun onCameraIdle(view: GeoBounds, zoom: Double, limit: GeoBounds? = null) {
        if (!view.isValid || zoom < TrailMapViewModel.MinTrailZoom) return
        val inside = view.within(limit)
        lastView = inside
        if (inside == null) {
            loadJob?.cancel()
            _state.update { it.copy(spots = emptyList(), selected = null) }
            return
        }
        if (owner != null) load(inside, debounce = true)
    }

    /** Rilegge l'ultima area, per esempio dopo aver creato un posto. */
    fun reload() {
        val view = lastView ?: return
        if (owner != null) load(view, debounce = false)
    }

    fun select(id: String) = _state.update { s -> s.copy(selected = s.spots.firstOrNull { it.id == id }, message = null) }

    fun clearSelection() = _state.update { it.copy(selected = null, message = null) }

    /** "Nascondi" del gestore: il posto sparisce dalla mappa, che il server non lo mostra più agli altri. */
    fun hide(id: String) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        val forOwner = owner
        viewModelScope.launch {
            val result = mushrooms.hide(id)
            // Nel frattempo è cambiato utente: setOwner ha già svuotato lo stato, che non va toccato.
            if (owner != forOwner) return@launch
            // Con 404 il posto non è più pubblico (o non esiste): dalla mappa sparisce lo stesso.
            val gone = result.isSuccess || (result.exceptionOrNull() as? ApiException)?.error is ApiError.NotFound
            if (gone) {
                _state.update { s -> s.copy(spots = s.spots.filterNot { it.id == id }, selected = null, busy = false) }
            } else {
                _state.update { it.copy(busy = false, message = result.exceptionOrNull()?.message()) }
            }
        }
    }

    private fun load(view: GeoBounds, debounce: Boolean) {
        loadJob?.cancel()
        val forOwner = owner
        loadJob = viewModelScope.launch {
            if (debounce) delay(Debounce)
            // Gli errori non si mostrano: l'avviso dei sentieri segnala già la rete assente.
            mushrooms.nearby(view.center, view.radiusMeters).onSuccess { found ->
                if (owner != forOwner) return@onSuccess
                // Il server cerca in un cerchio che contiene il rettangolo: si tengono solo i posti dentro il rettangolo,
                // così non compaiono posti oltre il limite vicino ai suoi bordi.
                val spots = found.filter { it.location.lat in view.minLat..view.maxLat && it.location.lon in view.minLon..view.maxLon }
                _state.update { s -> s.copy(spots = spots, selected = s.selected?.let { sel -> spots.firstOrNull { it.id == sel.id } }) }
            }
        }
    }

    private fun Throwable.message(): UiMessage = (this as? ApiException)?.error?.uiMessage() ?: UiMessage(Res.string.error_generic)

    private companion object {
        val Debounce = 400.milliseconds
    }
}
