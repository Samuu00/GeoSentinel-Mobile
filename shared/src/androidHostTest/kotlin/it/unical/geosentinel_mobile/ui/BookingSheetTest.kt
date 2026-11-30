// Test di UI del foglio "Prenota" di un rifugio, sulla JVM con Robolectric: ViewModel e outbox sono veri, il server
// è il backend finto e la disponibilità dei posti per notte è simulata.
package it.unical.geosentinel_mobile.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import it.unical.geosentinel_mobile.core.db.FakeOutboxDao
import it.unical.geosentinel_mobile.core.session.FakeBackend
import it.unical.geosentinel_mobile.core.session.TEST_BASE_URL
import it.unical.geosentinel_mobile.refuge.data.BookingRepository
import it.unical.geosentinel_mobile.refuge.data.NightAvailability
import it.unical.geosentinel_mobile.refuge.ui.BookRefugeViewModel
import it.unical.geosentinel_mobile.refuge.ui.BookingSheet
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock

/** Verifica la scelta delle date sul calendario, il numero di persone e l'esito dell'invio della prenotazione. */
@RunWith(RobolectricTestRunner::class)
class BookingSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private val backend = FakeBackend()
    /** Outbox in memoria: dopo una risposta definitiva del server deve restare vuota. */
    private val outbox = FakeOutboxDao()
    /** Corpi delle richieste POST /bookings ricevute dal server finto. */
    private val posts = mutableListOf<String>()
    /** Se vero, la prenotazione creata va pagata online. */
    private var toPay = false
    /** Prenotazione per cui il foglio ha chiesto la pagina di pagamento. */
    private var paying: String? = null
    /** Se vero, il server risponde 409 con lo slug "capacity-exceeded" (posti esauriti). */
    private var full = false
    /** Data di oggi nel fuso del dispositivo: il foglio parte con l'arrivo impostato a oggi. */
    private val today = Clock.System.todayIn(TimeZone.currentSystemDefault())

    /**
     * Prepara la rotta delle prenotazioni sul server finto, crea il ViewModel con la capienza [capacity] e i posti
     * liberi per notte dati da [freeBeds], apre il foglio con arrivo oggi e aspetta che compaia il pulsante "Conferma".
     */
    private fun show(capacity: Int, freeBeds: (LocalDate) -> Int = { 8 }, pricePerNightCents: Int? = null) {
        val json = headersOf(HttpHeaders.ContentType, "application/json")
        backend.extraRoutes = { request, _ ->
            if (request.method == HttpMethod.Post && request.url.encodedPath == "/api/v1/bookings") {
                posts += (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                if (full) {
                    with(backend) { problem(HttpStatusCode.Conflict, "capacity-exceeded") }
                } else {
                    respond(
                        """{"id":"b1","refugeId":"r1","userId":"u1","checkIn":"2026-10-10","checkOut":"2026-10-11","guests":2,"status":"${if (toPay) "PENDING_PAYMENT" else "CONFIRMED"}","paidOnline":false}""",
                        HttpStatusCode.Created,
                        json,
                    )
                }
            } else null
        }
        val client = uiSession(backend).second
        val bookings = BookingRepository({ client }, TEST_BASE_URL, outbox)
        val viewModel = BookRefugeViewModel(
            "r1",
            capacity,
            bookings,
            ownerId = { "u1" },
            loadNights = { from, nights ->
                Result.success(List(nights) { offset -> from.plus(DatePeriod(days = offset)).let { NightAvailability(it, freeBeds(it)) } })
            },
        )
        viewModel.open(today)
        compose.setContent {
            TestTheme { BookingSheet("Rifugio Monte Botte Donato", pricePerNightCents, onlinePayment = false, viewModel, onDismiss = {}, onBooked = {}, onOpenBookings = {}, onPay = { paying = it }) }
        }
        compose.waitForText("Conferma")
    }

    /** Il pulsante che aggiunge una persona. */
    private fun more() = compose.onNode(hasContentDescription("Una in più"))
    /** Il pulsante "Conferma". */
    private fun confirm() = compose.onNode(hasClickAction() and hasText("Conferma"))

    /**
     * La cella del calendario di un giorno, trovata tramite la descrizione letta dal lettore di schermo (per esempio
     * "sab 14 novembre, 8 posti liberi").
     */
    private fun day(date: LocalDate) = compose.onNode(
        hasClickAction() and
            hasContentDescription("${Weekdays[date.dayOfWeek.isoDayNumber - 1]} ${date.day} ${Months[date.month.number - 1]},", substring = true),
    )

    /**
     * Con due persone la prenotazione viene confermata, il server riceve una sola richiesta con il numero giusto di
     * ospiti e l'outbox resta vuota, perché la risposta del server è definitiva.
     */
    @Test
    fun `prenotazione confermata con le persone scelte`() {
        show(capacity = 4)
        more().performScrollTo().performClick()
        confirm().performScrollTo().performClick()

        compose.waitForText("Prenotazione confermata")
        assertEquals(1, posts.size)
        assertTrue("\"guests\":2" in posts.single())
        assertTrue(outbox.rows.value.isEmpty())
    }

    /**
     * Con un prezzo il foglio mostra il totale (prezzo × notti × persone) e lo aggiorna quando cambiano le persone;
     * senza prezzo dice di chiederlo al rifugio. La richiesta non contiene mai un importo.
     */
    @Test
    fun `il totale segue le persone e la richiesta non manda importi`() {
        show(capacity = 4, pricePerNightCents = 3500)
        compose.waitForSubstring("35,00\u00A0€")
        more().performScrollTo().performClick()
        compose.waitForSubstring("70,00\u00A0€")
        confirm().performScrollTo().performClick()

        compose.waitForText("Prenotazione confermata")
        assertTrue("Price" !in posts.single())
    }

    /** Senza prezzo il foglio non inventa un totale. */
    @Test
    fun `senza prezzo il foglio dice di chiederlo al rifugio`() {
        show(capacity = 4)
        compose.waitForText("Prezzo da chiedere al rifugio")
    }

    /**
     * L'arrivo è già oggi, quindi toccare dopodomani lo imposta come partenza: il foglio mostra "2 notti" e la
     * richiesta inviata ha quella data di partenza.
     */
    @Test
    fun `due tocchi sul calendario scelgono arrivo e partenza`() {
        show(capacity = 4)
        val departure = today.plus(DatePeriod(days = 2))
        day(departure).performClick()

        compose.waitForSubstring("2 notti")
        confirm().performScrollTo().performClick()
        compose.waitForText("Prenotazione confermata")
        assertTrue("\"checkOut\":\"$departure\"" in posts.single())
    }

    /**
     * Con domani e dopodomani pieni, domani si può ancora scegliere come partenza (quella notte non si dorme al
     * rifugio), dopodomani no. Toccare un giorno successivo, che come partenza farebbe dormire in notti piene, lo
     * imposta come nuovo arrivo.
     */
    @Test
    fun `una notte piena non si può scegliere`() {
        val tomorrow = today.plus(DatePeriod(days = 1))
        val afterTomorrow = today.plus(DatePeriod(days = 2))
        show(capacity = 4, freeBeds = { if (it == tomorrow || it == afterTomorrow) 0 else 8 })

        compose.waitFor {
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled)).fetchSemanticsNodes().isNotEmpty()
        }
        day(tomorrow).assertIsEnabled()
        day(afterTomorrow).assertIsNotEnabled()
        val later = today.plus(DatePeriod(days = 3))
        day(later).performClick()
        confirm().performScrollTo().performClick()
        compose.waitForText("Prenotazione confermata")
        assertTrue("\"checkIn\":\"$later\"" in posts.single())
    }

    /** Se il server risponde che i posti sono finiti il foglio resta aperto con il motivo, e nulla viene messo in coda. */
    @Test
    fun `posti finiti - il foglio resta con il motivo`() {
        full = true
        show(capacity = 4)
        confirm().performScrollTo().performClick()

        compose.waitForText("Non ci sono abbastanza posti liberi nelle date scelte.")
        confirm().assertExists()
        assertTrue(outbox.rows.value.isEmpty())
    }

    /** Una prenotazione da pagare chiude il foglio e porta alla pagina di pagamento, senza la conferma. */
    @Test
    fun `da pagare apre la pagina di pagamento`() {
        toPay = true
        show(capacity = 4, pricePerNightCents = 3500)
        confirm().performScrollTo().performClick()

        compose.waitFor { paying == "b1" }
        assertEquals(1, posts.size)
        assertTrue(compose.onAllNodes(hasText("Prenotazione confermata")).fetchSemanticsNodes().isEmpty())
    }

    /** Il numero di persone non può superare la capienza del rifugio: arrivati al massimo il pulsante "più" si disabilita. */
    @Test
    fun `le persone non superano i posti del rifugio`() {
        show(capacity = 2)
        more().performScrollTo().assertIsEnabled().performClick()
        more().assertIsNotEnabled()
    }

    /** Nomi abbreviati dei giorni e nomi dei mesi in italiano, come li legge il lettore di schermo nelle celle del calendario. */
    private companion object {
        val Weekdays = listOf("lun", "mar", "mer", "gio", "ven", "sab", "dom")
        val Months = listOf("gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre")
    }
}

/** Aspetta che compaia un nodo il cui testo contiene [text]. */
private fun ComposeContentTestRule.waitForSubstring(text: String) =
    waitFor { onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }
