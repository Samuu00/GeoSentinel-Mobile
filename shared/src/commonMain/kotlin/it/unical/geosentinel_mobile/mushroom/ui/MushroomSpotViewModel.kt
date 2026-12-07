// ViewModel della pagina di un posto dei funghi: il posto, i suoi post a pagine (diario se privato, feed se pubblico),
// la pubblicazione di una foto e, per il proprietario, visibilità e cancellazione.
package it.unical.geosentinel_mobile.mushroom.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.error_generic
import geosentinel_mobile.shared.generated.resources.error_media_unsupported_type
import geosentinel_mobile.shared.generated.resources.report_photo_unreadable
import it.unical.geosentinel_mobile.api.model.InitUploadRequest
import it.unical.geosentinel_mobile.api.model.MediaResponse
import it.unical.geosentinel_mobile.api.model.SpeciesResponse
import it.unical.geosentinel_mobile.api.model.SpotPostResponse
import it.unical.geosentinel_mobile.api.model.SpotResponse
import it.unical.geosentinel_mobile.core.network.ApiError
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.network.safely
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.core.ui.uiMessage
import it.unical.geosentinel_mobile.media.data.MediaRepository
import it.unical.geosentinel_mobile.media.data.MediaTarget
import it.unical.geosentinel_mobile.media.data.MediaUploader
import it.unical.geosentinel_mobile.mushroom.data.MushroomRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * @property spot il posto, null finché non arriva.
 * @property error errore del caricamento della pagina; [message] quello di un'azione.
 * @property busy visibilità o cancellazione del posto in corso; [deletingPostId] cancellazione di un post.
 * @property gone il posto non c'è più (cancellato o non più visibile): la pagina si chiude.
 */
data class MushroomSpotState(
    val spot: SpotResponse? = null,
    val posts: List<SpotPostResponse> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val endReached: Boolean = false,
    val error: UiMessage? = null,
    val uploading: Boolean = false,
    val busy: Boolean = false,
    val deletingPostId: String? = null,
    val message: UiMessage? = null,
    val gone: Boolean = false,
) {
    override fun toString() = "MushroomSpotState(spot=${spot?.id}, posts=${posts.size}, loading=$loading, error=$error)"
}

