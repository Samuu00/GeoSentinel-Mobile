// ViewModel del riconoscimento dei funghi (M16): prepara il modello (scaricato e verificato da
// MushroomModelRepository) e analizza una foto alla volta sul telefono, senza mandarla al server.
package it.unical.geosentinel_mobile.mushroom.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.error_generic
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_photo_failed
import geosentinel_mobile.shared.generated.resources.mushroom_recognize_photo_too_small
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.core.ui.uiMessage
import it.unical.geosentinel_mobile.media.data.PickedImage
import it.unical.geosentinel_mobile.mushroom.data.InstalledModel
import it.unical.geosentinel_mobile.mushroom.data.MushroomClassifier
import it.unical.geosentinel_mobile.mushroom.data.MushroomModelRepository
import it.unical.geosentinel_mobile.mushroom.data.Recognition
import it.unical.geosentinel_mobile.mushroom.data.RgbImage
import it.unical.geosentinel_mobile.mushroom.data.modelImage
import it.unical.geosentinel_mobile.mushroom.data.onDeviceRecognitionSupported
import it.unical.geosentinel_mobile.mushroom.data.preprocess
import it.unical.geosentinel_mobile.mushroom.data.recognize
import it.unical.geosentinel_mobile.mushroom.data.resizeShortSide
import it.unical.geosentinel_mobile.mushroom.data.softmax
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Stato del modello sul telefono. */
sealed interface ModelState {
    data object Loading : ModelState

    /** Questa piattaforma non esegue ancora il modello (iOS). */
    data object Unsupported : ModelState

    /** Il server non ha un modello attivo e sul telefono non ce n'è uno salvato. */
    data object Unavailable : ModelState

    data class Failed(val message: UiMessage) : ModelState

    data class Ready(val model: InstalledModel) : ModelState
}

/** @property photo la foto analizzata (lato corto ridotto per il modello), mostrata nel foglio del risultato. */
data class RecognizeState(
    val model: ModelState = ModelState.Loading,
    val analysing: Boolean = false,
    val result: Recognition? = null,
    val photo: RgbImage? = null,
    val error: UiMessage? = null,
)

/** Il lato corto della foto è più piccolo dell'ingresso del modello. */
private class PhotoTooSmallException : Exception()

class RecognizeMushroomViewModel(private val models: MushroomModelRepository) : ViewModel() {

    private val _state = MutableStateFlow(RecognizeState())
    val state: StateFlow<RecognizeState> = _state.asStateFlow()

    // La sessione del runtime si apre alla prima foto e resta aperta finché c'è la schermata; il mutex la protegge
    // anche da onCleared mentre un'analisi è in corso.
    private val sessionLock = Mutex()
    private var classifier: MushroomClassifier? = null
    private var classifierPath: String? = null

    init {
        loadModel()
    }

    fun loadModel() {
        if (!onDeviceRecognitionSupported) {
            _state.update { it.copy(model = ModelState.Unsupported) }
            return
        }
        _state.update { it.copy(model = ModelState.Loading) }
        viewModelScope.launch {
            // Offline first: il modello salvato si usa subito, l'allineamento con il server avviene dopo, senza
            // bloccare la schermata (offline o col server spento la richiesta può durare decine di secondi).
            models.installed()?.let { saved -> _state.update { it.copy(model = ModelState.Ready(saved)) } }
            val next = models.update().fold(
                onSuccess = { it?.let(ModelState::Ready) ?: ModelState.Unavailable },
                onFailure = { e -> ModelState.Failed((e as? ApiException)?.error?.uiMessage() ?: UiMessage(Res.string.error_generic)) },
            )
            // Un modello già pronto non si toglie per un errore di rete.
            _state.update { s -> if (next !is ModelState.Ready && s.model is ModelState.Ready) s else s.copy(model = next) }
        }
    }

    /** Analizza una foto, sul telefono: la foto non lascia mai il dispositivo. */
    fun analyse(photo: PickedImage) {
        // I pulsanti delle foto esistono solo con il modello pronto e sono spenti durante un'analisi.
        val model = (_state.value.model as? ModelState.Ready)?.model ?: return
        if (_state.value.analysing) return
        _state.update { it.copy(analysing = true, error = null) }
        viewModelScope.launch {
            val outcome = try {
                Result.success(run(model, photo))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            _state.update { s ->
                outcome.fold(
                    onSuccess = { (photo, result) -> s.copy(analysing = false, result = result, photo = photo) },
                    onFailure = { e ->
                        val text = if (e is PhotoTooSmallException) Res.string.mushroom_recognize_photo_too_small else Res.string.mushroom_recognize_photo_failed
                        s.copy(analysing = false, result = null, photo = null, error = UiMessage(text))
                    },
                )
            }
        }
    }

    private suspend fun run(model: InstalledModel, photo: PickedImage): Pair<RgbImage, Recognition> {
        val input = model.info.input
        val image = modelImage(photo)
        if (minOf(image.width, image.height) < minOf(input.width, input.height)) throw PhotoTooSmallException()
        return withContext(Dispatchers.Default) {
            val resized = resizeShortSide(image, input.resize)
            val tensor = preprocess(resized, input)
            val logits = sessionLock.withLock {
                if (classifierPath != model.path) {
                    classifier?.close()
                    classifier = MushroomClassifier(model.path)
                    classifierPath = model.path
                }
                classifier!!.logits(tensor, input.width, input.height)
            }
            resized to recognize(softmax(logits), model.info.classes, model.info.threshold)
        }
    }

    /** Chiude il foglio del risultato. */
    fun dismissResult() = _state.update { it.copy(result = null, photo = null) }

    // GlobalScope perché viewModelScope è già annullato: il lancio dura solo fino alla chiusura della sessione.
    @OptIn(DelicateCoroutinesApi::class)
    override fun onCleared() {
        // Un'analisi in corso tiene il mutex: la sessione si chiude dopo, mai mentre il runtime la usa.
        GlobalScope.launch(Dispatchers.Default) {
            sessionLock.withLock {
                classifier?.close()
                classifier = null
            }
        }
    }
}
