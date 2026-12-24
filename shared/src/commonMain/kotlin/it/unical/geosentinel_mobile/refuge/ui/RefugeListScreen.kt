// Scheda Rifugi con i due segmenti "Esplora" (rifugi vicini con foto e distanza) e "Prenotazioni" (prossimo
// soggiorno, prenotazioni in arrivo e passate, avvisi dei rifiuti e foglio delle azioni su una prenotazione).
package it.unical.geosentinel_mobile.refuge.ui

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.aspectRatio
import geosentinel_mobile.shared.generated.resources.booking_open
import geosentinel_mobile.shared.generated.resources.refuge_price_ask
import it.unical.geosentinel_mobile.core.ui.GroupIconIndent
import geosentinel_mobile.shared.generated.resources.ski_passes_tab
import it.unical.geosentinel_mobile.ski.ui.skiPassItems
import it.unical.geosentinel_mobile.ski.ui.SkiPassDialogs
import it.unical.geosentinel_mobile.ski.ui.MySkiPassesViewModel
import it.unical.geosentinel_mobile.core.network.ApiError
import it.unical.geosentinel_mobile.payment.ui.hourLabel
import geosentinel_mobile.shared.generated.resources.booking_cancel_body_refund
import geosentinel_mobile.shared.generated.resources.my_bookings_awaiting_title
import geosentinel_mobile.shared.generated.resources.booking_pay_now
import geosentinel_mobile.shared.generated.resources.booking_status_awaiting
import geosentinel_mobile.shared.generated.resources.booking_status_refunded
import geosentinel_mobile.shared.generated.resources.booking_awaiting_until
import it.unical.geosentinel_mobile.core.ui.PrimaryPillButton
import it.unical.geosentinel_mobile.refuge.data.BookingPayload
import it.unical.geosentinel_mobile.refuge.data.isAwaitingPayment
import geosentinel_mobile.shared.generated.resources.refuge_per_night_short
import it.unical.geosentinel_mobile.core.ui.formatEuro
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.booking_cancel
import geosentinel_mobile.shared.generated.resources.booking_cancel_body
import geosentinel_mobile.shared.generated.resources.booking_cancel_title
import geosentinel_mobile.shared.generated.resources.booking_guests_count
import geosentinel_mobile.shared.generated.resources.booking_keep
import geosentinel_mobile.shared.generated.resources.booking_nights_count
import geosentinel_mobile.shared.generated.resources.booking_rejected_expired
import geosentinel_mobile.shared.generated.resources.booking_rejected_ok
import geosentinel_mobile.shared.generated.resources.booking_status_cancelled
import geosentinel_mobile.shared.generated.resources.booking_status_pending
import geosentinel_mobile.shared.generated.resources.booking_status_unknown
import geosentinel_mobile.shared.generated.resources.my_bookings_empty_body
import geosentinel_mobile.shared.generated.resources.my_bookings_empty_title
import geosentinel_mobile.shared.generated.resources.my_bookings_explore
import geosentinel_mobile.shared.generated.resources.my_bookings_in_days
import geosentinel_mobile.shared.generated.resources.my_bookings_in_progress
import geosentinel_mobile.shared.generated.resources.my_bookings_loading
import geosentinel_mobile.shared.generated.resources.my_bookings_next_title
import geosentinel_mobile.shared.generated.resources.my_bookings_past_title
import geosentinel_mobile.shared.generated.resources.my_bookings_refuge_unknown
import geosentinel_mobile.shared.generated.resources.my_bookings_rejected_title
import geosentinel_mobile.shared.generated.resources.my_bookings_today
import geosentinel_mobile.shared.generated.resources.my_bookings_tomorrow
import geosentinel_mobile.shared.generated.resources.my_bookings_upcoming_title
import geosentinel_mobile.shared.generated.resources.refuge_altitude
import geosentinel_mobile.shared.generated.resources.refuge_beds
import geosentinel_mobile.shared.generated.resources.refuge_call
import geosentinel_mobile.shared.generated.resources.refuge_directions
import geosentinel_mobile.shared.generated.resources.refuge_open
import geosentinel_mobile.shared.generated.resources.refuges_empty_body
import geosentinel_mobile.shared.generated.resources.refuges_empty_title
import geosentinel_mobile.shared.generated.resources.refuges_loading
import geosentinel_mobile.shared.generated.resources.refuges_near_area
import geosentinel_mobile.shared.generated.resources.refuges_near_me
import geosentinel_mobile.shared.generated.resources.refuges_tab_bookings
import geosentinel_mobile.shared.generated.resources.refuges_tab_bookings_badge
import geosentinel_mobile.shared.generated.resources.refuges_tab_explore
import geosentinel_mobile.shared.generated.resources.refuges_title
import it.unical.geosentinel_mobile.api.model.BookingResponse
import it.unical.geosentinel_mobile.api.model.MediaResponse
import it.unical.geosentinel_mobile.api.model.RefugeResponse
import it.unical.geosentinel_mobile.core.location.GeoPoint
import it.unical.geosentinel_mobile.core.location.distanceTo
import it.unical.geosentinel_mobile.core.location.toGeoPoint
import it.unical.geosentinel_mobile.core.ui.EmptyState
import it.unical.geosentinel_mobile.core.ui.ErrorState
import it.unical.geosentinel_mobile.core.ui.FormErrorBanner
import it.unical.geosentinel_mobile.core.ui.GroupCard
import it.unical.geosentinel_mobile.core.ui.GroupDivider
import it.unical.geosentinel_mobile.core.ui.GroupRow
import it.unical.geosentinel_mobile.core.ui.LargeTitlePage
import it.unical.geosentinel_mobile.core.ui.LoadingMore
import it.unical.geosentinel_mobile.core.ui.MetaLine
import it.unical.geosentinel_mobile.core.ui.PageMaxWidth
import it.unical.geosentinel_mobile.core.ui.SectionHeader
import it.unical.geosentinel_mobile.core.ui.SegmentedControl
import it.unical.geosentinel_mobile.core.ui.SkeletonRows
import it.unical.geosentinel_mobile.core.ui.TonalPillButton
import it.unical.geosentinel_mobile.core.ui.TapCard
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import it.unical.geosentinel_mobile.core.ui.SkyPicture
import it.unical.geosentinel_mobile.core.ui.LocalDirections
import it.unical.geosentinel_mobile.core.ui.groupedItem
import it.unical.geosentinel_mobile.core.ui.rememberDialer
import it.unical.geosentinel_mobile.core.ui.resolve
import it.unical.geosentinel_mobile.core.ui.uiMessage
import it.unical.geosentinel_mobile.hazard.ui.distanceLabel
import it.unical.geosentinel_mobile.media.data.MediaRepository
import it.unical.geosentinel_mobile.media.ui.photoRequest
import it.unical.geosentinel_mobile.media.ui.rememberSignedUrl
import it.unical.geosentinel_mobile.core.db.QueuedBooking
import it.unical.geosentinel_mobile.trail.ui.DefaultArea
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.maplibre.compose.location.LocationPermission
import org.maplibre.compose.location.rememberLocationState
import kotlin.time.Duration.Companion.seconds
import it.unical.geosentinel_mobile.core.ui.AppIcons

/** Quanto si aspetta la posizione (con il permesso già concesso) prima di ripiegare sull'area di partenza della mappa. */
private val FixWait = 3.seconds

/** Indice del segmento "Esplora" della scheda Rifugi. */
const val REFUGES_EXPLORE = 0
/** Indice del segmento "Prenotazioni" della scheda Rifugi. */
const val REFUGES_BOOKINGS = 1
/** Indice del segmento "Skipass" della scheda Rifugi. */
const val REFUGES_SKI_PASSES = 2

/**
 * Scheda Rifugi, con due viste.
 *
 * Esplora: i rifugi entro 50 km, dal più vicino, con la foto. Se il permesso della posizione è già concesso si parte
 * dalla posizione dell'utente; altrimenti dall'area di partenza della mappa, senza chiedere il permesso (lo chiede la
 * mappa, quando serve).
 *
 * Prenotazioni: il prossimo soggiorno come un biglietto, poi le prenotazioni in arrivo e quelle passate. Un tocco su
 * una prenotazione apre un foglio con le azioni (apri il rifugio, indicazioni, chiamata, annulla). "Paga ora" apre la
 * pagina di pagamento ([onPay]).
 *
 * Il segmento scelto ([segment]) è tenuto da App, così "Vedi le prenotazioni" (dal foglio "Prenota" o dal Profilo)
 * apre direttamente la vista giusta.
 */
@Composable
fun RefugeListScreen(segment: Int, onSegment: (Int) -> Unit, onOpenRefuge: (String) -> Unit, onPay: (String) -> Unit, onOpenSkiResort: (String) -> Unit, onPaySkiPass: (String) -> Unit, onOpenMap: () -> Unit) {
    val listViewModel = koinViewModel<RefugeListViewModel>()
    val bookingsViewModel = koinViewModel<MyBookingsViewModel>()
    val list by listViewModel.state.collectAsStateWithLifecycle()
    val covers by listViewModel.covers.collectAsStateWithLifecycle()
    val bookings by bookingsViewModel.state.collectAsStateWithLifecycle()
    val skiViewModel = koinViewModel<MySkiPassesViewModel>()
    val skiPasses by skiViewModel.state.collectAsStateWithLifecycle()
    val location = rememberLocationState()

    // A ogni ingresso nella scheda (e quando cambia il permesso) i rifugi si ricaricano, perché posti e posizione
    // possono essere cambiati.
    LaunchedEffect(location.permission is LocationPermission.Granted) {
        val fix = if (location.permission is LocationPermission.Granted) {
            withTimeoutOrNull(FixWait) { snapshotFlow { location.lastLocation }.filterNotNull().first() }
        } else {
            null
        }
        if (fix != null) listViewModel.load(fix.position.toGeoPoint(), nearMe = true) else listViewModel.load(DefaultArea, nearMe = false)
    }

    // A ogni apertura delle prenotazioni (anche tornando dal foglio "Prenota" di un rifugio) la lista si rilegge: il
    // ViewModel vive quanto la scheda e altrimenti non saprebbe della prenotazione nuova.
    LaunchedEffect(segment) {
        when (segment) {
            REFUGES_BOOKINGS -> bookingsViewModel.reload()
            REFUGES_SKI_PASSES -> skiViewModel.reload()
        }
    }

    // Id della prenotazione di cui è aperto il foglio delle azioni e di quella in attesa di conferma dell'annullamento.
    var actionsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var confirming by rememberSaveable { mutableStateOf<String?>(null) }

    // Prenotazioni in invio o rifiutate: un pallino sul segmento richiama l'attenzione dell'utente.
    val attention = bookings.pending.size + bookings.rejected.size
    val badgeLabel = pluralStringResource(Res.plurals.refuges_tab_bookings_badge, attention, attention)
    val skiAttention = skiPasses.pending.size + skiPasses.rejected.size
    val skiBadgeLabel = pluralStringResource(Res.plurals.refuges_tab_bookings_badge, skiAttention, skiAttention)
    val badges = buildMap {
        if (attention > 0) put(REFUGES_BOOKINGS, badgeLabel)
        if (skiAttention > 0) put(REFUGES_SKI_PASSES, skiBadgeLabel)
    }

    LargeTitlePage(
        title = stringResource(Res.string.refuges_title),
        outdoor = true,
        below = {
            SegmentedControl(
                options = listOf(stringResource(Res.string.refuges_tab_explore), stringResource(Res.string.refuges_tab_bookings), stringResource(Res.string.ski_passes_tab)),
                selected = segment,
                onSelect = onSegment,
                badges = badges,
            )
        },
        refreshing = when (segment) {
            REFUGES_BOOKINGS -> bookings.refreshing
            REFUGES_SKI_PASSES -> skiPasses.refreshing
            else -> false
        },
        onRefresh = when (segment) {
            REFUGES_BOOKINGS -> bookingsViewModel::refresh
            REFUGES_SKI_PASSES -> skiViewModel::refresh
            else -> null
        },
    ) {
        if (segment == REFUGES_EXPLORE) {
            exploreItems(list, covers, onRetry = listViewModel::retry, onCover = listViewModel::loadCover, onOpenRefuge = onOpenRefuge)
        } else if (segment == REFUGES_SKI_PASSES) {
            skiPassItems(skiPasses, skiViewModel, onOpenMap = onOpenMap, onPay = onPaySkiPass)
        } else {
            bookingItems(
                state = bookings,
                viewModel = bookingsViewModel,
                onExplore = { onSegment(REFUGES_EXPLORE) },
                onOpen = { actionsFor = it },
                onPay = onPay,
            )
        }
    }

    if (segment == REFUGES_SKI_PASSES) SkiPassDialogs(skiPasses, skiViewModel, onPay = onPaySkiPass, onOpenResort = onOpenSkiResort)

    val opened = actionsFor?.let { id -> bookings.items.firstOrNull { it.id == id } }
    if (opened != null) {
        BookingActionsSheet(
            booking = opened,
            refuge = bookings.refuges[opened.refugeId],
            canCancel = bookingsViewModel.canCancel(opened),
            onPay = {
                actionsFor = null
                onPay(opened.id)
            },
            onOpenRefuge = {
                actionsFor = null
                onOpenRefuge(opened.refugeId)
            },
            // Un solo elemento modale alla volta: il dialogo di conferma compare dopo che il foglio si è chiuso.
            onCancel = {
                actionsFor = null
                confirming = opened.id
            },
            onDismiss = { actionsFor = null },
        )
    }
    confirming?.let { id ->
        val refunds = bookings.items.any { it.id == id && it.paidOnline }
        AlertDialog(
            onDismissRequest = { confirming = null },
            title = { Text(stringResource(Res.string.booking_cancel_title)) },
            text = { Text(stringResource(if (refunds) Res.string.booking_cancel_body_refund else Res.string.booking_cancel_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirming = null
                    bookingsViewModel.cancel(id)
                }) { Text(stringResource(Res.string.booking_cancel), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirming = null }) { Text(stringResource(Res.string.booking_keep)) } },
        )
    }
}

// Esplora.

/** Elementi della lista del segmento Esplora: caricamento, errore, lista vuota oppure le card dei rifugi. */
private fun LazyListScope.exploreItems(
    list: RefugeList,
    covers: Map<String, MediaResponse?>,
    onRetry: () -> Unit,
    onCover: (String) -> Unit,
    onOpenRefuge: (String) -> Unit,
) {
    when (list) {
        RefugeList.Loading -> item(key = "loading") { SkeletonRows(loadingLabel = stringResource(Res.string.refuges_loading)) }
        is RefugeList.Failed -> item(key = "error") { ErrorState(list.message.resolve(), onRetry = onRetry) }
        is RefugeList.Loaded -> if (list.refuges.isEmpty()) {
            item(key = "empty") { EmptyState(stringResource(Res.string.refuges_empty_title), stringResource(Res.string.refuges_empty_body)) }
        } else {
            item(key = "where") {
                Text(
                    stringResource(if (list.nearMe) Res.string.refuges_near_me else Res.string.refuges_near_area),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp),
                )
            }
            // Una card per elemento: la lista è lazy, quindi le copertine si chiedono solo per le card che entrano in
            // vista.
            itemsIndexed(list.refuges, key = { _, refuge -> "refuge-" + refuge.id }) { _, refuge ->
                LaunchedEffect(refuge.id) { onCover(refuge.id) }
                RefugeCard(
                    refuge,
                    from = list.from,
                    cover = covers[refuge.id],
                    coverKnown = refuge.id in covers,
                    modifier = Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp),
                ) { onOpenRefuge(refuge.id) }
            }
        }
    }
}

/**
 * Card di un rifugio: la foto a tutta larghezza con la distanza da [from] sopra, poi nome, quota, posti e stagione, e in
 * fondo il prezzo e "Prenota". Tutta la card apre il dettaglio, dove si prenota. [coverKnown] dice se la risposta sulla
 * copertina è già arrivata.
 */
