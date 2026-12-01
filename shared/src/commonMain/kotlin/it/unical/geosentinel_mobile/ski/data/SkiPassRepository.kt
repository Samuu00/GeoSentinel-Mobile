// Skipass dell'utente: prenotazione con l'outbox, elenco, pagamento e annullamento.
package it.unical.geosentinel_mobile.ski.data

import io.ktor.client.HttpClient
import it.unical.geosentinel_mobile.api.SkiPassesApi
import it.unical.geosentinel_mobile.api.model.BookSkiPassRequest
import it.unical.geosentinel_mobile.api.model.PagedModelSkiPassResponse
import it.unical.geosentinel_mobile.api.model.SkiPassResponse
import it.unical.geosentinel_mobile.api.model.StartSkiPassCheckoutRequest
import it.unical.geosentinel_mobile.core.db.ActionKind
import it.unical.geosentinel_mobile.core.db.BookingOutbox
import it.unical.geosentinel_mobile.core.db.BookingOutcome
import it.unical.geosentinel_mobile.core.db.OutboxDao
import it.unical.geosentinel_mobile.core.db.QueuedBooking
import it.unical.geosentinel_mobile.core.db.RefusedBooking
import it.unical.geosentinel_mobile.core.network.apiCall
import it.unical.geosentinel_mobile.payment.data.PayMethod
import it.unical.geosentinel_mobile.payment.data.Payable
import it.unical.geosentinel_mobile.payment.data.PaymentSource
import it.unical.geosentinel_mobile.payment.data.pollPayment
import kotlinx.coroutines.flow.Flow
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Skipass per pagina. */
const val SKI_PASSES_PAGE_SIZE = 20

/** Repository degli skipass. I parametri hanno lo stesso significato di `BookingRepository`. */
@OptIn(ExperimentalUuidApi::class)
class SkiPassRepository(
    httpClient: () -> HttpClient,
    apiBaseUrl: String,
    outbox: OutboxDao,
    clock: Clock = Clock.System,
    newKey: () -> String = { Uuid.random().toString() },
    currentOwner: (suspend () -> String?)? = null,
) {
    private val client by lazy(httpClient)
    private val api by lazy { SkiPassesApi(apiBaseUrl, client) }
    private val queue = BookingOutbox(
        outbox, ActionKind.SKI_PASS, ActionKind.SKI_PASS_REJECTED, SkiPassPayload.serializer(), clock, newKey, currentOwner,
        isCancelled = { pass: SkiPassResponse -> pass.status == SkiPassResponse.Status.CANCELLED },
    ) { key, payload ->
        val request = BookSkiPassRequest(firstDay = payload.firstDay, lastDay = payload.lastDay, resortId = payload.resortId, skiers = payload.skiers)
        apiCall { api.bookSkiPass(idempotencyKey = key, bookSkiPassRequest = request) }
    }

    /** Prenota per [ownerId]: salva nell'outbox e invia subito. */
    suspend fun book(ownerId: String, payload: SkiPassPayload): BookingOutcome<SkiPassResponse> = queue.book(ownerId, payload)

    /** Rimanda gli skipass in coda. */
    suspend fun resendPending(ownerId: String): List<BookingOutcome<SkiPassResponse>> = queue.resendPending(ownerId)

    /** Skipass in coda, da mostrare come "in invio". */
    fun observePending(ownerId: String): Flow<List<QueuedBooking<SkiPassPayload>>> = queue.observePending(ownerId)

    /** Skipass rifiutati dopo essere stati in coda. */
    fun observeRejected(ownerId: String): Flow<List<RefusedBooking<SkiPassPayload>>> = queue.observeRejected(ownerId)

    /** L'utente ha letto il rifiuto [key]. */
    suspend fun dismissRejected(key: String) = queue.dismissRejected(key)

    /** Una pagina degli skipass dell'utente, dal primo giorno più lontano. */
    suspend fun mine(page: Int, size: Int = SKI_PASSES_PAGE_SIZE): Result<PagedModelSkiPassResponse> = apiCall { api.listMySkiPasses(page = page, size = size) }

    /** Legge lo skipass [id]. */
    suspend fun get(id: String): Result<SkiPassResponse> = apiCall { api.getSkiPass(id) }

    /** Chiede al server lo stato del pagamento di [id]. */
    suspend fun syncPayment(id: String): Result<SkiPassResponse> = apiCall { api.syncSkiPassPayment(id) }

    /** Annulla lo skipass [id]; se era pagato, il server lo rimborsa. */
    suspend fun cancel(id: String): Result<Unit> = apiCall { api.cancelSkiPass(id) }

    /** Lo skipass [id] per la pagina di pagamento. */
    fun paymentSource(id: String): PaymentSource = object : PaymentSource {
        override suspend fun get(): Result<Payable> = this@SkiPassRepository.get(id).map { it.toPayable() }
        override suspend fun startCheckout(method: PayMethod): Result<Payable> = apiCall {
            api.startSkiPassCheckout(id, StartSkiPassCheckoutRequest(StartSkiPassCheckoutRequest.Method.valueOf(method.name)))
        }.map { it.toPayable() }
        override suspend fun awaitPayment(): Result<Payable> =
            pollPayment({ it.isAwaitingPayment }) { syncPayment(id).map { it.toPayable() } }
        override suspend fun cancel(): Result<Unit> = this@SkiPassRepository.cancel(id)
    }
}
