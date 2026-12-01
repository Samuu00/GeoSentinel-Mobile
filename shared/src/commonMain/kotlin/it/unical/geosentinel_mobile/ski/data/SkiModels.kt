// Modelli di impianti sciistici e skipass definiti nell'app.
package it.unical.geosentinel_mobile.ski.data

import it.unical.geosentinel_mobile.api.model.SkiPassResponse
import it.unical.geosentinel_mobile.payment.data.PayMethod
import it.unical.geosentinel_mobile.payment.data.Payable
import it.unical.geosentinel_mobile.payment.data.PayableKind
import it.unical.geosentinel_mobile.payment.data.PayableStatus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.Serializable
import kotlin.time.Clock

/** Fuso degli impianti: il server calcola "oggi" sul giorno in Italia, quindi anche l'app. */
val SkiZone = TimeZone.of("Europe/Rome")

/** Oggi agli impianti. */
fun skiToday(): LocalDate = Clock.System.todayIn(SkiZone)

/** Giorni di uno skipass al massimo, secondo il server. */
const val MAX_SKI_DAYS = 7

/** Sciatori per prenotazione al massimo, secondo il server. */
const val MAX_SKIERS = 10

/** Massimo anticipo del primo giorno, secondo il server. */
const val MAX_SKI_DAYS_AHEAD = 365

/** Disponibilità di un giorno: se l'impianto risulta aperto e quanti skipass restano. */
data class SkiDay(val date: LocalDate, val open: Boolean, val availablePasses: Int) {
    /** Vero se il giorno si può prenotare per [skiers] sciatori. */
    fun fits(skiers: Int): Boolean = open && availablePasses >= skiers
}

/**
 * Corpo della prenotazione salvato nell'outbox. [resortName] non si invia: serve a mostrare la riga "in invio" anche
 * senza rete.
 */
@Serializable
data class SkiPassPayload(val resortId: String, val resortName: String, val firstDay: LocalDate, val lastDay: LocalDate, val skiers: Int)

/** Vero se lo skipass aspetta il pagamento online. */
val SkiPassResponse.isAwaitingPayment: Boolean get() = status == SkiPassResponse.Status.PENDING_PAYMENT

/** Lo skipass come lo vede la pagina di pagamento. */
fun SkiPassResponse.toPayable() = Payable(
    id = id,
    kind = PayableKind.SKI_PASS,
    status = when (status) {
        SkiPassResponse.Status.PENDING_PAYMENT -> PayableStatus.AWAITING
        SkiPassResponse.Status.CONFIRMED -> PayableStatus.CONFIRMED
        SkiPassResponse.Status.CANCELLED -> PayableStatus.CANCELLED
        SkiPassResponse.Status.unknown_default_open_api -> PayableStatus.UNKNOWN
    },
    name = resortName,
    firstDay = firstDay,
    lastDay = lastDay,
    people = skiers,
    totalPriceCents = totalPriceCents,
    paymentMethod = PayMethod.entries.firstOrNull { it.name == paymentMethod?.value },
    checkoutUrl = checkoutUrl,
    paymentExpiresAt = paymentExpiresAt,
    paidOnline = paidOnline,
)
