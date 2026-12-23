// Pagina di un impianto sciistico: mappa, stato indicativo con il motivo, dati, prossimi giorni, prenotazione dello
// skipass e, per chi lo gestisce, impostazioni e apertura manuale.
package it.unical.geosentinel_mobile.ski.ui

import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import it.unical.geosentinel_mobile.core.ui.Fading
import it.unical.geosentinel_mobile.core.ui.FadingColumn
import it.unical.geosentinel_mobile.core.ui.DetailHeroHeight
import it.unical.geosentinel_mobile.core.ui.glassMapOptions
import it.unical.geosentinel_mobile.core.ui.GlassHost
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import it.unical.geosentinel_mobile.core.ui.CompactBar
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
import it.unical.geosentinel_mobile.core.ui.Stat
import it.unical.geosentinel_mobile.core.ui.StatStrip
import it.unical.geosentinel_mobile.core.ui.StatusChip
import it.unical.geosentinel_mobile.core.ui.StickyActionBar
import it.unical.geosentinel_mobile.core.ui.TonalPillButton
import it.unical.geosentinel_mobile.core.ui.formatEuro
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

private val PanelLip = 28.dp
private const val HeroZoom = 12.8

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
    val collapsed by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }

    GlassHost(
        Modifier.fillMaxSize(),
        overlay = {
            CompactBar(resort?.name.orEmpty(), collapsed && resort != null, onBack, actions = null)
            AnimatedVisibility(resort != null && error == null && state.canBook, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
                StickyActionBar {
                    PrimaryPillButton(
                        stringResource(if (loggedIn) Res.string.ski_book else Res.string.ski_book_login),
                        onClick = { if (loggedIn) sheetDay = "" else onLogin() },
                    )
                }
            }
        },
    ) {
        FadingColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(bottom = if (state.canBook) 112.dp else 24.dp),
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
                    item(key = "hero") { Hero(resort) }
                    item(key = "title") { Title(resort, state.status) }
                    item(key = "facts") { Facts(resort) }
                    item(key = "days-title") {
                        Column(Modifier.widthIn(max = PageMaxWidth).fillMaxWidth()) {
                            SectionHeader(stringResource(Res.string.ski_days_title), Modifier.padding(bottom = 0.dp))
                            Text(
                                stringResource(if (resort.dailyCapacity == null) Res.string.ski_not_on_sale else Res.string.ski_days_tap),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                            )
                        }
                    }
                    item(key = "days") {
                        Fading(state.days, key = { it::class }) { days ->
                            when (days) {
                                Section.Loading, Section.Hidden -> LoadingMore()
                                is Section.Failed -> ErrorState(days.message.resolve(), onRetry = viewModel::refresh, compact = true)
                                is Section.Loaded -> DayStrip(days.value, onSale = resort.dailyCapacity != null) { date ->
                                    if (loggedIn) sheetDay = date.toString() else onLogin()
                                }
                            }
                        }
                    }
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

/** Testata: la mappa ferma con l'area dell'impianto. È nascosta allo screen reader, il nome è scritto sotto. */
@Composable
private fun Hero(resort: SkiResortResponse) {
    val background = MaterialTheme.colorScheme.background
    val style = rememberMapStyle(rememberSavedMapType())
    val mapState = rememberMapState(
        baseStyle = style,
        initialCameraPosition = CameraPosition(target = resort.location.toGeoPoint().toPosition(), zoom = HeroZoom),
    ) {
        val resorts = remember(resort) { listOf(resort) }
        SkiResortAreas(resorts)
        SkiResortMarkers(resorts, label = Color.Transparent, halo = Color.Transparent, onResortClick = {})
    }
    Box(Modifier.fillMaxWidth().height(DetailHeroHeight).clearAndSetSemantics { }) {
        MaplibreMap(
            state = mapState,
            interactions = MapInteractions.None,
            uiOptions = glassMapOptions,
            overlay = {
                AttributionButton(
                    mapState,
                    Modifier.align(Alignment.BottomEnd).padding(bottom = PanelLip + 4.dp, end = 8.dp),
                    alignEnd = true,
                    startExpanded = false,
                )
            },
        )
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(PanelLip)
                .background(background, RoundedCornerShape(topStart = PanelLip, topEnd = PanelLip)),
        )
    }
}

/** Nome, stato con il motivo, avviso e dati principali. Il rosso resta all'emergenza: "Chiuso" è in ambra. */
@Composable
private fun Title(resort: SkiResortResponse, status: ResortStatus) {
    val colors = MaterialTheme.colorScheme
    val directions = LocalDirections.current
    Column(Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp)) {
        Text(resort.name, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(12.dp))
        val (label, color, icon) = when (status.status) {
            ShownStatus.OPEN -> Triple(Res.string.ski_status_open, colors.primary, AppIcons.CheckCircle)
            ShownStatus.CLOSED -> Triple(Res.string.ski_status_closed, warningTextColor(), AppIcons.Lock)
            ShownStatus.UNKNOWN -> Triple(Res.string.ski_status_unknown, colors.onSurfaceVariant, AppIcons.Info)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip(stringResource(label), color, icon = icon)
            status.reason?.let { reason ->
                Spacer(Modifier.width(12.dp))
                val until = status.until
                Text(
                    if (until != null) stringResource(reason, until.shortLabel()) else stringResource(reason),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Text(
            stringResource(Res.string.ski_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        StatStrip(
            listOfNotNull(
                resort.liftsCount?.let { Stat(stringResource(Res.string.ski_stat_lifts), it.toString()) },
                resort.pistesCount?.let { Stat(stringResource(Res.string.ski_stat_pistes), it.toString()) },
                resort.pricePerDayCents?.let { Stat(stringResource(Res.string.ski_stat_price), formatEuro(it)) },
            ),
            modifier = Modifier.padding(top = 16.dp),
        )
        TonalPillButton(
            stringResource(Res.string.refuge_directions),
            onClick = { directions(resort.name, resort.location.lat, resort.location.lon) },
            icon = AppIcons.Navigation,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )
    }
}

/** Stagione e quote, se si conoscono. */
@Composable
private fun Facts(resort: SkiResortResponse) {
    val start = monthDayLabel(resort.seasonStart)
    val end = monthDayLabel(resort.seasonEnd)
    val min = resort.altitudeMinM
    val max = resort.altitudeMaxM
    val facts = listOfNotNull(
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
        contentPadding = PaddingValues(horizontal = 20.dp),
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
                    .background(colors.surfaceContainerLowest)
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
