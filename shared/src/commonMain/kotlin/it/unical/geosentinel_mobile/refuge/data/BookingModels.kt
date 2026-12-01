// Modelli delle prenotazioni dei rifugi: la richiesta salvata nell'outbox per poterla rimandare e la conversione per la
// pagina di pagamento.
package it.unical.geosentinel_mobile.refuge.data

import it.unical.geosentinel_mobile.api.model.BookingResponse
import it.unical.geosentinel_mobile.payment.data.PayMethod
import it.unical.geosentinel_mobile.payment.data.Payable
import it.unical.geosentinel_mobile.payment.data.PayableKind
import it.unical.geosentinel_mobile.payment.data.PayableStatus
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/**
 * Corpo della richiesta di prenotazione salvato nell'outbox, serializzato in JSON con le date in formato ISO
 * (AAAA-MM-GG).
 *
 * Si salva per poter rimandare la richiesta identica anche dopo un riavvio dell'app: il server riconosce un
 * duplicato dalla `Idempotency-Key`, ma se con la stessa chiave arriva un corpo diverso risponde 422
 * `idempotency-key-reused`.
 */
@Serializable
data class BookingPayload(val refugeId: String, val checkIn: LocalDate, val checkOut: LocalDate, val guests: Int)

/** Vero se la prenotazione aspetta il pagamento online. */
val BookingResponse.isAwaitingPayment: Boolean get() = status == BookingResponse.Status.PENDING_PAYMENT

/** La prenotazione come la vede la pagina di pagamento; il nome del rifugio si legge a parte. */
fun BookingResponse.toPayable() = Payable(
    id = id,
    kind = PayableKind.STAY,
    status = when (status) {
        BookingResponse.Status.PENDING_PAYMENT -> PayableStatus.AWAITING
        BookingResponse.Status.CONFIRMED -> PayableStatus.CONFIRMED
        BookingResponse.Status.CANCELLED -> PayableStatus.CANCELLED
        BookingResponse.Status.unknown_default_open_api -> PayableStatus.UNKNOWN
    },
    name = null,
    firstDay = checkIn,
    lastDay = checkOut,
    people = guests,
    totalPriceCents = totalPriceCents,
    paymentMethod = PayMethod.entries.firstOrNull { it.name == paymentMethod?.value },
    checkoutUrl = checkoutUrl,
    paymentExpiresAt = paymentExpiresAt,
    paidOnline = paidOnline,
)
