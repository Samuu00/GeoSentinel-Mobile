// Pagina di un impianto sciistico: stato indicativo con il motivo, prossimi giorni e prenotazione dello skipass, dati, mappa
// e, per chi lo gestisce, impostazioni e apertura manuale.
package it.unical.geosentinel_mobile.ski.ui

import it.unical.geosentinel_mobile.core.ui.hairline
import it.unical.geosentinel_mobile.trail.data.MapType
import it.unical.geosentinel_mobile.core.ui.theme.isDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import it.unical.geosentinel_mobile.refuge.ui.PriceLabel
import it.unical.geosentinel_mobile.core.ui.SkyBarState
import it.unical.geosentinel_mobile.core.ui.SkyTopBar
import it.unical.geosentinel_mobile.core.ui.PageHeader
import it.unical.geosentinel_mobile.core.ui.headerScroll
import it.unical.geosentinel_mobile.core.ui.pageBottomInset
import it.unical.geosentinel_mobile.core.ui.ridgeOverlap
import it.unical.geosentinel_mobile.core.ui.Fading
import it.unical.geosentinel_mobile.core.ui.FadingColumn
import it.unical.geosentinel_mobile.core.ui.DetailHeroHeight
import it.unical.geosentinel_mobile.core.ui.glassMapOptions
import it.unical.geosentinel_mobile.core.ui.OverlayPage
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.refuge_directions
import geosentinel_mobile.shared.generated.resources.ski_altitude
import geosentinel_mobile.shared.generated.resources.ski_altitude_range
import geosentinel_mobile.shared.generated.resources.ski_book
import geosentinel_mobile.shared.generated.resources.ski_book_login
import geosentinel_mobile.shared.generated.resources.ski_day_closed
import geosentinel_mobile.shared.generated.resources.ski_day_full
import geosentinel_mobile.shared.generated.resources.ski_days_tap
import geosentinel_mobile.shared.generated.resources.ski_days_title
import geosentinel_mobile.shared.generated.resources.ski_disclaimer
import geosentinel_mobile.shared.generated.resources.ski_free_passes
import geosentinel_mobile.shared.generated.resources.ski_manage_override
import geosentinel_mobile.shared.generated.resources.ski_manage_settings
import geosentinel_mobile.shared.generated.resources.ski_manage_title
import geosentinel_mobile.shared.generated.resources.ski_not_on_sale
import geosentinel_mobile.shared.generated.resources.ski_season
import geosentinel_mobile.shared.generated.resources.ski_season_range
import geosentinel_mobile.shared.generated.resources.ski_stat_lifts
import geosentinel_mobile.shared.generated.resources.ski_stat_pistes
import geosentinel_mobile.shared.generated.resources.ski_stat_price
import geosentinel_mobile.shared.generated.resources.ski_status_closed
import geosentinel_mobile.shared.generated.resources.ski_status_open
import geosentinel_mobile.shared.generated.resources.ski_status_unknown
import it.unical.geosentinel_mobile.api.model.SkiResortResponse
import it.unical.geosentinel_mobile.core.location.toGeoPoint
import it.unical.geosentinel_mobile.core.location.toPosition
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.core.ui.ErrorState
import it.unical.geosentinel_mobile.core.ui.GroupCard
import it.unical.geosentinel_mobile.core.ui.GroupDivider
import it.unical.geosentinel_mobile.core.ui.GroupRow
import it.unical.geosentinel_mobile.core.ui.LoadingMore
import it.unical.geosentinel_mobile.core.ui.LocalDirections
import it.unical.geosentinel_mobile.core.ui.PageMaxWidth
import it.unical.geosentinel_mobile.core.ui.PrimaryPillButton
import it.unical.geosentinel_mobile.core.ui.SectionHeader
import it.unical.geosentinel_mobile.core.ui.SkeletonRows
import it.unical.geosentinel_mobile.core.ui.TonalPillButton
import it.unical.geosentinel_mobile.core.ui.resolve
import it.unical.geosentinel_mobile.core.ui.theme.warningTextColor
import it.unical.geosentinel_mobile.refuge.ui.longLabel
import it.unical.geosentinel_mobile.refuge.ui.monthName
import it.unical.geosentinel_mobile.refuge.ui.shortLabel
import it.unical.geosentinel_mobile.refuge.ui.weekday
import it.unical.geosentinel_mobile.ski.data.SkiDay
import it.unical.geosentinel_mobile.trail.ui.AttributionButton
import it.unical.geosentinel_mobile.trail.ui.Section
import it.unical.geosentinel_mobile.trail.ui.rememberMapStyle
import it.unical.geosentinel_mobile.trail.ui.rememberSavedMapType
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState

