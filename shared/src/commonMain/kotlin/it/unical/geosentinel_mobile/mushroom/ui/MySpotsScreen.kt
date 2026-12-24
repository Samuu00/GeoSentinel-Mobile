// Schermata "I miei posti", aperta dal Profilo: griglia di riquadri come un profilo fotografico. Ogni riquadro ha la
// prima foto del posto di sfondo e sopra il segnaposto con il nome; il tocco apre la pagina del posto (diario o feed).
package it.unical.geosentinel_mobile.mushroom.ui

import geosentinel_mobile.shared.generated.resources.mushroom_my_spots_empty_title
import it.unical.geosentinel_mobile.core.ui.EmptyState
import androidx.compose.runtime.remember
import it.unical.geosentinel_mobile.core.ui.SkyBarState
import it.unical.geosentinel_mobile.core.ui.SkyTopBar
import it.unical.geosentinel_mobile.core.ui.OverlayPage
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.mushroom_badge_hidden
import geosentinel_mobile.shared.generated.resources.mushroom_badge_private
import geosentinel_mobile.shared.generated.resources.mushroom_badge_public
import geosentinel_mobile.shared.generated.resources.mushroom_my_spots_empty
import geosentinel_mobile.shared.generated.resources.mushroom_my_spots_intro
import geosentinel_mobile.shared.generated.resources.mushroom_my_spots_title
import geosentinel_mobile.shared.generated.resources.mushroom_species_unknown
import geosentinel_mobile.shared.generated.resources.mushroom_spot_tile
import geosentinel_mobile.shared.generated.resources.trail_retry
import it.unical.geosentinel_mobile.api.model.SpeciesResponse
import it.unical.geosentinel_mobile.api.model.SpotResponse
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.core.ui.PageHeader
import it.unical.geosentinel_mobile.core.ui.PageMaxWidth
import it.unical.geosentinel_mobile.core.ui.PrimaryPillButton
import it.unical.geosentinel_mobile.core.ui.UiMessage
import it.unical.geosentinel_mobile.core.ui.resolve
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Colonne della griglia, come un profilo fotografico. */
private const val GridColumns = 3

/** Quante righe prima della fine si chiede la pagina successiva. */
private const val PrefetchRows = 3

/** "I miei posti": griglia dal più recente; il tocco su un riquadro apre la pagina del posto. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MySpotsScreen(onBack: () -> Unit, onOpenSpot: (String) -> Unit) {
    val viewModel = koinViewModel<MySpotsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val species by viewModel.species.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()

    // Tornando dalla pagina di un posto la copertina, la visibilità o il posto stesso possono essere cambiati.
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshIfLoaded()
        onPauseOrDispose { }
    }
    LaunchedEffect(gridState) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && last >= info.totalItemsCount - PrefetchRows * GridColumns
        }.distinctUntilChanged().filter { it }.collect { viewModel.loadMore() }
    }

    val skyState = remember { SkyBarState() }
    OverlayPage(Modifier.fillMaxSize(), overlay = { SkyTopBar(stringResource(Res.string.mushroom_my_spots_title), skyState, { if (gridState.firstVisibleItemIndex > 0) Int.MAX_VALUE else gridState.firstVisibleItemScrollOffset }, onBack) }) {
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(GridColumns),
                state = gridState,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(bottom = 24.dp + WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()),
                modifier = Modifier.fillMaxSize(),
            ) {
                fullWidth("header") {
                    PageHeader(title = stringResource(Res.string.mushroom_my_spots_title), intro = stringResource(Res.string.mushroom_my_spots_intro), hasBack = true, skyState = skyState)
                }
                when {
                    state.items.isEmpty() && state.loading -> fullWidth("loading") { Progress() }
                    state.items.isEmpty() && state.error != null -> fullWidth("error") { ErrorWithRetry(state.error!!, viewModel::retry) }
                    state.items.isEmpty() -> fullWidth("empty") { EmptyState(stringResource(Res.string.mushroom_my_spots_empty_title), stringResource(Res.string.mushroom_my_spots_empty)) }
                    else -> {
                        items(state.items, key = { it.id }) { spot ->
                            SpotTile(spot, spot.speciesCode?.let(species::get), onOpen = { onOpenSpot(spot.id) })
                        }
                        when {
                            state.loadingMore -> fullWidth("more") { Progress(small = true) }
                            state.error != null -> fullWidth("more-error") { ErrorWithRetry(state.error!!, viewModel::retry) }
                        }
                    }
                }
            }
        }
    }
}

/** Elemento della griglia largo quanto tutte le colonne (testata, messaggi, indicatori). */
private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

/**
 * Riquadro quadrato di un posto: la copertina (foto di sfondo, segnaposto e nome sopra). Il lucchetto segna i posti
 * privati, lo scudo quelli nascosti dal parco; per i lettori di schermo le stesse cose sono scritte nella descrizione.
 */
@Composable
private fun SpotTile(spot: SpotResponse, species: SpeciesResponse?, onOpen: () -> Unit) {
    val name = species?.commonNameIt ?: stringResource(Res.string.mushroom_species_unknown)
    val badges = spotBadges(spot).map { badge ->
        stringResource(
            when (badge) {
                SpotBadge.PRIVATE -> Res.string.mushroom_badge_private
                SpotBadge.PUBLIC -> Res.string.mushroom_badge_public
                SpotBadge.HIDDEN_BY_PARK -> Res.string.mushroom_badge_hidden
            },
        )
    }
    val description = (listOf(stringResource(Res.string.mushroom_spot_tile, name, formatDay(spot.foundOn))) + badges).joinToString(", ")
    Box(
        Modifier
            .aspectRatio(1f)
            .clickable(onClick = onOpen)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
            },
    ) {
        SpotCover(spot, name, Modifier.fillMaxSize())
        Row(Modifier.align(Alignment.TopEnd).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (spot.hidden) TileIcon(AppIcons.Shield)
            if (spot.visibility != SpotResponse.Visibility.PUBLIC) TileIcon(AppIcons.Lock)
        }
    }
}

@Composable
private fun TileIcon(icon: ImageVector) {
    Box(Modifier.size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun ErrorWithRetry(error: UiMessage, onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        CenteredText(error.resolve(), isError = true)
        PrimaryPillButton(stringResource(Res.string.trail_retry), onClick = onRetry, fill = false)
    }
}

@Composable
private fun CenteredText(text: String, isError: Boolean = false) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp)
                .then(if (isError) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
        )
    }
}

@Composable
private fun Progress(small: Boolean = false) {
    Box(Modifier.fillMaxWidth().padding(vertical = if (small) 12.dp else 48.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(if (small) 24.dp else 36.dp), strokeWidth = if (small) 2.dp else 3.dp)
    }
}
