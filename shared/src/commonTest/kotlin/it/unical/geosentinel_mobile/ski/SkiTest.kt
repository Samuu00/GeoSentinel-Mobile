// Test di impianti sciistici e skipass: stato mostrato, cache con ETag, calendario, outbox senza doppioni, pagamento,
// elenco e gestione con If-Match.
package it.unical.geosentinel_mobile.ski

import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.booking_cancel_refund_pending
import geosentinel_mobile.shared.generated.resources.error_resort_closed
import geosentinel_mobile.shared.generated.resources.ski_manage_reloaded
import geosentinel_mobile.shared.generated.resources.ski_reason_closed_until
import geosentinel_mobile.shared.generated.resources.ski_reason_offline
import geosentinel_mobile.shared.generated.resources.ski_reason_out_of_season
import geosentinel_mobile.shared.generated.resources.ski_settings_capacity_sold
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import it.unical.geosentinel_mobile.api.model.SkiPassResponse
import it.unical.geosentinel_mobile.api.model.SkiResortResponse
import it.unical.geosentinel_mobile.core.db.BookingOutcome
import it.unical.geosentinel_mobile.core.db.FakeOutboxDao
import it.unical.geosentinel_mobile.core.session.SessionEnd
import it.unical.geosentinel_mobile.core.db.clearAfterSession
import it.unical.geosentinel_mobile.core.location.GeoBounds
import it.unical.geosentinel_mobile.core.session.FakeBackend
import it.unical.geosentinel_mobile.core.session.TEST_BASE_URL
import it.unical.geosentinel_mobile.core.session.sessionWith
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.payment.data.PayMethod
import it.unical.geosentinel_mobile.payment.data.PayableStatus
import it.unical.geosentinel_mobile.payment.ui.PaymentViewModel
import it.unical.geosentinel_mobile.refuge.ui.BookingDone
import it.unical.geosentinel_mobile.ski.data.SkiDay
import it.unical.geosentinel_mobile.ski.data.SkiPassPayload
import it.unical.geosentinel_mobile.ski.data.SkiPassRepository
import it.unical.geosentinel_mobile.ski.data.SkiRepository
import it.unical.geosentinel_mobile.ski.data.local.SkiResortDao
import it.unical.geosentinel_mobile.ski.data.local.SkiResortEntity
import it.unical.geosentinel_mobile.ski.ui.BookSkiPassViewModel
import it.unical.geosentinel_mobile.ski.ui.MySkiPassesViewModel
import it.unical.geosentinel_mobile.ski.ui.ShownStatus
import it.unical.geosentinel_mobile.ski.ui.SkiResortViewModel
import it.unical.geosentinel_mobile.ski.ui.passSections
import it.unical.geosentinel_mobile.ski.ui.shownStatus
import it.unical.geosentinel_mobile.staff.ui.SkiOverrideChoice
import it.unical.geosentinel_mobile.staff.ui.SkiOverrideViewModel
import it.unical.geosentinel_mobile.staff.ui.SkiSettingsViewModel
import it.unical.geosentinel_mobile.staff.ui.parseDayMonth
import it.unical.geosentinel_mobile.trail.data.local.CatalogEtagEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Cache degli impianti in memoria, con le stesse regole delle query vere. */
private class FakeSkiResortDao : SkiResortDao() {
    val rows = MutableStateFlow<Map<String, SkiResortEntity>>(emptyMap())
    val etags = mutableMapOf<String, String>()

    private fun SkiResortEntity.inside(minLon: Double, minLat: Double, maxLon: Double, maxLat: Double) = lon in minLon..maxLon && lat in minLat..maxLat
    override fun observeInBox(minLon: Double, minLat: Double, maxLon: Double, maxLat: Double) =
        rows.map { all -> all.values.filter { it.inside(minLon, minLat, maxLon, maxLat) } }
    override fun observe(id: String) = rows.map { it[id] }
    override suspend fun exists(id: String) = id in rows.value
    override suspend fun upsert(entities: List<SkiResortEntity>) { rows.value += entities.associateBy { it.id } }
    override suspend fun delete(id: String) { rows.value -= id }
    override suspend fun touch(id: String, updatedAt: Instant) { rows.value[id]?.let { rows.value += id to it.copy(updatedAt = updatedAt) } }
    override suspend fun deleteInBoxExcept(minLon: Double, minLat: Double, maxLon: Double, maxLat: Double, keep: List<String>) {
        rows.value = rows.value.filterValues { !it.inside(minLon, minLat, maxLon, maxLat) || it.id in keep }
    }
    override suspend fun etagOf(key: String) = etags[key]
    override suspend fun saveEtag(entity: CatalogEtagEntity) { etags[entity.key] = entity.etag }
    override suspend fun deleteEtag(key: String) { etags -= key }
    override suspend fun deleteEtags() { etags.keys.removeAll { it.startsWith("ski/") } }
}