@Composable
private fun RefugeCard(
    refuge: RefugeResponse,
    from: GeoPoint,
    cover: MediaResponse?,
    coverKnown: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    TapCard(onClick = onClick, modifier = modifier, onClickLabel = stringResource(Res.string.refuge_open)) {
        Box {
            Cover(cover, loading = !coverKnown)
            Row(Modifier.padding(12.dp).photoPill().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Navigation, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(distanceLabel(from.distanceTo(refuge.location.toGeoPoint())), style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }
        Column(Modifier.padding(16.dp)) {
            Text(refuge.name, style = MaterialTheme.typography.titleLarge)
            MetaLine(
                listOf(
                    refuge.altitudeM?.let { stringResource(Res.string.refuge_altitude, it) },
                    pluralStringResource(Res.plurals.refuge_beds, refuge.capacity, refuge.capacity),
                    refuge.season,
                ),
                Modifier.padding(top = 4.dp),
            )
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                val cents = refuge.pricePerNightCents
                if (cents != null) {
                    PriceLabel(cents, stringResource(Res.string.refuge_per_night_short), Modifier.weight(1f))
                } else {
                    Text(stringResource(Res.string.refuge_price_ask), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f).padding(end = 12.dp))
                }
                // Solo aspetto: il tocco è quello della card.
                Surface(color = colors.primaryContainer, contentColor = colors.onPrimaryContainer, shape = CircleShape) {
                    Row(Modifier.heightIn(min = 40.dp).padding(start = 16.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(Res.string.booking_open), style = MaterialTheme.typography.labelLarge)
                        Icon(AppIcons.ChevronRight, contentDescription = null, modifier = Modifier.padding(start = 4.dp).size(18.dp))
                    }
                }
            }
        }
    }
}

/** Prezzo in evidenza con l'unità accanto più piccola, come "42,50 € a notte". */
@Composable
internal fun PriceLabel(cents: Int, unit: String, modifier: Modifier = Modifier) {
    // Con il testo ingrandito l'unità va a capo intera, sotto il prezzo.
    FlowRow(modifier.semantics(mergeDescendants = true) { }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(formatEuro(cents), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.alignByBaseline())
        Text(unit, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.alignByBaseline())
    }
}

/**
 * Copertina della card: la foto del rifugio oppure, se non ce n'è, il cielo dell'ora sopra le creste. Mentre la
 * risposta non è arrivata ([loading]) resta un riquadro colorato. È decorativa per lo screen reader, perché il nome è
 * scritto sotto.
 */
