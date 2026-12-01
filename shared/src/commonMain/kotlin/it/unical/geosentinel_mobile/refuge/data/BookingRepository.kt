// Prenotazioni dei rifugi con l'outbox: ogni prenotazione si salva nel database locale prima di partire, così non
// si perde se manca la rete o l'app si chiude, e si rimanda identica più tardi. Contiene anche la lettura delle
// prenotazioni dell'utente e la loro cancellazione.
package it.unical.geosentinel_mobile.refuge.data

import io.ktor.client.HttpClient
import it.unical.geosentinel_mobile.api.BookingsApi
import it.unical.geosentinel_mobile.api.model.BookingResponse
import it.unical.geosentinel_mobile.api.model.CreateBookingRequest
import it.unical.geosentinel_mobile.api.model.PagedModelBookingResponse
import it.unical.geosentinel_mobile.api.model.StartCheckoutRequest
import it.unical.geosentinel_mobile.core.db.ActionKind
import it.unical.geosentinel_mobile.core.db.BookingOutbox
import it.unical.geosentinel_mobile.core.db.BookingOutcome
import it.unical.geosentinel_mobile.core.db.OutboxDao
import it.unical.geosentinel_mobile.core.db.QueuedBooking
import it.unical.geosentinel_mobile.core.db.RefusedBooking
import it.unical.geosentinel_mobile.core.network.apiCall
import it.unical.geosentinel_mobile.core.network.safely
import it.unical.geosentinel_mobile.payment.data.PayMethod
import it.unical.geosentinel_mobile.payment.data.Payable
import it.unical.geosentinel_mobile.payment.data.PaymentSource
import it.unical.geosentinel_mobile.payment.data.pollPayment
import kotlinx.coroutines.flow.Flow
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Numero di prenotazioni per pagina in "Le mie prenotazioni". */
const val MY_BOOKINGS_PAGE_SIZE = 20

/**
 * Repository delle prenotazioni basato sull'outbox ([BookingOutbox]): una prenotazione rimasta senza risposta si rimanda
 * identica e il server non la duplica.
 *
 * [clock] e [newKey] sono parametri per poterli sostituire nei test. [currentOwner] restituisce l'id dell'utente
 * loggato in questo momento: un'azione parte solo se appartiene a lui (nei test può essere null, e il controllo
 * si salta).
 */
@OptIn(ExperimentalUuidApi::class)
class BookingRepository(
    httpClient: () -> HttpClient,
    apiBaseUrl: String,
    outbox: OutboxDao,
    clock: Clock = Clock.System,
    newKey: () -> String = { Uuid.random().toString() },
    currentOwner: (suspend () -> String?)? = null,
) {
    private val client by lazy(httpClient)
    private val bookingsApi by lazy { BookingsApi(apiBaseUrl, client) }
    private val queue = BookingOutbox(
        outbox, ActionKind.BOOKING, ActionKind.BOOKING_REJECTED, BookingPayload.serializer(), clock, newKey, currentOwner,
        isCancelled = { booking: BookingResponse -> booking.status == BookingResponse.Status.CANCELLED },
    ) { key, payload ->
        val request = CreateBookingRequest(checkIn = payload.checkIn, checkOut = payload.checkOut, guests = payload.guests, refugeId = payload.refugeId)
        apiCall { bookingsApi.createBooking(idempotencyKey = key, createBookingRequest = request) }
    }

    /** Prenota per [ownerId]: salva nell'outbox e invia subito. */
    suspend fun book(ownerId: String, payload: BookingPayload): BookingOutcome<BookingResponse> = queue.book(ownerId, payload)

    /** Rimanda le prenotazioni in coda. Si chiama all'avvio da loggati e all'apertura di "Le mie prenotazioni". */
    suspend fun resendPending(ownerId: String): List<BookingOutcome<BookingResponse>> = queue.resendPending(ownerId)

    /** Prenotazioni in coda, da mostrare come "in invio". */
    fun observePending(ownerId: String): Flow<List<QueuedBooking<BookingPayload>>> = queue.observePending(ownerId)

    /** Prenotazioni rifiutate dopo essere state in coda, o scadute, finché l'utente non le chiude. */
    fun observeRejected(ownerId: String): Flow<List<RefusedBooking<BookingPayload>>> = queue.observeRejected(ownerId)

    /** L'utente ha letto il rifiuto [key]. */
    suspend fun dismissRejected(key: String) = queue.dismissRejected(key)

    /** Una pagina delle prenotazioni dell'utente, dalla più lontana nel futuro (il server ordina per check-in decrescente). */
    suspend fun mine(page: Int, size: Int = MY_BOOKINGS_PAGE_SIZE): Result<PagedModelBookingResponse> =
        apiCall { bookingsApi.findMyBookings(page = page, size = size) }

    /** Legge la prenotazione [bookingId]. */
    suspend fun get(bookingId: String): Result<BookingResponse> = apiCall { bookingsApi.getBooking(bookingId) }

    /**
     * Chiede la pagina di pagamento di [bookingId] con [method]. Con lo stesso metodo il server restituisce la stessa
     * pagina; con un altro chiude quella di prima. Se la prenotazione non è più da pagare non c'è niente da aprire.
     */
    suspend fun startCheckout(bookingId: String, method: StartCheckoutRequest.Method): Result<BookingResponse> =
        apiCall { bookingsApi.startBookingCheckout(bookingId, StartCheckoutRequest(method)) }

    /** Chiede al server lo stato del pagamento di [bookingId]. */
    suspend fun syncPayment(bookingId: String): Result<BookingResponse> = apiCall { bookingsApi.syncBookingPayment(bookingId) }

    /** Annulla la prenotazione [bookingId] sul server; se era pagata, il server la rimborsa. */
    suspend fun cancel(bookingId: String): Result<Unit> = apiCall { bookingsApi.cancelBooking(bookingId) }

    /** La prenotazione [bookingId] per la pagina di pagamento; [refuges] serve a leggere il nome del rifugio. */
    fun paymentSource(bookingId: String, refuges: RefugeRepository): PaymentSource = object : PaymentSource {
        private var refugeId: String? = null
        override suspend fun get(): Result<Payable> =
            this@BookingRepository.get(bookingId).onSuccess { refugeId = it.refugeId }.map { it.toPayable() }
        override suspend fun name(): String? = refugeId?.let { id -> safely { refuges.get(id) }.getOrNull()?.name }
        override suspend fun startCheckout(method: PayMethod): Result<Payable> =
            this@BookingRepository.startCheckout(bookingId, StartCheckoutRequest.Method.valueOf(method.name)).map { it.toPayable() }
        override suspend fun awaitPayment(): Result<Payable> =
            pollPayment({ it.isAwaitingPayment }) { syncPayment(bookingId).map { it.toPayable() } }
        override suspend fun cancel(): Result<Unit> = this@BookingRepository.cancel(bookingId)
    }
}