/** Verifica la feature degli impianti sciistici. */
@OptIn(ExperimentalCoroutinesApi::class)
class SkiTest {
    private val backend = FakeBackend()
    private val outbox = FakeOutboxDao()
    private val dao = FakeSkiResortDao()
    private val json = Json { ignoreUnknownKeys = true }
    private val today = LocalDate(2026, 12, 10)
    private val now = Instant.parse("2026-12-10T09:00:00Z")
    private val payload = SkiPassPayload("s1", "Lorica", LocalDate(2026, 12, 12), LocalDate(2026, 12, 13), 2)
    private var keys = 0

    private var offline = false
    /** Slug e stato del rifiuto di POST /ski-passes e delle modifiche; null = riesce. */
    private var refusal: Pair<HttpStatusCode, String>? = null
    private var newPass = { passJson("p1") }
    private val posts = mutableListOf<Pair<String?, String>>()
    private val puts = mutableListOf<Triple<String, String?, String>>()
    private val checkouts = mutableListOf<String>()
    private var resort = { resortJson() }
    private var etag = "W/\"a\""
    private val ifNoneMatch = mutableListOf<String?>()
    private var resortGone = false
    private var cancelDown = false
    private var mine = { listOf(passJson("p1")) }

    private fun passJson(id: String, status: String = "CONFIRMED", first: String = "2026-12-12", last: String = "2026-12-13", extra: String = "") =
        """{"id":"$id","resortId":"s1","resortName":"Lorica","firstDay":"$first","lastDay":"$last","skiers":2,"status":"$status","cancellable":true,"paidOnline":false$extra}"""