@Composable
private fun Cover(cover: MediaResponse?, loading: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clearAndSetSemantics { },
    ) {
        if (cover == null) {
            // Senza foto: il cielo dell'ora sopra le creste, come nelle testate delle pagine.
            if (!loading) SkyPicture(Modifier.matchParentSize())
        } else {
            val media = koinInject<MediaRepository>()
            val signed = rememberSignedUrl(media, cover.id)
            val scope = rememberCoroutineScope()
            signed.url?.let { url ->
                AsyncImage(
                    model = photoRequest(url, cover.id),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onError = { scope.launch { signed.onDownloadFailed() } },
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
    }
}

// Prenotazioni.

/**
 * Elementi della lista del segmento Prenotazioni: errore dell'annullamento, avvisi dei rifiuti, poi il prossimo
 * soggiorno, le prenotazioni in arrivo e le passate, con il caricamento delle pagine successive in fondo.
 */
private fun LazyListScope.bookingItems(
    state: MyBookingsUiState,
    viewModel: MyBookingsViewModel,
    onExplore: () -> Unit,
    onOpen: (String) -> Unit,
    onPay: (String) -> Unit,
) {
    val cancelError = state.cancelError
    if (cancelError != null) {
        item(key = "cancel-error") {
            Box(Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
                FormErrorBanner(cancelError.resolve())
            }
        }
    }
    // Prenotazioni passate dalla coda e poi rifiutate o scadute: l'utente le aveva viste "in invio" e qui scopre che
    // non esistono.
    state.rejected.forEach { rejected ->
        item(key = "rejected-" + rejected.key) {
            val payload = rejected.payload
            RejectedNotice(
                (state.refugeNames[payload.refugeId] ?: stringResource(Res.string.my_bookings_refuge_unknown)) + " · " +
                    stayLabel(payload.checkIn, payload.checkOut, null, payload.guests),
                rejected.error,
            ) { viewModel.dismissRejected(rejected.key) }
        }
    }
    val error = state.error
    when {
        state.items.isEmpty() && state.loading -> item(key = "loading") {
            SkeletonRows(count = 3, thumb = false, loadingLabel = stringResource(Res.string.my_bookings_loading))
        }
        state.items.isEmpty() && error != null -> item(key = "error") { ErrorState(error.resolve(), onRetry = viewModel::retry) }
        state.items.isEmpty() && state.pending.isEmpty() && state.rejected.isEmpty() -> item(key = "empty") {
            EmptyState(
                stringResource(Res.string.my_bookings_empty_title),
                stringResource(Res.string.my_bookings_empty_body),
            ) { TonalPillButton(stringResource(Res.string.my_bookings_explore), onClick = onExplore) }
        }
        else -> {
            val sections = viewModel.sections(state.items)
            val today = viewModel.today()
            // Da pagare: in cima, perché il posto si perde alla scadenza.
            if (sections.awaiting.isNotEmpty()) {
                item(key = "awaiting-title") { SectionHeader(stringResource(Res.string.my_bookings_awaiting_title)) }
                sections.awaiting.forEach { booking ->
                    item(key = "awaiting-" + booking.id) {
                        AwaitingPayment(
                            booking,
                            state.refugeNames[booking.refugeId],
                            onPay = { onPay(booking.id) },
                            onClick = { onOpen(booking.id) },
                        )
                    }
                }
            }
            sections.next?.let { next ->
                item(key = "next-title") { SectionHeader(stringResource(Res.string.my_bookings_next_title)) }
                item(key = "next-" + next.id) { NextStay(next, state.refuges[next.refugeId], today) { onOpen(next.id) } }
            }
            // In arrivo: prima quelle in coda (in invio), poi le confermate dalla più vicina.
            val upcomingRows = state.pending.map { BookingRowData.Pending(it) } + sections.upcoming.map { BookingRowData.Server(it) }
            if (upcomingRows.isNotEmpty()) {
                item(key = "upcoming-title") { SectionHeader(stringResource(Res.string.my_bookings_upcoming_title)) }
                bookingRows("upcoming", upcomingRows, state, onOpen)
            }
            if (sections.past.isNotEmpty()) {
                item(key = "past-title") { SectionHeader(stringResource(Res.string.my_bookings_past_title)) }
                bookingRows("past", sections.past.map { BookingRowData.Server(it) }, state, onOpen, muted = true)
            }
            when {
                state.loadingMore -> item(key = "more") { LoadingMore() }
                error != null -> item(key = "more-error") { ErrorState(error.resolve(), onRetry = viewModel::retry, compact = true) }
                // Elemento invisibile in fondo: quando entra in vista chiede la pagina successiva.
                !state.endReached -> item(key = "more-trigger") {
                    LaunchedEffect(state.items.size) { viewModel.loadMore() }
                    Spacer(Modifier.height(1.dp))
                }
            }
        }
    }
}

/** Riga della lista: una prenotazione del server oppure una in coda nell'outbox, che non ha ancora un id e non si apre. */
private sealed interface BookingRowData {
    /** Prenotazione ricevuta dal server. */
    data class Server(val booking: BookingResponse) : BookingRowData
    /** Prenotazione ancora in coda nell'outbox. */
    data class Pending(val pending: QueuedBooking<BookingPayload>) : BookingRowData
}

/** Aggiunge alla lista un gruppo di righe in una card unica; [group] rende uniche le chiavi, [muted] spegne i colori. */
private fun LazyListScope.bookingRows(
    group: String,
    rows: List<BookingRowData>,
    state: MyBookingsUiState,
    onOpen: (String) -> Unit,
    muted: Boolean = false,
) {
    itemsIndexed(rows, key = { _, row ->
        when (row) {
            is BookingRowData.Server -> "$group-" + row.booking.id
            is BookingRowData.Pending -> "$group-pending-" + row.pending.key
        }
    }) { index, row ->
        Box(
            Modifier
                .widthIn(max = PageMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .groupedItem(first = index == 0, last = index == rows.lastIndex),
        ) {
            Column {
                if (index > 0) GroupDivider(84.dp)
                when (row) {
                    is BookingRowData.Server -> BookingRow(
                        name = state.refugeNames[row.booking.refugeId] ?: stringResource(Res.string.my_bookings_refuge_unknown),
                        day = row.booking.checkIn,
                        details = stayLabel(row.booking.checkIn, row.booking.checkOut, null, row.booking.guests) +
                            (row.booking.totalPriceCents?.let { " · " + formatEuro(it) } ?: ""),
                        status = row.booking.statusLabel(),
                        muted = muted,
                        onClick = { onOpen(row.booking.id) },
                    )
                    is BookingRowData.Pending -> BookingRow(
                        name = state.refugeNames[row.pending.payload.refugeId] ?: stringResource(Res.string.my_bookings_refuge_unknown),
                        day = row.pending.payload.checkIn,
                        details = stayLabel(row.pending.payload.checkIn, row.pending.payload.checkOut, null, row.pending.payload.guests),
                        status = stringResource(Res.string.booking_status_pending),
                        pending = true,
                        onClick = null,
                    )
                }
            }
        }
    }
}

/**
 * Riga di una prenotazione: blocco della data, nome del rifugio e riga con date, notti e persone. Lo stato compare
 * sotto, così nome e date hanno tutta la larghezza, e solo quando non è quello normale (per una prenotazione confermata non si scrive nulla); con [pending] c'è
 * anche una rotella. Con [onClick] null la riga non si può toccare.
 */
@Composable
internal fun BookingRow(
    name: String,
    day: LocalDate,
    details: String,
    status: String?,
    onClick: (() -> Unit)?,
    muted: Boolean = false,
    pending: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        DateBlock(day, muted = muted)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                color = if (muted) colors.onSurfaceVariant else colors.onSurface,
            )
            Text(
                // Le date su una riga, notti, persone e prezzo su quella sotto: così non si spezzano a metà.
                details.replaceFirst(" · ", "\n"),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (status != null) {
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (pending) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(status, style = MaterialTheme.typography.labelMedium, color = if (muted) colors.onSurfaceVariant else colors.onSurface)
                }
            }
        }
    }
}