class MushroomSpotViewModel(
    private val spotId: String,
    private val mushrooms: MushroomRepository,
    private val media: MediaRepository,
    private val uploader: MediaUploader,
) : ViewModel() {

    private val _state = MutableStateFlow(MushroomSpotState())
    val state: StateFlow<MushroomSpotState> = _state.asStateFlow()

    /** Specie per codice, per il nome del posto. */
    val species: StateFlow<Map<String, SpeciesResponse>> =
        mushrooms.species.map { list -> list.associateBy { it.code } }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private var nextPage = 0
    private var postsJob: Job? = null

    init {
        viewModelScope.launch { mushrooms.refreshSpecies() }
        reload()
    }

    /** Rilegge posto e prima pagina dei post (all'apertura, dopo un'azione, con "Riprova"). */
    fun reload() {
        viewModelScope.launch {
            mushrooms.get(spotId).fold(
                onSuccess = { spot -> _state.update { it.copy(spot = spot, error = null) } },
                onFailure = { e ->
                    if (e.isNotFound()) _state.update { it.copy(gone = true) } else _state.update { it.copy(loading = false, error = e.toMessage()) }
                    return@launch
                },
            )
            loadPosts(reset = true)
        }
    }

    /** Pagina successiva dei post; [retry] riprova dopo un errore (dallo scorrimento non si riprova da soli). */
    fun loadMore(retry: Boolean = false) {
        val s = _state.value
        if (s.loading || s.loadingMore || s.endReached || (s.error != null && !retry)) return
        _state.update { it.copy(loadingMore = true, error = null) }
        loadPosts(reset = false)
    }

    private fun loadPosts(reset: Boolean) {
        if (reset) postsJob?.cancel()
        val page = if (reset) 0 else nextPage
        postsJob = viewModelScope.launch {
            val result = mushrooms.posts(spotId, page)
            result.onSuccess { nextPage = page + 1 }
            _state.update { s ->
                result.fold(
                    onSuccess = { paged ->
                        // Paginazione a offset: un post arrivato nel frattempo farebbe ricomparire l'ultimo della pagina prima.
                        val posts = if (reset) paged.content else (s.posts + paged.content).distinctBy { it.id }
                        s.copy(posts = posts, endReached = page + 1 >= paged.page.totalPages || paged.content.isEmpty(), loading = false, loadingMore = false, error = null)
                    },
                    onFailure = { e -> if (e.isNotFound()) s.copy(gone = true) else s.copy(loading = false, loadingMore = false, error = e.toMessage()) },
                )
            }
        }
    }

    /**
     * Pubblica una foto sul posto. [encode] ricodifica l'immagine in un JPEG senza EXIF (niente coordinate del telefono
     * nel file). Dopo il caricamento si rileggono posto e post: la copertina e l'URL firmato arrivano dal server.
     */
    fun addPhoto(encode: suspend () -> ByteArray) {
        if (_state.value.uploading) return
        _state.update { it.copy(uploading = true, message = null) }
        viewModelScope.launch {
            val jpeg = try {
                encode()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(uploading = false, message = UiMessage(Res.string.report_photo_unreadable)) }
                return@launch
            }
            val result = safely { uploader.upload(jpeg, MediaTarget(InitUploadRequest.EntityType.MUSHROOM_SPOT, spotId)) }
            _state.update { s ->
                s.copy(
                    uploading = false,
                    message = result.fold(
                        // Un file che non risulta un'immagine finisce in quarantena: non compare e si avvisa.
                        onSuccess = { if (it.status == MediaResponse.Status.READY) null else UiMessage(Res.string.error_media_unsupported_type) },
                        onFailure = { it.toMessage() },
                    ),
                )
            }
            // Un 404 vuol dire che il posto non c'è più o non è più visibile: reload chiude la pagina.
            if (result.isSuccess || result.exceptionOrNull()?.isNotFound() == true) reload()
        }
    }

    /** Cancella un post (proprio, o di altri sul proprio posto); un 404 vuol dire che non c'era già più. */
    fun deletePost(id: String) {
        if (_state.value.deletingPostId != null) return
        _state.update { it.copy(deletingPostId = id, message = null) }
        viewModelScope.launch {
            val result = media.delete(id).recoverCatching { e -> if (!e.isNotFound()) throw e }
            _state.update { s ->
                s.copy(
                    deletingPostId = null,
                    posts = if (result.isSuccess) s.posts.filterNot { it.id == id } else s.posts,
                    message = result.exceptionOrNull()?.toMessage(),
                )
            }
            // La copertina può essere cambiata, e con la paginazione a offset la pagina dopo salterebbe un post.
            if (result.isSuccess) reload()
        }
    }

    /** Il proprietario rende il posto pubblico (feed) o privato (diario); i post si rileggono con i nuovi URL. */
    fun setPublic(public: Boolean) = act {
        mushrooms.setPublic(spotId, public).map { reload() }
    }

    /** Il proprietario cancella il posto con tutti i post; poi la pagina si chiude. */
    fun deleteSpot() = act {
        mushrooms.delete(spotId).recoverCatching { e -> if (!e.isNotFound()) throw e }
            .map { _state.update { it.copy(gone = true) } }
    }

    private fun act(block: suspend () -> Result<Unit>) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val result = block()
            _state.update { it.copy(busy = false, message = result.exceptionOrNull()?.toMessage()) }
        }
    }

    private fun Throwable.isNotFound() = (this as? ApiException)?.error is ApiError.NotFound
    private fun Throwable.toMessage(): UiMessage = (this as? ApiException)?.error?.uiMessage() ?: UiMessage(Res.string.error_generic)
}
