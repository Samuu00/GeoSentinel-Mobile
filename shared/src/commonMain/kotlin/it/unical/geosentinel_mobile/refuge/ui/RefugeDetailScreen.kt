// Pagina di dettaglio di un rifugio: foto o mappa in testata, dati principali, contatti, disponibilità delle
// prossime notti con "Prenota", descrizione, servizi, sentieri vicini e, per chi lo gestisce, la modifica dei posti letto.
package it.unical.geosentinel_mobile.refuge.ui

import it.unical.geosentinel_mobile.core.ui.theme.StatusBarOverDark
import androidx.compose.ui.graphics.Brush
import it.unical.geosentinel_mobile.trail.data.MapType
import it.unical.geosentinel_mobile.core.ui.theme.isDarkTheme
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.graphics.vector.ImageVector
import it.unical.geosentinel_mobile.core.ui.InfoChip
import it.unical.geosentinel_mobile.core.ui.MetaLine
import it.unical.geosentinel_mobile.core.ui.pageBottomInset
import geosentinel_mobile.shared.generated.resources.refuge_per_night_short
import it.unical.geosentinel_mobile.core.ui.Fading
import it.unical.geosentinel_mobile.core.ui.FadingColumn
import it.unical.geosentinel_mobile.core.ui.DetailHeroHeight
import it.unical.geosentinel_mobile.core.ui.glassMapOptions
import it.unical.geosentinel_mobile.core.ui.OverlayPage
import geosentinel_mobile.shared.generated.resources.booking_guests_count
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.booking_open
import geosentinel_mobile.shared.generated.resources.refuge_about_title
import geosentinel_mobile.shared.generated.resources.refuge_amenities_title
import geosentinel_mobile.shared.generated.resources.refuge_amenity_dogs_allowed
import geosentinel_mobile.shared.generated.resources.refuge_amenity_drinking_water
import geosentinel_mobile.shared.generated.resources.refuge_amenity_electricity
import geosentinel_mobile.shared.generated.resources.refuge_amenity_heating
import geosentinel_mobile.shared.generated.resources.refuge_amenity_kitchen
import geosentinel_mobile.shared.generated.resources.refuge_amenity_restaurant
import geosentinel_mobile.shared.generated.resources.refuge_amenity_sheets_provided
import geosentinel_mobile.shared.generated.resources.refuge_amenity_shower
import geosentinel_mobile.shared.generated.resources.refuge_beds
import geosentinel_mobile.shared.generated.resources.refuge_call
import geosentinel_mobile.shared.generated.resources.refuge_day_book
import geosentinel_mobile.shared.generated.resources.refuge_directions
import geosentinel_mobile.shared.generated.resources.refuge_few_beds
import geosentinel_mobile.shared.generated.resources.refuge_free_beds
import geosentinel_mobile.shared.generated.resources.refuge_full
import geosentinel_mobile.shared.generated.resources.refuge_manage_title
import geosentinel_mobile.shared.generated.resources.refuge_nights_title
import geosentinel_mobile.shared.generated.resources.refuge_photo_count
import geosentinel_mobile.shared.generated.resources.refuge_read_less
import geosentinel_mobile.shared.generated.resources.refuge_read_more
import geosentinel_mobile.shared.generated.resources.refuge_tonight
import geosentinel_mobile.shared.generated.resources.refuge_trails_title
import geosentinel_mobile.shared.generated.resources.staff_capacity_edit
import geosentinel_mobile.shared.generated.resources.staff_price_edit
import geosentinel_mobile.shared.generated.resources.staff_price_none
import geosentinel_mobile.shared.generated.resources.refuge_price_ask
import it.unical.geosentinel_mobile.core.ui.formatEuro
import geosentinel_mobile.shared.generated.resources.weekday_1
import geosentinel_mobile.shared.generated.resources.weekday_2
import geosentinel_mobile.shared.generated.resources.weekday_3
import geosentinel_mobile.shared.generated.resources.weekday_4
import geosentinel_mobile.shared.generated.resources.weekday_5
import geosentinel_mobile.shared.generated.resources.weekday_6
import geosentinel_mobile.shared.generated.resources.weekday_7
import it.unical.geosentinel_mobile.api.model.MediaResponse
import it.unical.geosentinel_mobile.api.model.RefugeResponse
import it.unical.geosentinel_mobile.core.location.toGeoPoint
import it.unical.geosentinel_mobile.core.location.toPosition
import it.unical.geosentinel_mobile.core.ui.CompactBar
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import it.unical.geosentinel_mobile.core.ui.ErrorState
import it.unical.geosentinel_mobile.core.ui.GroupCard
import it.unical.geosentinel_mobile.core.ui.GroupDivider
import it.unical.geosentinel_mobile.core.ui.GroupRow
import it.unical.geosentinel_mobile.core.ui.LoadingMore
import it.unical.geosentinel_mobile.core.ui.PageMaxWidth
import it.unical.geosentinel_mobile.core.ui.PrimaryPillButton
import it.unical.geosentinel_mobile.core.ui.SectionHeader
import it.unical.geosentinel_mobile.core.ui.TonalPillButton
import it.unical.geosentinel_mobile.core.ui.LocalDirections
import it.unical.geosentinel_mobile.core.ui.rememberDialer
import it.unical.geosentinel_mobile.core.ui.resolve
import it.unical.geosentinel_mobile.core.ui.skeleton
import it.unical.geosentinel_mobile.core.ui.theme.warningTextColor
import it.unical.geosentinel_mobile.media.data.MediaRepository
import it.unical.geosentinel_mobile.media.ui.PhotoViewer
import it.unical.geosentinel_mobile.media.ui.photoRequest
import it.unical.geosentinel_mobile.media.ui.rememberSignedUrl
import it.unical.geosentinel_mobile.refuge.data.NightAvailability
import it.unical.geosentinel_mobile.trail.ui.AttributionButton
import it.unical.geosentinel_mobile.trail.ui.Section
import it.unical.geosentinel_mobile.trail.ui.TrailRow
import it.unical.geosentinel_mobile.trail.ui.rememberMapStyle
import it.unical.geosentinel_mobile.trail.ui.rememberSavedMapType
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import androidx.compose.runtime.mutableIntStateOf
import geosentinel_mobile.shared.generated.resources.refuge_nights_tap
import geosentinel_mobile.shared.generated.resources.refuge_cell_beds
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.trail.data.ElevationRepository
import androidx.compose.runtime.produceState
import it.unical.geosentinel_mobile.trail.ui.isSourceCredit