/**
 * Prossimo soggiorno disegnato come biglietto, con una nota sui giorni che mancano (oppure "in corso") e, se il
 * rifugio è noto, le azioni "Chiama" e "Indicazioni" sotto la perforazione.
 */
@Composable
private fun NextStay(booking: BookingResponse, refuge: RefugeResponse?, today: LocalDate, onClick: () -> Unit) {
    val dial = rememberDialer()
    val directions = LocalDirections.current
    val days = (booking.checkIn.toEpochDays() - today.toEpochDays()).toInt()
    val note = when {
        days < 0 -> stringResource(Res.string.my_bookings_in_progress)
        days == 0 -> stringResource(Res.string.my_bookings_today)
        days == 1 -> stringResource(Res.string.my_bookings_tomorrow)
        else -> pluralStringResource(Res.plurals.my_bookings_in_days, days, days)
    }
    Box(Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp)) {
        StayTicket(
            refugeName = refuge?.name ?: stringResource(Res.string.my_bookings_refuge_unknown),
            checkIn = booking.checkIn,
            checkOut = booking.checkOut,
            guests = booking.guests,
            note = note,
            totalCents = booking.totalPriceCents,
            modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
            actions = if (refuge == null) null else {
                {
                    refuge.phone?.let { phone ->
                        TonalPillButton(stringResource(Res.string.refuge_call), onClick = { dial(phone) }, icon = AppIcons.Phone, modifier = Modifier.weight(1f))
                    }
                    TonalPillButton(
                        stringResource(Res.string.refuge_directions),
                        onClick = { directions(refuge.name, refuge.location.lat, refuge.location.lon) },
                        icon = AppIcons.Navigation,
                        modifier = Modifier.weight(1f),
                    )
                }
            },
        )
    }
}

/** Prenotazione da pagare: il biglietto con la scadenza del pagamento e "Paga ora". */
@Composable
private fun AwaitingPayment(booking: BookingResponse, refugeName: String?, onPay: () -> Unit, onClick: () -> Unit) {
    val expiry = booking.paymentExpiresAt?.hourLabel()
    Box(Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
        StayTicket(
            refugeName = refugeName ?: stringResource(Res.string.my_bookings_refuge_unknown),
            checkIn = booking.checkIn,
            checkOut = booking.checkOut,
            guests = booking.guests,
            note = if (expiry != null) stringResource(Res.string.booking_awaiting_until, expiry) else stringResource(Res.string.booking_status_awaiting),
            totalCents = booking.totalPriceCents,
            modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
            actions = { PrimaryPillButton(stringResource(Res.string.booking_pay_now), onClick = onPay) },
        )
    }
}