private const val AreaZoom = 12.8

/** Giorno dell'anno "12-01" scritto come "1 dicembre"; null se il formato è un altro. */
@Composable
internal fun monthDayLabel(value: String?): String? {
    val date = value?.let(::monthDayOf) ?: return null
    return "${date.day} ${stringResource(date.monthName())}"
}

/** Giorno dell'anno "MM-DD" come data di un anno bisestile; null se non è valido. */
internal fun monthDayOf(value: String): LocalDate? = runCatching { LocalDate.parse("2028-$value") }.getOrNull()

/**
 * Pagina dell'impianto [resortId], visibile anche all'ospite; per prenotare serve l'accesso ([onLogin]). [canManage]
 * decide solo cosa mostrare: agli altri il server risponde 403.
 */
@Composable
fun SkiResortScreen(
    resortId: String,
    loggedIn: Boolean,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onOpenPasses: () -> Unit,
    onPay: (passId: String) -> Unit,
    canManage: (SkiResortResponse) -> Boolean,
    onSettings: (String) -> Unit,
    onOverride: (String) -> Unit,
) {
    val viewModel = koinViewModel<SkiResortViewModel>(key = "ski-$resortId") { parametersOf(resortId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // A ogni ritorno sulla pagina (per esempio dalla gestione) stato e giorni si rileggono.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    // Foglio chiuso: null. Aperto: stringa vuota o il giorno toccato in formato ISO (così si salva).
    var sheetDay by rememberSaveable { mutableStateOf<String?>(null) }
    val resort = state.resort
    val error = state.error
    val listState = rememberLazyListState()
    val skyState = remember { SkyBarState() }

    OverlayPage(
        Modifier.fillMaxSize(),
        overlay = {
            SkyTopBar(resort?.name.orEmpty(), skyState, listState::headerScroll, onBack)
        },
    ) {
        FadingColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(bottom = 24.dp + pageBottomInset()),
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                error != null -> item(key = "error") {
                    Spacer(Modifier.height(DetailHeroHeight / 2))
                    ErrorState(error.resolve(), onRetry = viewModel::refresh)
                }
                resort == null -> item(key = "loading") {
                    Spacer(Modifier.height(DetailHeroHeight / 2))
                    SkeletonRows(count = 3)
                }
                else -> {
                    item(key = "header") {
                        PageHeader(title = resort.name, hasBack = true, overlap = true, outdoor = true, skyState = skyState)
                    }
                    item(key = "status") { StatusCard(resort, state.status) }
                    item(key = "passes") {
                        PassCard(
                            resort,
                            days = state.days,
                            canBook = state.canBook,
                            loggedIn = loggedIn,
                            onRetry = viewModel::refresh,
                            onPick = { date -> if (loggedIn) sheetDay = date?.toString().orEmpty() else onLogin() },
                        )
                    }
                    item(key = "facts") { Facts(resort) }
                    item(key = "where") { Where(resort) }
                    if (canManage(resort)) {
                        item(key = "manage-title") { SectionHeader(stringResource(Res.string.ski_manage_title)) }
                        item(key = "manage") {
                            GroupCard(Modifier.widthIn(max = PageMaxWidth).padding(horizontal = 20.dp)) {
                                GroupRow(stringResource(Res.string.ski_manage_override), onClick = { onOverride(resort.id) })
                                GroupDivider()
                                GroupRow(stringResource(Res.string.ski_manage_settings), onClick = { onSettings(resort.id) })
                            }
                        }
                    }
                }
            }
        }
    }

    val day = sheetDay
    if (resort != null && day != null && loggedIn) {
        val booking = koinViewModel<BookSkiPassViewModel>(key = "ski-book-$resortId") { parametersOf(resort.id, resort.name) }
        // Il foglio compare solo dopo open(): il ViewModel vive quanto la pagina e prima mostrerebbe l'esito precedente.
        var ready by remember(day) { mutableStateOf(false) }
        LaunchedEffect(day) {
            booking.open(day.takeIf { it.isNotEmpty() }?.let(LocalDate::parse))
            ready = true
        }
        if (ready) {
            SkiPassSheet(
                resort,
                booking,
                onDismiss = { sheetDay = null },
                onBooked = {
                    sheetDay = null
                    viewModel.refresh()
                },
                onOpenPasses = {
                    sheetDay = null
                    onOpenPasses()
                },
                onPay = { id ->
                    sheetDay = null
                    onPay(id)
                },
            )
        }
    }
}

