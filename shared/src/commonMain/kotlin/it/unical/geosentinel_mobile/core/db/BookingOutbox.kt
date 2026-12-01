// Outbox delle prenotazioni, comune a rifugi e skipass: ogni prenotazione si salva nel database locale prima di partire,
// così non si perde se manca la rete o l'app si chiude, e si rimanda identica più tardi.
package it.unical.geosentinel_mobile.core.db

import it.unical.geosentinel_mobile.core.network.ApiError
import it.unical.geosentinel_mobile.core.network.ApiException
import it.unical.geosentinel_mobile.core.network.ContractViolationException
import it.unical.geosentinel_mobile.core.network.isTransient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/** Esito di un tentativo di invio di una prenotazione. */
sealed interface BookingOutcome<out R> {
    /** Prenotazione creata: 201, oppure 200 se era un nuovo tentativo con la stessa chiave già accettato. */
    data class Booked<R>(val booking: R) : BookingOutcome<R> {
        override fun toString() = "Booked"
    }
    /** Nessuna risposta definitiva (rete assente, 429, 409 `resource-busy`, 5xx, sessione da rinnovare): resta in coda. */
    data object Queued : BookingOutcome<Nothing>
    /** Rifiutata in modo definitivo (per esempio 409 `capacity-exceeded`, 422, 404): esce dalla coda e si mostra il motivo. */
    data class Rejected(val cause: Throwable) : BookingOutcome<Nothing>
}

/**
 * Prenotazione in coda, mostrata come "in invio": è salvata ma non ha ancora una risposta definitiva dal server.
 * [key] è la sua `Idempotency-Key`. Il `toString` non stampa il contenuto.
 */
data class QueuedBooking<P>(val key: String, val payload: P) {
    override fun toString() = "QueuedBooking"
}

/**
 * Prenotazione che l'utente aveva visto "in invio" e che poi il server ha rifiutato, oppure che è scaduta in coda
 * ([error] null). Resta visibile finché l'utente non la chiude, così sa che non è andata a buon fine.
 */
data class RefusedBooking<P>(val key: String, val payload: P, val error: ApiError?) {
    override fun toString() = "RefusedBooking(expired=${error == null})"
}

/**
 * Forma in cui un rifiuto si salva nell'outbox: la prenotazione più il motivo, ridotto allo status HTTP e allo slug
 * dell'errore. Uno [status] null indica una prenotazione scaduta in coda. Titolo e dettaglio del server non si salvano:
 * il messaggio per l'utente si ricostruisce dallo slug.
 */
@Serializable
internal data class RejectionRecord<P>(val booking: P, val status: Int? = null, val slug: String? = null) {
    /** Ricostruisce l'[ApiError] dal motivo salvato; null se la prenotazione era scaduta in coda. */
    fun error(): ApiError? = when (status) {
        null -> null
        400 -> ApiError.Validation(emptyMap(), null)
        403 -> ApiError.Forbidden(null)
        404 -> ApiError.NotFound(null)
        409 -> ApiError.Conflict(slug ?: "conflict", null)
        else -> ApiError.BusinessRule(slug ?: "business-rule", null)
    }

    companion object {
        /** Crea il record di un rifiuto a partire dall'errore ricevuto, o di una scadenza se [error] è null. */
        fun <P> of(booking: P, error: ApiError?): RejectionRecord<P> = when (error) {
            null -> RejectionRecord(booking)
            is ApiError.Validation -> RejectionRecord(booking, 400)
            is ApiError.Forbidden -> RejectionRecord(booking, 403)
            is ApiError.NotFound -> RejectionRecord(booking, 404)
            is ApiError.Conflict -> RejectionRecord(booking, 409, error.slug)
            is ApiError.BusinessRule -> RejectionRecord(booking, 422, error.slug)
            // Gli altri errori (rete, 429, 5xx) si ritentano e non dovrebbero arrivare qui: si salva un motivo
            // generico per sicurezza.
            else -> RejectionRecord(booking, 422)
        }
    }
}

/**
 * Coda delle prenotazioni di un tipo.
 *
 * La `Idempotency-Key` nasce al tocco su "Prenota", si salva nell'outbox prima della richiesta e si cancella solo
 * quando arriva una risposta definitiva. Così una prenotazione rimasta senza risposta si rimanda identica con
 * [resendPending] e il server non la duplica.
 *
 * @param kind tipo delle azioni in coda; [rejectedKind] quello dei rifiuti da mostrare.
 * @param currentOwner restituisce l'id dell'utente loggato in questo momento: un'azione parte solo se appartiene a lui
 * (nei test può essere null, e il controllo si salta).
 * @param isCancelled vero se il server dà la prenotazione come annullata: è un nuovo tentativo arrivato dopo la scadenza
 * del pagamento.
 * @param submit manda la richiesta con la chiave indicata.
 */
class BookingOutbox<P : Any, R : Any>(
    private val outbox: OutboxDao,
    private val kind: ActionKind,
    private val rejectedKind: ActionKind,
    private val serializer: KSerializer<P>,
    private val clock: Clock,
    private val newKey: () -> String,
    private val currentOwner: (suspend () -> String?)?,
    private val isCancelled: (R) -> Boolean,
    private val submit: suspend (key: String, payload: P) -> Result<R>,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val rejectionSerializer = RejectionRecord.serializer(serializer)
    // Un solo invio alla volta: così un nuovo tentativo all'avvio e un tocco su "Prenota" non possono mandare la
    // stessa chiave in parallelo.
    private val sending = Mutex()

    /**
     * Crea una nuova prenotazione per [ownerId], l'utente loggato: la salva nell'outbox e la invia subito.
     *
     * @return l'esito dell'invio; se è in coda, la prenotazione resta nell'outbox e ripartirà più tardi.
     */
    suspend fun book(ownerId: String, payload: P): BookingOutcome<R> {
        val key = newKey()
        outbox.insert(
            PendingActionEntity(
                idempotencyKey = key,
                kind = kind,
                ownerId = ownerId,
                payloadJson = json.encodeToString(serializer, payload),
                createdAt = clock.now(),
            ),
        )
        // Un rifiuto qui si mostra subito nel form, quindi la riga si toglie dall'outbox invece di segnarla come
        // rifiutata.
        return sending.withLock { send(key, ownerId, payload).also { if (it is BookingOutcome.Rejected) outbox.delete(key) } }
    }

    /**
     * Rimanda le prenotazioni di [ownerId] rimaste in coda.
     *
     * Al primo esito "in coda" si ferma: le altre fallirebbero allo stesso modo, e ogni tentativo può tenere il lock
     * per decine di secondi. Le prenotazioni più vecchie di [MaxQueueAge] non partono più, perché l'utente non se le
     * aspetta più, e si segnano come scadute. Quelle rifiutate o scadute restano nell'outbox, anche dopo un riavvio,
     * finché l'utente non le chiude: le aveva viste "in invio" e deve sapere che non esistono.
     *
     * @return gli esiti degli invii tentati.
     */
    suspend fun resendPending(ownerId: String): List<BookingOutcome<R>> = sending.withLock {
        val outcomes = mutableListOf<BookingOutcome<R>>()
        val oldest = clock.now() - MaxQueueAge
        for (action in outbox.pending(kind, ownerId)) {
            val payload = decode(action)
            if (payload == null) {
                // Riga illeggibile (per esempio formato cambiato con un aggiornamento dell'app): non si può inviare,
                // quindi si toglie senza far crashare l'app.
                outbox.delete(action.idempotencyKey)
                continue
            }
            if (action.createdAt < oldest) {
                markRejected(action.idempotencyKey, payload, error = null)
                continue
            }
            outbox.incrementAttempts(action.idempotencyKey)
            val outcome = send(action.idempotencyKey, ownerId, payload)
            outcomes += outcome
            if (outcome is BookingOutcome.Rejected) markRejected(action.idempotencyKey, payload, (outcome.cause as? ApiException)?.error)
            if (outcome is BookingOutcome.Queued) break
        }
        outcomes
    }

    /** Trasforma la riga [key] in un rifiuto con il motivo; [error] null indica una scadenza. */
    private suspend fun markRejected(key: String, payload: P, error: ApiError?) =
        outbox.replace(key, rejectedKind, json.encodeToString(rejectionSerializer, RejectionRecord.of(payload, error)))

    /** Prenotazioni di [ownerId] rifiutate dopo essere state in coda, o scadute, finché l'utente non le chiude. Le righe illeggibili si saltano. */
    fun observeRejected(ownerId: String): Flow<List<RefusedBooking<P>>> =
        outbox.observePending(rejectedKind, ownerId).map { actions ->
            actions.mapNotNull { action ->
                try {
                    json.decodeFromString(rejectionSerializer, action.payloadJson)
                        .let { RefusedBooking(action.idempotencyKey, it.booking, it.error()) }
                } catch (_: SerializationException) {
                    null
                }
            }
        }

    /** L'utente ha letto il rifiuto [key]: si toglie dall'outbox e non si mostra più. */
    suspend fun dismissRejected(key: String) = outbox.delete(key)

    /** Prenotazioni di [ownerId] ancora in coda, da mostrare come "in invio". Le righe illeggibili si saltano. */
    fun observePending(ownerId: String): Flow<List<QueuedBooking<P>>> =
        outbox.observePending(kind, ownerId).map { actions ->
            actions.mapNotNull { action -> decode(action)?.let { QueuedBooking(action.idempotencyKey, it) } }
        }

    /** Legge il corpo della prenotazione dalla riga dell'outbox; null se il JSON non è leggibile. */
    private fun decode(action: PendingActionEntity): P? = try {
        json.decodeFromString(serializer, action.payloadJson)
    } catch (_: SerializationException) {
        null
    }

    /**
     * Esegue un tentativo di invio della prenotazione [key] e lo classifica in [BookingOutcome]. Se riesce, la riga
     * si toglie dall'outbox; se l'errore è temporaneo resta in coda; negli altri casi è un rifiuto.
     */
    private suspend fun send(key: String, ownerId: String, payload: P): BookingOutcome<R> {
        // La richiesta parte con il token dell'utente loggato in questo momento. Se nel frattempo è entrato un altro
        // account, la prenotazione resta in coda per il suo proprietario: altrimenti verrebbe creata a nome
        // dell'utente sbagliato.
        val owner = currentOwner
        if (owner != null && owner() != ownerId) return BookingOutcome.Queued
        val result = try {
            submit(key, payload)
        } catch (e: CancellationException) {
            throw e
        } catch (_: ContractViolationException) {
            // Risposta 2xx che non rispetta il contratto (un bug): si tratta come un errore del server, quindi la
            // prenotazione resta in coda e si riprova.
            return BookingOutcome.Queued
        }
        val failure = result.exceptionOrNull()
        return when {
            failure == null -> {
                val booking = result.getOrThrow()
                if (isCancelled(booking)) {
                    BookingOutcome.Rejected(ApiException(ApiError.Conflict("payment-expired", null)))
                } else {
                    outbox.delete(key)
                    BookingOutcome.Booked(booking)
                }
            }
            (failure as? ApiException)?.error?.isTransient() == true -> BookingOutcome.Queued
            // Cosa fare della riga lo decide il chiamante: dal form la toglie, dalla coda la segna come rifiutata.
            else -> BookingOutcome.Rejected(failure)
        }
    }

    private companion object {
        /** Età oltre la quale una prenotazione in coda non si invia più e si considera scaduta. */
        val MaxQueueAge = 24.hours
    }
}