/**
 * Avviso di una prenotazione in coda rifiutata dal server, o scaduta: riquadro nel colore degli errori con il motivo
 * e il pulsante "Ho capito", che lo chiude.
 */
@Composable
internal fun RejectedNotice(summary: String, error: ApiError?, onDismiss: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Text(stringResource(Res.string.my_bookings_rejected_title), style = MaterialTheme.typography.titleMedium)
            Text(
                summary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 2.dp),
            )
            Text(
                error?.uiMessage()?.resolve() ?: stringResource(Res.string.booking_rejected_expired),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.booking_rejected_ok), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * Foglio con le azioni su una prenotazione: il biglietto di riepilogo, poi apri il rifugio, indicazioni, chiamata e,
 * separato in fondo, l'annullamento (che chiede conferma). Ogni azione chiude prima il foglio con l'animazione.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookingActionsSheet(
    booking: BookingResponse,
    refuge: RefugeResponse?,
    canCancel: Boolean,
    onPay: () -> Unit,
    onOpenRefuge: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    val dial = rememberDialer()
    val directions = LocalDirections.current
    val close: (() -> Unit) -> Unit = { then -> scope.launch { sheetState.hide() }.invokeOnCompletion { then() } }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.background) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
        ) {
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                StayTicket(
                    refugeName = refuge?.name ?: stringResource(Res.string.my_bookings_refuge_unknown),
                    checkIn = booking.checkIn,
                    checkOut = booking.checkOut,
                    guests = booking.guests,
                    note = booking.statusLabel(),
                    totalCents = booking.totalPriceCents,
                )
                Spacer(Modifier.height(16.dp))
                if (booking.isAwaitingPayment) {
                    PrimaryPillButton(stringResource(Res.string.booking_pay_now), onClick = { close(onPay) })
                    Spacer(Modifier.height(16.dp))
                }
                GroupCard {
                    GroupRow(stringResource(Res.string.refuge_open), icon = AppIcons.House, onClick = { close(onOpenRefuge) })
                    if (refuge != null) {
                        GroupDivider(GroupIconIndent)
                        GroupRow(
                            stringResource(Res.string.refuge_directions),
                            icon = AppIcons.Navigation,
                            chevron = false,
                            onClick = { close { directions(refuge.name, refuge.location.lat, refuge.location.lon) } },
                        )
                        refuge.phone?.let { phone ->
                            GroupDivider(GroupIconIndent)
                            GroupRow(stringResource(Res.string.refuge_call), icon = AppIcons.Phone, chevron = false, onClick = { dial(phone) })
                        }
                    }
                }
                if (canCancel) {
                    Spacer(Modifier.height(16.dp))
                    GroupCard {
                        // Colore degli errori del tema e non rosso: annullare non è un'emergenza, il rosso resta all'SOS.
                        GroupRow(
                            stringResource(Res.string.booking_cancel),
                            color = MaterialTheme.colorScheme.error,
                            chevron = false,
                            onClick = { close(onCancel) },
                        )
                    }
                }
            }
        }
    }
}

/** Stato da scrivere accanto a una prenotazione: null per quelle confermate, che sono il caso normale. */
@Composable
private fun BookingResponse.statusLabel(): String? = when (status) {
    BookingResponse.Status.CONFIRMED -> null
    BookingResponse.Status.PENDING_PAYMENT -> stringResource(Res.string.booking_status_awaiting)
    BookingResponse.Status.CANCELLED ->
        stringResource(if (paidOnline) Res.string.booking_status_refunded else Res.string.booking_status_cancelled)
    BookingResponse.Status.unknown_default_open_api -> stringResource(Res.string.booking_status_unknown)
}

/**
 * Riga di riepilogo del soggiorno: arrivo e partenza abbreviati, numero di notti e numero di persone. Se [nights] è
 * null si calcola dalle date.
 */
@Composable
internal fun stayLabel(checkIn: LocalDate, checkOut: LocalDate, nights: Int?, guests: Int): String {
    val count = nights ?: (checkOut.toEpochDays() - checkIn.toEpochDays()).toInt()
    return "${checkIn.shortLabel()} → ${checkOut.shortLabel()} · " +
        pluralStringResource(Res.plurals.booking_nights_count, count, count) + " · " +
        pluralStringResource(Res.plurals.booking_guests_count, guests, guests)
}