/** Zoom della mappa in testata, che mostra il rifugio con paesi e strade attorno. */
private const val HeroZoom = 12.5

/**
 * Pagina del rifugio [refugeId]. In alto le foto (o la mappa, se non ce ne sono) da bordo a bordo con la quota; sotto, il
 * nome, la card per prenotare ([BookingCard], che apre [BookingSheet]), "Chiama" e "Indicazioni", poi descrizione, servizi,
 * sentieri vicini e, per chi gestisce il rifugio, la sezione di gestione.
 *
 * [canManage] decide se mostrare la modifica dei posti letto (al gestore di quel rifugio o a un amministratore): è
 * solo una scelta di interfaccia, perché agli altri il server risponde comunque 403.
 */
@Composable
fun RefugeDetailScreen(
    refugeId: String,
    onBack: () -> Unit,
    onOpenTrail: (String) -> Unit,
    onOpenBookings: () -> Unit,
    onPay: (bookingId: String) -> Unit,
    canManage: (RefugeResponse) -> Boolean = { false },
    onEditCapacity: (RefugeResponse) -> Unit = {},
    onEditPrice: (RefugeResponse) -> Unit = {},
) {
    val viewModel = koinViewModel<RefugeDetailViewModel> { parametersOf(refugeId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // A ogni ritorno sulla pagina (per esempio dal form dei posti letto) posti e disponibilità si rileggono.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    val loaded = (state.refuge as? Section.Loaded)?.value
    // Stato del foglio "Prenota": null se è chiuso, stringa vuota se è aperto senza un giorno, altrimenti la data
    // d'arrivo in formato ISO. È una stringa perché così si salva con rememberSaveable.
    var sheetArrival by rememberSaveable { mutableStateOf<String?>(null) }
    // Persone scelte nella barra in basso: il foglio "Prenota" si apre con questo numero.
    var guests by rememberSaveable { mutableIntStateOf(1) }

    val listState = rememberLazyListState()
    // Quando la testata (primo elemento della lista) è scorsa via, in alto compare una barra con il nome, come
    // nelle pagine di iOS.
    val collapsed by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    // Sopra la foto le icone di sistema sono bianche in entrambi i temi (in alto la foto è scurita, vedi Gallery).
    StatusBarOverDark(if (state.photos.isNotEmpty() && loaded != null && !collapsed) true else null)
    OverlayPage(
        Modifier.fillMaxSize(),
        overlay = {
            CompactBar(loaded?.name.orEmpty(), collapsed && loaded != null, onBack, actions = null)
        },
    ) {
        FadingColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(bottom = 24.dp + pageBottomInset()),
            modifier = Modifier.fillMaxSize(),
        ) {
            when (val refuge = state.refuge) {
                Section.Loading, Section.Hidden -> item(key = "skeleton") { DetailSkeleton() }
                is Section.Failed -> item(key = "error") {
                    Spacer(Modifier.height(DetailHeroHeight / 2))
                    ErrorState(refuge.message.resolve(), onRetry = viewModel::retry)
                }
                is Section.Loaded -> {
                    val value = refuge.value
                    item(key = "hero") { Hero(value, state.photos) }
                    item(key = "title") { Title(value) }
                    item(key = "booking") {
                        BookingCard(
                            value,
                            nights = state.nights,
                            guests = guests,
                            onGuests = { guests = it },
                            onRetry = viewModel::retry,
                            onPick = { date -> sheetArrival = date.toString() },
                            onBook = { sheetArrival = "" },
                        )
                    }
                    item(key = "contacts") { Contacts(value) }
                    // Le righe della descrizione che citano le fonti (OpenStreetMap, copyright) si tolgono: le
                    // attribuzioni stanno nella pagina dei crediti.
                    value.description?.lines()?.filterNot { isSourceCredit(it.trim()) }?.joinToString("\n")?.trim()?.takeIf { it.isNotBlank() }?.let { description ->
                        item(key = "about-title") { SectionHeader(stringResource(Res.string.refuge_about_title)) }
                        item(key = "about") { Description(description) }
                    }
                    val amenities = value.amenities.filter { it.label() != null }
                    if (amenities.isNotEmpty()) {
                        item(key = "amenities-title") { SectionHeader(stringResource(Res.string.refuge_amenities_title)) }
                        item(key = "amenities") { Amenities(amenities) }
                    }
                    if (state.nearbyTrails.isNotEmpty()) {
                        item(key = "trails-title") { SectionHeader(stringResource(Res.string.refuge_trails_title)) }
                        item(key = "trails") {
                            GroupCard(Modifier.widthIn(max = PageMaxWidth).padding(horizontal = 20.dp)) {
                                state.nearbyTrails.forEachIndexed { index, trail ->
                                    if (index > 0) GroupDivider()
                                    TrailRow(trail, inset = 16.dp, onClick = { onOpenTrail(trail.id) })
                                }
                            }
                        }
                    }
                    // La gestione sta in fondo, fuori dal percorso di lettura dell'escursionista.
                    if (canManage(value)) {
                        item(key = "manage-title") { SectionHeader(stringResource(Res.string.refuge_manage_title)) }
                        item(key = "manage") {
                            GroupCard(Modifier.widthIn(max = PageMaxWidth).padding(horizontal = 20.dp)) {
                                GroupRow(
                                    title = stringResource(Res.string.staff_capacity_edit),
                                    value = pluralStringResource(Res.plurals.refuge_beds, value.capacity, value.capacity),
                                    onClick = { onEditCapacity(value) },
                                )
                                GroupDivider()
                                GroupRow(
                                    title = stringResource(Res.string.staff_price_edit),
                                    value = value.pricePerNightCents?.let(::formatEuro) ?: stringResource(Res.string.staff_price_none),
                                    onClick = { onEditPrice(value) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (loaded != null) {
        sheetArrival?.let { arrival ->
            BookingHost(
                refuge = loaded,
                arrival = arrival,
                guests = guests,
                onClose = { sheetArrival = null },
                onBooked = {
                    sheetArrival = null
                    viewModel.refresh()
                },
                onOpenBookings = {
                    sheetArrival = null
                    onOpenBookings()
                },
                onPay = { bookingId ->
                    sheetArrival = null
                    onPay(bookingId)
                },
            )
        }
    }
}

/**
 * Ospita il foglio "Prenota". Il suo ViewModel è legato a questa pagina (alla sua voce nella pila di navigazione) e
 * non al foglio: così chiudere il foglio non annulla un invio in corso. A ogni nuova apertura il foglio riparte da
 * [arrival] (vuota: nessun giorno scelto) e da [guests] persone.
 */
@Composable
private fun BookingHost(refuge: RefugeResponse, arrival: String, guests: Int, onClose: () -> Unit, onBooked: () -> Unit, onOpenBookings: () -> Unit, onPay: (String) -> Unit) {
    val viewModel = koinViewModel<BookRefugeViewModel>(key = "book-${refuge.id}") { parametersOf(refuge.id, refuge.capacity) }
    // Il foglio compare solo dopo open(): il ViewModel vive quanto la pagina e prima mostrerebbe l'esito precedente, o
    // riporterebbe al pagamento di una prenotazione già chiusa.
    var ready by remember(arrival) { mutableStateOf(false) }
    LaunchedEffect(arrival) {
        viewModel.open(arrival.takeIf { it.isNotEmpty() }?.let(LocalDate::parse))
        viewModel.onGuestsChange(guests)
        ready = true
    }
    if (!ready) return
    BookingSheet(refuge.name, refuge.pricePerNightCents, refuge.onlinePayment, viewModel, onDismiss = onClose, onBooked = onBooked, onOpenBookings = onOpenBookings, onPay = onPay)
}

// Testata.

/**
 * Testata della pagina: la galleria delle foto, o la mappa se non ce ne sono, da bordo a bordo. In basso a sinistra, sopra
 * l'immagine, la quota. Se il rifugio non ce l'ha (succede per quelli importati) si ricava dai dati di elevazione.
 */
@Composable
private fun Hero(refuge: RefugeResponse, photos: List<MediaResponse>) {
    val elevation = koinInject<ElevationRepository>()
    val altitude by produceState(refuge.altitudeM, refuge.id) {
        if (value == null) value = elevation.metersAt(refuge.location.toGeoPoint())
    }
    Box(Modifier.fillMaxWidth().height(DetailHeroHeight)) {
        if (photos.isEmpty()) MapHero(refuge) else Gallery(photos)
        altitude?.let { meters ->
            Row(
                Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 12.dp).photoPill().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Mountain, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("${formatThousands(meters)} m", style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }
    }
}

/** Etichetta scura per i dati scritti sopra una foto: il bianco resta leggibile anche su un cielo chiaro. */
@Composable
internal fun Modifier.photoPill(): Modifier =
    heightIn(min = 32.dp).clip(MaterialTheme.shapes.extraSmall).background(Color(0xFF07100C).copy(alpha = 0.66f))

/**
 * Galleria delle foto del rifugio, una per pagina con lo scorrimento orizzontale. Con più foto mostra dei puntini
 * (fino a 5) o un contatore. Un tocco apre la foto a schermo intero. Gli URL firmati si chiedono per ogni foto e si
 * rinnovano se il download fallisce.
 */
@Composable
private fun Gallery(photos: List<MediaResponse>) {
    val colors = MaterialTheme.colorScheme
    val media = koinInject<MediaRepository>()
    val pager = rememberPagerState { photos.size }
    var opened by remember { mutableStateOf<MediaResponse?>(null) }
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            val photo = photos[page]
            val signed = rememberSignedUrl(media, photo.id)
            val scope = rememberCoroutineScope()
            val url = signed.url
            Box(
                Modifier.fillMaxSize().background(colors.surfaceContainerHigh).clickable(role = Role.Button) { opened = photo },
                contentAlignment = Alignment.Center,
            ) {
                if (url != null) {
                    AsyncImage(
                        model = photoRequest(url, photo.id),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        onError = { scope.launch { signed.onDownloadFailed() } },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (!signed.failed) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                }
            }
        }
        // Ombra in cima: ora e icone di sistema restano leggibili anche su un cielo chiaro.
        Spacer(Modifier.fillMaxWidth().height(88.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent))))
        if (photos.size > 1) {
            val pill = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
                .photoPill()
            if (photos.size <= 5) {
                Row(pill.padding(horizontal = 12.dp).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(photos.size) { index ->
                        val current = index == pager.currentPage
                        Box(Modifier.size(6.dp).background(Color.White.copy(alpha = if (current) 1f else 0.5f), CircleShape))
                    }
                }
            } else {
                Text(
                    stringResource(Res.string.refuge_photo_count, pager.currentPage + 1, photos.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = pill.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
    opened?.let { PhotoViewer(it, media, onClose = { opened = null }) }
}

/**
 * Testata senza foto: la mappa ferma sul rifugio con il suo segnaposto, senza interazioni. È nascosta allo screen
 * reader perché nome e posti sono scritti subito sotto.
 */
@Composable
private fun MapHero(refuge: RefugeResponse) {
    val mapType = rememberSavedMapType()
    val style = rememberMapStyle(mapType)
    val mapIsDark = mapType == MapType.SATELLITE || isDarkTheme()
    val mapState = rememberMapState(
        baseStyle = style,
        initialCameraPosition = CameraPosition(target = refuge.location.toGeoPoint().toPosition(), zoom = HeroZoom),
    ) {
        RefugeMarkers(listOf(refuge), onRefugeClick = {})
    }
    Box(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        MaplibreMap(
            state = mapState,
            interactions = MapInteractions.None,
            uiOptions = glassMapOptions,
            overlay = {
                // Attribuzione della mappa in basso a destra, lontana dalla quota: in alto coprirebbe il
                // pulsante Indietro, al centro il rifugio.
                AttributionButton(
                    mapState,
                    Modifier.align(Alignment.BottomEnd).padding(bottom = 4.dp, end = 8.dp),
                    alignEnd = true,
                    startExpanded = false,
                )
            },
        )
    }
}

/** Nome del rifugio in grande e, sotto, posti letto e stagione. */
@Composable
private fun Title(refuge: RefugeResponse) {
    Column(Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp).padding(top = 20.dp)) {
        Text(refuge.name, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        MetaLine(
            listOf(pluralStringResource(Res.plurals.refuge_beds, refuge.capacity, refuge.capacity), refuge.season),
            Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * La card della prenotazione, subito sotto il nome: prezzo a persona, posti liberi delle prossime notti (toccarne una apre
 * "Prenota" da quel giorno), numero di persone e "Prenota".
 */
@Composable
private fun BookingCard(
    refuge: RefugeResponse,
    nights: Section<List<NightAvailability>>,
    guests: Int,
    onGuests: (Int) -> Unit,
    onRetry: () -> Unit,
    onPick: (LocalDate) -> Unit,
    onBook: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    GroupCard(Modifier.widthIn(max = PageMaxWidth).padding(horizontal = 20.dp).padding(top = 20.dp)) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(Res.string.refuge_nights_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                val cents = refuge.pricePerNightCents
                if (cents != null) {
                    PriceLabel(cents, stringResource(Res.string.refuge_per_night_short), Modifier.padding(top = 4.dp))
                } else {
                    Text(stringResource(Res.string.refuge_price_ask), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }
                Text(stringResource(Res.string.refuge_nights_tap), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
            }
            Fading(nights, key = { it::class }) { shown ->
                when (shown) {
                    Section.Loading, Section.Hidden -> LoadingMore()
                    is Section.Failed -> ErrorState(shown.message.resolve(), onRetry = onRetry, compact = true)
                    is Section.Loaded -> NightStrip(shown.value, onPick)
                }
            }
            Box(Modifier.padding(horizontal = 16.dp).padding(top = 16.dp)) {
                BookBar(guests = guests, maxGuests = minOf(refuge.capacity, MaxGuestsPerBooking), onGuests = onGuests, onBook = onBook)
            }
        }
    }
}

/** Separa le migliaia con uno spazio, come sulle carte topografiche (per esempio 1 760). */
internal fun formatThousands(value: Int): String =
    value.toString().reversed().chunked(3).joinToString(" ").reversed()

/**
 * Pulsanti "Chiama" (solo se il rifugio ha un numero) e "Indicazioni", affiancati. Le indicazioni
 * usano il percorso calcolato dall'app ([LocalDirections]). Senza numero, "Indicazioni" prende tutta la larghezza.
 */
@Composable
private fun Contacts(refuge: RefugeResponse) {
    val dial = rememberDialer()
    val directions = LocalDirections.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp).padding(top = 16.dp),
    ) {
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
}

// Disponibilità.

/** Striscia orizzontale delle prossime notti: toccare un giorno con posti apre "Prenota" con quell'arrivo già scelto. */
@Composable
private fun NightStrip(nights: List<NightAvailability>, onPick: (LocalDate) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        itemsIndexed(nights, key = { _, night -> night.date.toString() }) { index, night ->
            NightCell(night, tonight = index == 0, onClick = { onPick(night.date) })
        }
    }
}

/**
 * Cella di una notte: giorno della settimana, numero del giorno e posti liberi. Stanotte ha un fondo pieno nel
 * colore terziario. Con pochi posti il numero è in ambra con la parola "ultimi"; una notte piena è spenta e non si
 * può toccare, ma non diventa mai rossa, perché il rosso è riservato all'emergenza.
 */
@Composable
private fun NightCell(night: NightAvailability, tonight: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container = if (tonight) colors.tertiary else colors.surfaceContainerHighest
    val content = if (tonight) colors.onTertiary else colors.onSurface
    val few = !night.isFull && night.freeBeds <= FEW_BEDS
    val dayLabel = if (tonight) stringResource(Res.string.refuge_tonight) else night.date.longLabel()
    val bedsLabel = if (night.isFull) {
        stringResource(Res.string.refuge_full)
    } else {
        pluralStringResource(Res.plurals.refuge_free_beds, night.freeBeds, night.freeBeds)
    }
    val action = stringResource(Res.string.refuge_day_book)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = 64.dp)
            .clip(MaterialTheme.shapes.small)
            .background(container)
            .clickable(enabled = !night.isFull, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = if (night.isFull) "$dayLabel, $bedsLabel" else "$dayLabel, $bedsLabel, $action"
                role = Role.Button
                if (night.isFull) disabled()
            }
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(
            stringResource(if (tonight) Res.string.refuge_tonight else night.date.weekday()),
            style = MaterialTheme.typography.labelSmall,
            color = if (tonight) content else colors.onSurfaceVariant,
        )
        Text(
            night.date.day.toString(),
            style = MaterialTheme.typography.headlineSmall,
            color = if (night.isFull) colors.onSurfaceVariant else content,
        )
        Spacer(Modifier.height(4.dp))
        when {
            night.isFull -> Text("—", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            few -> Text(
                "${night.freeBeds} ${stringResource(Res.string.refuge_few_beds)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (tonight) content else warningTextColor(),
            )
            else -> Text(
                pluralStringResource(Res.plurals.refuge_cell_beds, night.freeBeds, night.freeBeds),
                style = MaterialTheme.typography.labelMedium,
                color = if (tonight) content else colors.onSurfaceVariant,
            )
        }
    }
}

/** Il contatore delle persone e, accanto, "Prenota", che apre il foglio con quel numero di persone già scelto. */
@Composable
private fun BookBar(guests: Int, maxGuests: Int, onGuests: (Int) -> Unit, onBook: () -> Unit) {
    val guestsLabel = pluralStringResource(Res.plurals.booking_guests_count, guests, guests)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Stepper(guests, canDecrease = guests > 1, canIncrease = guests < maxGuests, spoken = guestsLabel, onChange = onGuests)
        Spacer(Modifier.width(12.dp))
        PrimaryPillButton(stringResource(Res.string.booking_open), onClick = onBook, modifier = Modifier.weight(1f))
    }
}

/** Persone al massimo per prenotazione, secondo il contratto della richiesta. */
private const val MaxGuestsPerBooking = 20

// Descrizione e servizi.

/** Descrizione limitata a quattro righe; se il testo è più lungo compare "Leggi tutto", che lo apre sul posto. */
@Composable
private fun Description(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var overflows by remember { mutableStateOf(false) }
    Column(Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
        )
        if (overflows || expanded) {
            TextButton(
                onClick = { expanded = !expanded },
                contentPadding = PaddingValues(horizontal = 0.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(if (expanded) Res.string.refuge_read_less else Res.string.refuge_read_more), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Servizi del rifugio, ognuno in un chip con la sua icona. */
@Composable
private fun Amenities(amenities: Collection<RefugeResponse.Amenities>) {
    FlowRow(
        Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        amenities.forEach { amenity -> amenity.label()?.let { (label, icon) -> InfoChip(stringResource(label), icon = icon) } }
    }
}

/** Etichetta e icona di un servizio. Un valore che l'app non conosce ancora restituisce null e non si mostra. */
private fun RefugeResponse.Amenities.label(): Pair<StringResource, ImageVector>? = when (this) {
    RefugeResponse.Amenities.DRINKING_WATER -> Res.string.refuge_amenity_drinking_water to AppIcons.Droplet
    RefugeResponse.Amenities.RESTAURANT -> Res.string.refuge_amenity_restaurant to AppIcons.Utensils
    RefugeResponse.Amenities.KITCHEN -> Res.string.refuge_amenity_kitchen to AppIcons.Pot
    RefugeResponse.Amenities.HEATING -> Res.string.refuge_amenity_heating to AppIcons.Flame
    RefugeResponse.Amenities.SHOWER -> Res.string.refuge_amenity_shower to AppIcons.Shower
    RefugeResponse.Amenities.ELECTRICITY -> Res.string.refuge_amenity_electricity to AppIcons.Plug
    RefugeResponse.Amenities.DOGS_ALLOWED -> Res.string.refuge_amenity_dogs_allowed to AppIcons.PawPrint
    RefugeResponse.Amenities.SHEETS_PROVIDED -> Res.string.refuge_amenity_sheets_provided to AppIcons.Bed
    RefugeResponse.Amenities.unknown_default_open_api -> null
}

/** Sagoma della pagina mostrata durante il caricamento: testata, titolo, una riga, due pulsanti e la striscia dei giorni. */
@Composable
private fun DetailSkeleton() {
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(DetailHeroHeight).skeleton(RectangleShape))
        Column(Modifier.padding(20.dp)) {
            Box(Modifier.fillMaxWidth(0.65f).height(28.dp).skeleton())
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth(0.45f).height(16.dp).skeleton())
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).height(48.dp).skeleton(CircleShape))
                Box(Modifier.weight(1f).height(48.dp).skeleton(CircleShape))
            }
            Spacer(Modifier.height(32.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(5) { Box(Modifier.size(64.dp, 88.dp).skeleton(MaterialTheme.shapes.small)) }
            }
        }
    }
}

/** Giorno della settimana abbreviato seguito da giorno e mese in numeri, usato nel riepilogo e nelle prenotazioni. */
@Composable
internal fun LocalDate.shortLabel(): String = "${stringResource(weekday())} $day/${month.number}"

/** Nome abbreviato del giorno della settimana, dalle risorse di testo. */
internal fun LocalDate.weekday(): StringResource = when (dayOfWeek.isoDayNumber) {
    1 -> Res.string.weekday_1
    2 -> Res.string.weekday_2
    3 -> Res.string.weekday_3
    4 -> Res.string.weekday_4
    5 -> Res.string.weekday_5
    6 -> Res.string.weekday_6
    else -> Res.string.weekday_7
}