    private fun awaitingJson(url: String? = null) = passJson("p1", "PENDING_PAYMENT",
        extra = (url?.let { ""","checkoutUrl":"$it","paymentMethod":"CARD"""" } ?: "") + ""","paymentExpiresAt":"2026-12-10T09:35:00Z"""")

    private fun resortJson(status: String = "OPEN", reason: String = "SEASON", version: Int = 3, extra: String = ""","seasonStart":"12-01","seasonEnd":"03-31","pricePerDayCents":2500,"dailyCapacity":300""") =
        """{"id":"s1","name":"Lorica","location":{"lat":39.27,"lon":16.47},"status":"$status","statusReason":"$reason","onlinePayment":true,"version":$version$extra}"""

    private fun resortOf(text: String) = json.decodeFromString(SkiResortResponse.serializer(), text)
    private fun passOf(text: String) = json.decodeFromString(SkiPassResponse.serializer(), text)

    private suspend fun TestScope.client(): Pair<SkiPassRepository, SkiRepository> {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val type = headersOf(HttpHeaders.ContentType, "application/json")
        backend.extraRoutes = { request, _ ->
            val path = request.url.encodedPath
            val body = { (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString() }
            val refused = refusal
            fun problem(status: HttpStatusCode, slug: String) = """{"type":"https://geosentinel.dev/problems/$slug","title":"x","status":${status.value}}"""
            val problemType = headersOf(HttpHeaders.ContentType, "application/problem+json")
            when {
                !path.startsWith("/api/v1/ski-") -> null
                offline -> throw IOException("rete assente")
                request.method == HttpMethod.Post && path == "/api/v1/ski-passes" -> {
                    posts += request.headers["Idempotency-Key"] to body()
                    if (refused == null) respond(newPass(), HttpStatusCode.Created, type) else respond(problem(refused.first, refused.second), refused.first, problemType)
                }
                path == "/api/v1/ski-passes/my" ->
                    respond("""{"content":[${mine().joinToString(",")}],"page":{"size":20,"number":0,"totalElements":${mine().size},"totalPages":1}}""", HttpStatusCode.OK, type)
                path.endsWith("/payment/checkout") -> {
                    checkouts += body()
                    respond(awaitingJson("https://checkout.stripe.com/c/pay/cs_1"), HttpStatusCode.OK, type)
                }
                path.endsWith("/payment/sync") -> respond(newPass(), HttpStatusCode.OK, type)
                request.method == HttpMethod.Delete ->
                    if (cancelDown) respond(problem(HttpStatusCode.ServiceUnavailable, "payment-unavailable"), HttpStatusCode.ServiceUnavailable, problemType)
                    else respond("", HttpStatusCode.NoContent)
                path.startsWith("/api/v1/ski-passes/") -> respond(newPass(), HttpStatusCode.OK, type)
                request.method == HttpMethod.Put -> {
                    puts += Triple(path.substringAfterLast('/'), request.headers["If-Match"], body())
                    if (refused == null) respond(resort(), HttpStatusCode.OK, type) else respond(problem(refused.first, refused.second), refused.first, problemType)
                }
                path.endsWith("/nearby") -> respond("[${resort()}]", HttpStatusCode.OK, type)
                path.endsWith("/availability") ->
                    respond("""{"resortId":"s1","from":"2026-12-10","to":"2026-12-10","skiers":1,"days":[{"date":"2026-12-10","open":true,"availablePasses":5}]}""", HttpStatusCode.OK, type)
                resortGone -> respond(problem(HttpStatusCode.NotFound, "not-found"), HttpStatusCode.NotFound, problemType)
                else -> {
                    val match = request.headers[HttpHeaders.IfNoneMatch]
                    ifNoneMatch += match
                    if (match == etag) respond("", HttpStatusCode.NotModified)
                    else respond(resort(), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType to listOf("application/json"), HttpHeaders.ETag to listOf(etag)))
                }
            }
        }
        val (session, http) = sessionWith(backend)
        session.restore()
        assertTrue(session.login("hiker@test.dev", "password-giusta-1").isSuccess)
        return SkiPassRepository({ http }, TEST_BASE_URL, outbox, newKey = { "k${++keys}" }) to SkiRepository({ http }, TEST_BASE_URL, dao, now = { now })
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    // Stato mostrato.

    /** Il motivo accompagna lo stato, e uno stato di ieri non vale: chiuso non deve sembrare aperto senza rete. */
    @Test
    fun `stato con il motivo e mai vecchio`() {
        val closed = resortOf(resortJson("CLOSED")).shownStatus(today, today)
        assertEquals(ShownStatus.CLOSED to Res.string.ski_reason_out_of_season, closed.status to closed.reason)
        val manager = resortOf(resortJson("CLOSED", "MANAGER", extra = ""","overrideUntil":"2026-12-20"""")).shownStatus(today, today)
        assertEquals(Res.string.ski_reason_closed_until, manager.reason)
        assertEquals(LocalDate(2026, 12, 20), manager.until)
        val old = resortOf(resortJson("OPEN")).shownStatus(LocalDate(2026, 12, 9), today)
        assertEquals(ShownStatus.UNKNOWN to Res.string.ski_reason_offline, old.status to old.reason)
        assertEquals(ShownStatus.UNKNOWN, resortOf(resortJson("MAYBE", "BOH")).shownStatus(today, today).status)
    }

    // Cache.

    /** La seconda lettura usa l'ETag; un caricamento dell'area lo toglie, così un 304 non conferma la copia sbagliata. */
    @Test
    fun `etag solo per la copia che lo ha`() = runTest {
        val (_, ski) = client()
        ski.refresh("s1").getOrThrow()
        ski.refresh("s1").getOrThrow()
        assertEquals(listOf(null, "W/\"a\""), ifNoneMatch)

        // Il server cambia, la lista dell'area salva la versione nuova, poi il server torna a quella di prima.
        resort = { resortJson("CLOSED") }
        ski.refreshIn(GeoBounds.of(16.0, 39.0, 16.9, 39.5)).getOrThrow()
        resort = { resortJson("OPEN") }
        ski.refresh("s1").getOrThrow()
        assertEquals(SkiResortResponse.Status.OPEN, ski.observe("s1").first()?.value?.status)
    }

    /** Un impianto che il server non ha più sparisce anche dalla cache, con il suo ETag. */
    @Test
    fun `impianto tolto dal server`() = runTest {
        val (_, ski) = client()
        ski.refresh("s1").getOrThrow()
        resortGone = true
        assertTrue(ski.refresh("s1").isFailure)
        assertNull(ski.observe("s1").first())
        assertTrue(dao.etags.isEmpty())
    }

    /** Senza rete resta la copia salvata, senza errore; senza copia c'è l'errore. */
    @Test
    fun `pagina senza rete`() = runTest {
        val (_, ski) = client()
        ski.refresh("s1").getOrThrow()
        offline = true
        val cached = SkiResortViewModel("s1", ski, today = { today })
        cached.refresh()
        advanceUntilIdle()
        assertEquals("Lorica", cached.state.value.resort?.name)
        assertNull(cached.state.value.error)
        assertFalse(cached.state.value.canBook, "senza disponibilità non si prenota")
        val missing = SkiResortViewModel("s2", ski, today = { today })
        missing.refresh()
        advanceUntilIdle()
        assertTrue(missing.state.value.error != null)
    }

    // Foglio.

    /** Dieci giorni da oggi, il 14 chiuso e il 16 esaurito. */
    private fun days(from: LocalDate, count: Int) = Result.success(
        (0 until count).map { from.plus(DatePeriod(days = it)) }.map { SkiDay(it, open = it.day != 14, availablePasses = if (it.day == 16) 0 else 5) },
    )

    private fun form(passes: SkiPassRepository, owner: String? = "u1", load: suspend (LocalDate, Int) -> Result<List<SkiDay>> = ::days) =
        BookSkiPassViewModel("s1", "Lorica", passes, ownerId = { owner }, today = { today }, loadDays = load)

    private fun day(n: Int) = LocalDate(2026, 12, n)

    /** Si apre sul primo giorno libero, o su quello toccato se è libero. */
    @Test
    fun `giorno iniziale`() = runTest {
        val viewModel = form(client().first)
        viewModel.open(null)
        advanceUntilIdle()
        assertEquals(day(10), viewModel.state.value.first)
        viewModel.open(day(12))
        advanceUntilIdle()
        assertEquals(day(12), viewModel.state.value.first)
        viewModel.open(day(14))
        advanceUntilIdle()
        assertEquals(day(15), viewModel.state.value.first, "il 14 è chiuso: il primo libero della pagina")
    }

    /** Giorni chiusi, esauriti, passati o mai letti non si scelgono, nemmeno in mezzo all'intervallo. */
    @Test
    fun `giorni chiusi non selezionabili`() = runTest {
        val viewModel = form(client().first)
        viewModel.open(day(12))
        advanceUntilIdle()
        for (n in listOf(14, 16, 9)) {
            viewModel.onDayTapped(day(n))
            assertEquals(day(12), viewModel.state.value.first, "giorno $n")
        }
        viewModel.onDayTapped(LocalDate(2027, 1, 20))
        assertEquals(day(12), viewModel.state.value.first, "pagina mai letta")
        // Il 15 è aperto ma il 14 in mezzo no: si ricomincia dal 15.
        viewModel.onDayTapped(day(15))
        assertEquals(day(15) to day(15), viewModel.state.value.first to viewModel.state.value.last)
    }

    /** Lo stesso giorno due volte è uno skipass di un giorno; due giorni, l'intervallo compreso. */
    @Test
    fun `uno o piu giorni compresi`() = runTest {
        val viewModel = form(client().first)
        viewModel.open(day(10))
        advanceUntilIdle()
        viewModel.onDayTapped(day(10))
        assertEquals(1, viewModel.state.value.chosen.size)
        assertFalse(viewModel.state.value.pickingLast)
        viewModel.onDayTapped(day(11))
        viewModel.onDayTapped(day(13))
        assertEquals(listOf(day(11), day(12), day(13)), viewModel.state.value.chosen)
    }

    /** Più di sette giorni: non si estende, si ricomincia dal giorno toccato. */
    @Test
    fun `piu di sette giorni rifiutati`() = runTest {
        val viewModel = form(client().first) { from, count -> Result.success((0 until count).map { SkiDay(from.plus(DatePeriod(days = it)), true, 50) }) }
        viewModel.open(day(10))
        advanceUntilIdle()
        viewModel.onDayTapped(day(16))
        assertEquals(7, viewModel.state.value.chosen.size)
        viewModel.onDayTapped(day(10))
        viewModel.onDayTapped(day(17))
        assertEquals(day(17) to day(17), viewModel.state.value.first to viewModel.state.value.last)
    }

    /** Gli sciatori si fermano ai posti del giorno più pieno e a dieci. */
    @Test
    fun `sciatori entro i posti`() = runTest {
        val viewModel = form(client().first)
        viewModel.open(day(10))
        advanceUntilIdle()
        viewModel.onSkiersChange(9)
        assertEquals(5, viewModel.state.value.skiers)
        viewModel.onSkiersChange(0)
        assertEquals(1, viewModel.state.value.skiers)
    }

    /** Da pagare: si passa alla pagina di pagamento; un altro tocco non prenota di nuovo. */
    @Test
    fun `prenotazione da pagare`() = runTest {
        newPass = { awaitingJson() }
        val viewModel = form(client().first)
        viewModel.open(day(12))
        advanceUntilIdle()
        viewModel.submit()
        viewModel.submit()
        advanceUntilIdle()
        viewModel.submit()
        advanceUntilIdle()
        assertEquals("p1", viewModel.state.value.toPay)
        assertEquals(1, posts.size)
        assertEquals("""{"firstDay":"2026-12-12","lastDay":"2026-12-12","resortId":"s1","skiers":1}""", posts.single().second)
        assertTrue(outbox.rows.value.isEmpty())
    }

    /** 422 resort-closed: messaggio chiaro, niente in coda e giorni riletti. */
    @Test
    fun `impianto chiuso nel frattempo`() = runTest {
        refusal = HttpStatusCode.UnprocessableEntity to "resort-closed"
        var loads = 0
        val viewModel = form(client().first) { from, count -> days(from, count).also { loads++ } }
        viewModel.open(day(12))
        advanceUntilIdle()
        viewModel.submit()
        advanceUntilIdle()
        assertEquals(UiMessage(Res.string.error_resort_closed), viewModel.state.value.error)
        assertTrue(outbox.rows.value.isEmpty())
        assertEquals(2, loads)
    }

    /** Una risposta illeggibile alla disponibilità è un errore, non un crash. */
    @Test
    fun `disponibilita illeggibile`() = runTest {
        val viewModel = form(client().first) { _, _ -> throw IllegalStateException("x") }
        viewModel.open(null)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.pageError != null)
        assertNull(viewModel.state.value.first)
    }

    // Outbox.

    /** Senza rete resta in coda; il nuovo tentativo usa la stessa chiave e lo stesso corpo: nessun doppione. */
    @Test
    fun `nuovo tentativo senza doppioni`() = runTest {
        val (passes) = client()
        offline = true
        assertEquals(BookingOutcome.Queued, passes.book("u1", payload))
        assertEquals("Lorica", passes.observePending("u1").first().single().payload.resortName)
        offline = false
        assertIs<BookingOutcome.Booked<*>>(passes.resendPending("u1").single())
        assertEquals(listOf<String?>("k1"), posts.map { it.first })
        assertTrue(outbox.rows.value.isEmpty())
        assertTrue(passes.resendPending("u1").isEmpty())
    }

    /** Rifiutato dopo la coda: resta visibile finché non si chiude, e non si mescola con le prenotazioni dei rifugi. */
    @Test
    fun `rifiuto dopo la coda`() = runTest {
        val (passes) = client()
        offline = true
        passes.book("u1", payload)
        offline = false
        refusal = HttpStatusCode.UnprocessableEntity to "resort-closed"
        assertIs<BookingOutcome.Rejected>(passes.resendPending("u1").single())
        val rejected = passes.observeRejected("u1").first().single()
        assertEquals("resort-closed", (rejected.error as it.unical.geosentinel_mobile.core.network.ApiError.BusinessRule).slug)
        assertTrue(passes.observeRejected("u2").first().isEmpty())
        passes.dismissRejected(rejected.key)
        assertTrue(outbox.rows.value.isEmpty())
    }

    /** Al logout gli skipass in coda (date personali) si cancellano dal telefono. */
    @Test
    fun `logout svuota la coda`() = runTest {
        val (passes) = client()
        offline = true
        passes.book("u1", payload)
        outbox.clearAfterSession("u1", SessionEnd.LOGOUT)
        assertTrue(outbox.rows.value.isEmpty())
    }

    /** Il foglio dice "in invio" se manca la rete e chiede il profilo da ospite. */
    @Test
    fun `foglio in coda e senza utente`() = runTest {
        val (passes) = client()
        val viewModel = form(passes)
        viewModel.open(day(12))
        advanceUntilIdle()
        offline = true
        viewModel.submit()
        advanceUntilIdle()
        assertEquals(BookingDone.QUEUED, viewModel.state.value.done)
        val guest = form(passes, owner = null)
        guest.open(day(12))
        advanceUntilIdle()
        guest.submit()
        advanceUntilIdle()
        assertTrue(guest.state.value.error != null)
    }

    // Pagamento.

    /** La pagina di pagamento chiama le rotte degli skipass, mai quelle dei rifugi, e il ritorno conferma. */
    @Test
    fun `pagamento dello skipass`() = runTest {
        newPass = { awaitingJson() }
        val (passes) = client()
        val viewModel = PaymentViewModel(passes.paymentSource("p1"))
        advanceUntilIdle()
        assertEquals("Lorica", viewModel.state.value.name)
        viewModel.choose(PayMethod.CARD)
        advanceUntilIdle()
        assertEquals(listOf("""{"method":"CARD"}"""), checkouts)
        assertEquals("https://checkout.stripe.com/c/pay/cs_1", viewModel.state.value.checkoutToOpen)
        newPass = { passJson("p1", extra = "").replace("\"paidOnline\":false", "\"paidOnline\":true") }
        viewModel.onPaymentReturn()
        advanceUntilIdle()
        assertEquals(PayableStatus.CONFIRMED, viewModel.state.value.booking?.status)
    }

    // Elenco.

    /** Da pagare, in arrivo fino all'ultimo giorno compreso, passati. */
    @Test
    fun `gruppi degli skipass`() {
        val sections = listOf(
            passOf(passJson("ieri", first = "2026-12-08", last = "2026-12-09")),
            passOf(passJson("oggi", first = "2026-12-08", last = "2026-12-10")),
            passOf(passJson("futuro")),
            passOf(awaitingJson()),
            passOf(passJson("annullato", "CANCELLED")),
        ).passSections(today)
        assertEquals(listOf("p1"), sections.awaiting.map { it.id })
        assertEquals(listOf("oggi", "futuro"), sections.upcoming.map { it.id })
        assertEquals(listOf("annullato", "ieri"), sections.past.map { it.id })
    }

    /** L'annullamento segna la riga; con 503 resta com'era e il messaggio spiega. */
    @Test
    fun `annullamento`() = runTest {
        val (passes) = client()
        val viewModel = MySkiPassesViewModel(passes, ownerId = { "u1" }, today = { today })
        viewModel.reload()
        advanceUntilIdle()
        cancelDown = true
        viewModel.cancel("p1")
        advanceUntilIdle()
        assertEquals(UiMessage(Res.string.booking_cancel_refund_pending), viewModel.state.value.cancelError)
        assertEquals(SkiPassResponse.Status.CONFIRMED, viewModel.state.value.items.single().status)
        cancelDown = false
        viewModel.cancel("p1")
        advanceUntilIdle()
        assertEquals(SkiPassResponse.Status.CANCELLED, viewModel.state.value.items.single().status)
        assertFalse(viewModel.state.value.items.single().cancellable)
        assertNull(viewModel.state.value.cancelError)
    }

    /** All'apertura parte la coda e la lista si rilegge. */
    @Test
    fun `apertura rimanda la coda`() = runTest {
        val (passes) = client()
        offline = true
        passes.book("u1", payload)
        offline = false
        val viewModel = MySkiPassesViewModel(passes, ownerId = { "u1" }, today = { today })
        viewModel.reload()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.pending.isEmpty())
        assertEquals(listOf("p1"), viewModel.state.value.items.map { it.id })
        assertFalse(viewModel.state.value.loading)
    }

    // Gestione.

    /** Le date dei campi. */
    @Test
    fun `giorno e mese`() {
        assertEquals("12-01", parseDayMonth("01/12"))
        assertEquals("02-29", parseDayMonth("29/2"))
        for (bad in listOf("31/02", "1", "", "00/12", "12-01", "1/1/1")) assertNull(parseDayMonth(bad), bad)
    }

    /** Il salvataggio manda la versione letta e tutti i campi; un campo vuoto toglie il valore. */
    @Test
    fun `impostazioni con la versione`() = runTest {
        val (_, ski) = client()
        val viewModel = SkiSettingsViewModel("s1", ski)
        advanceUntilIdle()
        assertEquals(listOf("01/12", "31/03", "25,00", "300"), viewModel.state.value.run { listOf(start, end, price, capacity) })
        viewModel.onEnd("")
        assertFalse(viewModel.state.value.canSave, "inizio e fine vanno insieme")
        viewModel.onEnd("15/04")
        viewModel.onPrice("")
        resort = { resortJson(version = 4) }
        viewModel.save()
        advanceUntilIdle()
        assertEquals(Triple("settings", "\"3\"", """{"dailyCapacity":300,"seasonEnd":"04-15","seasonStart":"12-01"}"""), puts.single())
        assertTrue(viewModel.state.value.saved)
        // Il salvataggio dopo usa la versione nuova.
        viewModel.save()
        advanceUntilIdle()
        assertEquals("\"4\"", puts.last().second)
    }

    /** 409: con una versione vecchia si ricarica; con la capienza sotto i venduti si spiega. */
    @Test
    fun `conflitti delle impostazioni`() = runTest {
        val (_, ski) = client()
        val viewModel = SkiSettingsViewModel("s1", ski)
        advanceUntilIdle()
        refusal = HttpStatusCode.Conflict to "capacity-exceeded"
        viewModel.onCapacity("1")
        viewModel.save()
        advanceUntilIdle()
        assertEquals(UiMessage(Res.string.ski_settings_capacity_sold), viewModel.state.value.error)
        assertEquals("1", viewModel.state.value.capacity)

        refusal = HttpStatusCode.Conflict to "concurrent-modification"
        resort = { resortJson(version = 9) }
        etag = "W/\"b\""
        viewModel.save()
        advanceUntilIdle()
        assertEquals(UiMessage(Res.string.ski_manage_reloaded), viewModel.state.value.error)
        assertEquals(9, viewModel.state.value.resort?.version)
        assertEquals("300", viewModel.state.value.capacity)
    }

    /** Chiusura fino a una data valida, e ritorno alla stagione senza data. */
    @Test
    fun `apertura e chiusura`() = runTest {
        val (_, ski) = client()
        val viewModel = SkiOverrideViewModel("s1", ski, today = { today })
        advanceUntilIdle()
        viewModel.onChoice(SkiOverrideChoice.CLOSED)
        viewModel.onUntil(day(9))
        assertFalse(viewModel.state.value.canSave)
        viewModel.onUntil(day(20))
        resort = { resortJson("CLOSED", "MANAGER", version = 4, extra = ""","overrideUntil":"2026-12-20"""") }
        viewModel.save()
        advanceUntilIdle()
        assertEquals(Triple("override", "\"3\"", """{"status":"CLOSED","until":"2026-12-20"}"""), puts.single())
        assertEquals(SkiOverrideChoice.CLOSED, viewModel.state.value.choice)
        // La pagina dell'impianto lo vede subito, dalla cache.
        assertEquals(SkiResortResponse.Status.CLOSED, ski.observe("s1").first()?.value?.status)
        viewModel.onChoice(SkiOverrideChoice.SEASON)
        viewModel.save()
        advanceUntilIdle()
        assertEquals(Triple("override", "\"4\"", "{}"), puts.last())
    }
}
