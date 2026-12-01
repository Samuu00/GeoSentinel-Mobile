// Ciò che la pagina "Come vuoi pagare?" deve sapere di una prenotazione da pagare, uguale per rifugi e skipass.
package it.unical.geosentinel_mobile.payment.data

import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** Metodi di pagamento offerti dall'app. */
enum class PayMethod { CARD, PAYPAL }

/** Stato di una prenotazione dal punto di vista del pagamento. */
enum class PayableStatus { AWAITING, CONFIRMED, CANCELLED, UNKNOWN }

/** Cosa si paga: cambia solo il modo in cui si scrivono date e persone. */
enum class PayableKind { STAY, SKI_PASS }

/**
 * Prenotazione da pagare. [firstDay] e [lastDay] sono arrivo e partenza di un soggiorno, oppure il primo e l'ultimo
 * giorno (compreso) di uno skipass. [name] è null se non si conosce ancora.
 */
data class Payable(
    val id: String,
    val kind: PayableKind,
    val status: PayableStatus,
    val name: String?,
    val firstDay: LocalDate,
    val lastDay: LocalDate,
    val people: Int,
    val totalPriceCents: Int?,
    val paymentMethod: PayMethod?,
    val checkoutUrl: String?,
    val paymentExpiresAt: Instant?,
    val paidOnline: Boolean,
) {
    /** Vero se aspetta il pagamento online. */
    val isAwaitingPayment: Boolean get() = status == PayableStatus.AWAITING

    // toString scritto a mano: date, nomi e pagina di pagamento non devono finire nei log.
    override fun toString() = "Payable(kind=$kind, status=$status)"
}

/** Accesso al server per una singola prenotazione da pagare. */
interface PaymentSource {
    /** Legge la prenotazione. */
    suspend fun get(): Result<Payable>
    /** Nome del luogo prenotato, se [get] non lo dà già; null se non si riesce a leggerlo. */
    suspend fun name(): String? = null
    /** Chiede la pagina di pagamento con [method]. */
    suspend fun startCheckout(method: PayMethod): Result<Payable>
    /** Chiede lo stato finché non è definitivo, per circa due minuti. */
    suspend fun awaitPayment(): Result<Payable>
    /** Annulla la prenotazione; se era pagata, il server la rimborsa. */
    suspend fun cancel(): Result<Unit>
}

/** Attese tra un controllo del pagamento e il successivo: in tutto circa due minuti. */
private val PaymentPolling = listOf(2, 3, 5, 10, 20, 30, 45).map { it.seconds }

/**
 * Dopo il ritorno dalla pagina di pagamento ripete [sync] finché la prenotazione non è più in attesa, con attese
 * crescenti. Se non cambia restituisce l'ultima risposta: ci pensa poi il server da solo.
 */
suspend fun <T> pollPayment(isAwaiting: (T) -> Boolean, sync: suspend () -> Result<T>): Result<T> {
    var last = sync()
    for (wait in PaymentPolling) {
        if (last.getOrNull()?.let(isAwaiting) == false) break
        delay(wait)
        last = sync()
    }
    return last
}