/**
 * La card appoggiata alle creste: stato con il motivo, impianti e piste, e l'avviso che è indicativo. Il rosso resta
 * all'emergenza: "Chiuso" è in ambra.
 */
@Composable
private fun StatusCard(resort: SkiResortResponse, status: ResortStatus) {
    val colors = MaterialTheme.colorScheme
    val (label, color) = when (status.status) {
        ShownStatus.OPEN -> Res.string.ski_status_open to colors.primary
        ShownStatus.CLOSED -> Res.string.ski_status_closed to warningTextColor()
        ShownStatus.UNKNOWN -> Res.string.ski_status_unknown to colors.onSurfaceVariant
    }
    GroupCard(Modifier.ridgeOverlap().widthIn(max = PageMaxWidth).padding(horizontal = 20.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) { }) {
                Box(Modifier.size(10.dp).background(color, CircleShape))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(label), style = MaterialTheme.typography.titleLarge)
            }
            status.reason?.let { reason ->
                val until = status.until
                Text(
                    if (until != null) stringResource(reason, until.shortLabel()) else stringResource(reason),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Text(
                stringResource(Res.string.ski_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** La card dello skipass: prezzo al giorno, giorni in vendita (toccarne uno apre la prenotazione) e il pulsante. */
@Composable
private fun PassCard(
    resort: SkiResortResponse,
    days: Section<List<SkiDay>>,
    canBook: Boolean,
    loggedIn: Boolean,
    onRetry: () -> Unit,
    onPick: (LocalDate?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val onSale = resort.dailyCapacity != null
    GroupCard(Modifier.widthIn(max = PageMaxWidth).padding(horizontal = 20.dp).padding(top = 16.dp)) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(Res.string.ski_days_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                resort.pricePerDayCents?.let { PriceLabel(it, stringResource(Res.string.ski_stat_price).lowercase(), Modifier.padding(top = 4.dp)) }
                Text(
                    stringResource(if (onSale) Res.string.ski_days_tap else Res.string.ski_not_on_sale),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                )
            }
            Fading(days, key = { it::class }) { shown ->
                when (shown) {
                    Section.Loading, Section.Hidden -> LoadingMore()
                    is Section.Failed -> ErrorState(shown.message.resolve(), onRetry = onRetry, compact = true)
                    is Section.Loaded -> DayStrip(shown.value, onSale = onSale, onPick = onPick)
                }
            }
            if (canBook) {
                PrimaryPillButton(
                    stringResource(if (loggedIn) Res.string.ski_book else Res.string.ski_book_login),
                    onClick = { onPick(null) },
                    modifier = Modifier.padding(horizontal = 16.dp).padding(top = 16.dp),
                )
            }
        }
    }
}

/** Dove si trova: la mappa ferma con l'area dell'impianto, nascosta allo screen reader, e "Indicazioni". */
@Composable
private fun Where(resort: SkiResortResponse) {
    val directions = LocalDirections.current
    val mapType = rememberSavedMapType()
    val style = rememberMapStyle(mapType)
    val mapIsDark = mapType == MapType.SATELLITE || isDarkTheme()
    val mapState = rememberMapState(
        baseStyle = style,
        initialCameraPosition = CameraPosition(target = resort.location.toGeoPoint().toPosition(), zoom = AreaZoom),
    ) {
        val resorts = remember(resort) { listOf(resort) }
        SkiResortAreas(resorts)
        SkiResortMarkers(resorts, mapIsDark, onResortClick = {})
    }
    Column(Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp).padding(top = 16.dp)) {
        val shape = MaterialTheme.shapes.medium
        Box(Modifier.fillMaxWidth().height(200.dp).clip(shape).border(hairline(), shape).clearAndSetSemantics { }) {
            MaplibreMap(
                state = mapState,
                interactions = MapInteractions.None,
                uiOptions = glassMapOptions,
                overlay = { AttributionButton(mapState, Modifier.align(Alignment.BottomEnd).padding(4.dp), alignEnd = true, startExpanded = false) },
            )
        }
        TonalPillButton(
            stringResource(Res.string.refuge_directions),
            onClick = { directions(resort.name, resort.location.lat, resort.location.lon) },
            icon = AppIcons.Navigation,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
    }
}

/** Impianti, piste, stagione e quote, se si conoscono. */
@Composable
private fun Facts(resort: SkiResortResponse) {
    val start = monthDayLabel(resort.seasonStart)
    val end = monthDayLabel(resort.seasonEnd)
    val min = resort.altitudeMinM
    val max = resort.altitudeMaxM
    val facts = listOfNotNull(
        resort.liftsCount?.let { stringResource(Res.string.ski_stat_lifts) to it.toString() },
        resort.pistesCount?.let { stringResource(Res.string.ski_stat_pistes) to it.toString() },
        if (start != null && end != null) stringResource(Res.string.ski_season) to stringResource(Res.string.ski_season_range, start, end) else null,
        if (min != null && max != null) stringResource(Res.string.ski_altitude) to stringResource(Res.string.ski_altitude_range, min, max) else null,
    )
    if (facts.isEmpty()) return
    GroupCard(Modifier.widthIn(max = PageMaxWidth).padding(horizontal = 20.dp).padding(top = 16.dp)) {
        facts.forEachIndexed { index, (label, value) ->
            if (index > 0) GroupDivider()
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp).semantics(mergeDescendants = true) { }) {
                Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Prossimi giorni: un giorno aperto con posti apre la prenotazione; gli altri sono spenti. */
@Composable
private fun DayStrip(days: List<SkiDay>, onSale: Boolean, onPick: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(days, key = { it.date.toString() }) { day ->
            val enabled = onSale && day.fits(1)
            val label = when {
                !day.open -> stringResource(Res.string.ski_day_closed)
                !onSale -> "—"
                day.availablePasses <= 0 -> stringResource(Res.string.ski_day_full)
                else -> day.availablePasses.toString()
            }
            val spoken = day.date.longLabel() + ", " +
                if (enabled) pluralStringResource(Res.plurals.ski_free_passes, day.availablePasses, day.availablePasses) else label
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(min = 64.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(colors.surfaceContainerHighest)
                    .clickable(enabled = enabled) { onPick(day.date) }
                    .clearAndSetSemantics {
                        contentDescription = spoken
                        role = Role.Button
                        if (!enabled) disabled()
                    }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            ) {
                Text(stringResource(day.date.weekday()), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                Text(
                    day.date.day.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}
