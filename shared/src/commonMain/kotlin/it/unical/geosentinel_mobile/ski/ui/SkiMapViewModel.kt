// ViewModel degli impianti sciistici sulla mappa principale: li legge dalla cache e la aggiorna quando la mappa si ferma.
package it.unical.geosentinel_mobile.ski.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.unical.geosentinel_mobile.api.model.SkiResortResponse
import it.unical.geosentinel_mobile.core.location.GeoBounds
import it.unical.geosentinel_mobile.core.location.within
import it.unical.geosentinel_mobile.ski.data.SkiRepository
import it.unical.geosentinel_mobile.trail.ui.TrailMapViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * Impianti sulla mappa, anche per l'ospite. Come per sentieri e POI si legge la cache dell'area (quindi anche offline) e
 * si chiede al server solo se la vista esce dall'area già caricata. Gli errori non si mostrano: l'avviso dei sentieri
 * segnala già la rete assente.
 */
class SkiMapViewModel(private val ski: SkiRepository) : ViewModel() {

    /** Vista della mappa. [limit] è il riquadro di 50 km attorno all'utente; null vuol dire nessun limite. */
    private data class Request(val bounds: GeoBounds, val zoom: Double, val limit: GeoBounds?) {
        val view: GeoBounds? get() = bounds.within(limit)
        val area: GeoBounds? get() = view?.expandedBy(Margin)?.within(limit)
    }

    private val _state = MutableStateFlow<List<SkiResortResponse>>(emptyList())
    val state: StateFlow<List<SkiResortResponse>> = _state.asStateFlow()

    private val requests = MutableStateFlow<Request?>(null)
    /** Area già caricata per intero. */
    private var loaded: GeoBounds? = null

    init {
        viewModelScope.launch {
            requests.filterNotNull().collectLatest { request ->
                val area = request.area
                if (area == null) _state.value = emptyList() else ski.observeIn(area).collect { _state.value = it }
            }
        }
        viewModelScope.launch {
            requests.filterNotNull().collectLatest { request ->
                delay(Debounce)
                load(request)
            }
        }
    }

    /** Chiamata quando la mappa si ferma. */
    fun onCameraIdle(bounds: GeoBounds, zoom: Double, limit: GeoBounds? = null) {
        if (bounds.isValid) requests.value = Request(bounds, zoom, limit)
    }

    private suspend fun load(request: Request) {
        // Sotto la soglia la lista resta: la nasconde la mappa in dissolvenza.
        if (request.zoom < MinZoom) return
        val view = request.view ?: return
        val area = request.area ?: return
        if (loaded?.contains(view) == true) return
        ski.refreshIn(area).onSuccess { complete -> loaded = area.takeIf { complete } }
    }

    companion object {
        /** Tempo di mappa ferma prima di caricare. */
        val Debounce = 400.milliseconds
        /** Zoom minimo, lo stesso di tutti gli elementi della mappa. */
        const val MinZoom = TrailMapViewModel.MinTrailZoom
        private const val Margin = 0.5
    }
}
