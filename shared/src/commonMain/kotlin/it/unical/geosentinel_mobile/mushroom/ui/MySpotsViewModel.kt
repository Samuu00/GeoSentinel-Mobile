// ViewModel di "I miei posti": i posti dei funghi dell'utente, a pagine, con la copertina di ciascuno.
package it.unical.geosentinel_mobile.mushroom.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.error_generic
import it.unical.geosentinel_mobile.api.model.SpeciesResponse
import it.unical.geosentinel_mobile.api.model.SpotResponse
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.core.ui.uiMessage
import it.unical.geosentinel_mobile.mushroom.data.MushroomRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** @property error errore del caricamento. */
data class MySpotsState(
    val items: List<SpotResponse> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val refreshing: Boolean = false,
    val endReached: Boolean = false,
    val error: UiMessage? = null,
) {
    override fun toString() = "MySpotsState(items=${items.size}, loading=$loading, endReached=$endReached, error=$error)"
}

class MySpotsViewModel(private val mushrooms: MushroomRepository) : ViewModel() {

    private val _state = MutableStateFlow(MySpotsState(loading = true))
    val state: StateFlow<MySpotsState> = _state.asStateFlow()

    /** Specie per codice, per scrivere il nome accanto al posto. */
    val species: StateFlow<Map<String, SpeciesResponse>> =
        mushrooms.species.map { list -> list.associateBy { it.code } }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private var nextPage = 0
    private var loadJob: Job? = null

    init {
        viewModelScope.launch { mushrooms.refreshSpecies() }
        load(reset = true)
    }

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.loadingMore || s.refreshing || s.endReached || s.error != null) return
        _state.update { it.copy(loadingMore = true) }
        load(reset = false)
    }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true, error = null) }
        load(reset = true)
    }

    fun retry() {
        val s = _state.value
        if (s.loading || s.loadingMore || s.refreshing) return
        _state.update { it.copy(loading = s.items.isEmpty(), loadingMore = s.items.isNotEmpty(), error = null) }
        load(reset = s.items.isEmpty())
    }

    /** Rilettura silenziosa al ritorno sulla griglia (dopo la pagina di un posto), solo se la prima pagina c'è già. */
    fun refreshIfLoaded() {
        val s = _state.value
        if (s.loading || s.refreshing || s.items.isEmpty()) return
        load(reset = true)
    }

    private fun load(reset: Boolean) {
        if (reset) loadJob?.cancel()
        val page = if (reset) 0 else nextPage
        loadJob = viewModelScope.launch {
            val result = mushrooms.mine(page)
            result.onSuccess { nextPage = page + 1 }
            _state.update { s ->
                result.fold(
                    onSuccess = { paged ->
                        // Paginazione a offset: un posto aggiunto nel frattempo farebbe ricomparire l'ultimo della pagina prima.
                        val items = if (reset) paged.content else (s.items + paged.content).distinctBy { it.id }
                        s.copy(items = items, endReached = page + 1 >= paged.page.totalPages || paged.content.isEmpty(), loading = false, loadingMore = false, refreshing = false, error = null)
                    },
                    onFailure = { e -> s.copy(loading = false, loadingMore = false, refreshing = false, error = e.toMessage()) },
                )
            }
        }
    }

    private fun Throwable.toMessage(): UiMessage = (this as? ApiException)?.error?.uiMessage() ?: UiMessage(Res.string.error_generic)
}
