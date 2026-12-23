// Pagina di un posto dei funghi: in alto la copertina con il segnaposto e il nome; sotto, per il proprietario, la
// visibilità e la cancellazione; poi la pubblicazione di una foto e i post. Un posto privato è il diario delle
// raccolte del proprietario (data e foto); uno pubblico è un feed in cui pubblica chiunque lo veda (nome, data, foto).
package it.unical.geosentinel_mobile.mushroom.ui

import it.unical.geosentinel_mobile.core.ui.FadingColumn
import it.unical.geosentinel_mobile.core.ui.GlassHost
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.auth_cancel
import geosentinel_mobile.shared.generated.resources.mushroom_add_photo
import geosentinel_mobile.shared.generated.resources.mushroom_create_public
import geosentinel_mobile.shared.generated.resources.mushroom_delete
import geosentinel_mobile.shared.generated.resources.mushroom_delete_confirm_body
import geosentinel_mobile.shared.generated.resources.mushroom_delete_confirm_title
import geosentinel_mobile.shared.generated.resources.mushroom_delete_post
import geosentinel_mobile.shared.generated.resources.mushroom_delete_post_confirm_body
import geosentinel_mobile.shared.generated.resources.mushroom_delete_post_confirm_title
import geosentinel_mobile.shared.generated.resources.mushroom_delete_spot
import geosentinel_mobile.shared.generated.resources.mushroom_diary_hint
import geosentinel_mobile.shared.generated.resources.mushroom_diary_title
import geosentinel_mobile.shared.generated.resources.mushroom_feed_hint
import geosentinel_mobile.shared.generated.resources.mushroom_feed_title
import geosentinel_mobile.shared.generated.resources.mushroom_found_on
import geosentinel_mobile.shared.generated.resources.mushroom_no_photos
import geosentinel_mobile.shared.generated.resources.mushroom_post_by_you
import geosentinel_mobile.shared.generated.resources.mushroom_post_options
import geosentinel_mobile.shared.generated.resources.mushroom_publish_title
import geosentinel_mobile.shared.generated.resources.mushroom_species_unknown
import geosentinel_mobile.shared.generated.resources.mushroom_take_photo
import geosentinel_mobile.shared.generated.resources.mushroom_uploading
import geosentinel_mobile.shared.generated.resources.trail_retry
import it.unical.geosentinel_mobile.api.model.SpotPostResponse
import it.unical.geosentinel_mobile.api.model.SpotResponse
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.core.ui.BackButton
import it.unical.geosentinel_mobile.core.ui.GroupCard
import it.unical.geosentinel_mobile.core.ui.GroupDivider
import it.unical.geosentinel_mobile.core.ui.GroupHeader
import it.unical.geosentinel_mobile.core.ui.GroupRow
import it.unical.geosentinel_mobile.core.ui.PageMaxWidth
import it.unical.geosentinel_mobile.core.ui.PrimaryPillButton
import it.unical.geosentinel_mobile.core.ui.resolve
import it.unical.geosentinel_mobile.media.data.ImageEncoder
import it.unical.geosentinel_mobile.media.ui.rememberCameraCapture
import it.unical.geosentinel_mobile.media.ui.rememberPhotoPicker
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Instant

/** Quanti post prima della fine si chiede la pagina successiva. */
private const val PrefetchPosts = 3

/** Pagina del posto [spotId]; si chiude da sola se il posto non c'è più o non è più visibile. */
@Composable
fun MushroomSpotScreen(spotId: String, onBack: () -> Unit) {
    val viewModel = koinViewModel<MushroomSpotViewModel>(key = spotId) { parametersOf(spotId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val species by viewModel.species.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var deletingPost by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingSpot by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.gone) { if (state.gone) onBack() }
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && last >= info.totalItemsCount - PrefetchPosts
        }.distinctUntilChanged().filter { it }.collect { viewModel.loadMore() }
    }

    val encoder = koinInject<ImageEncoder>()
    val pickPhoto = rememberPhotoPicker { picked -> viewModel.addPhoto { encoder.toJpeg(picked) } }
    val takePhoto = rememberCameraCapture { captured -> viewModel.addPhoto { encoder.toJpeg(captured) } }

    GlassHost(Modifier.fillMaxSize(), overlay = { BackButton(onBack) }) {
        val spot = state.spot
        FadingColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(bottom = 24.dp + WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()),
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                spot == null && state.error != null -> item(key = "error") { ErrorBlock(state.error!!.resolve(), viewModel::reload, top = true) }
                spot == null -> item(key = "loading") { Progress(top = true) }
                else -> {
                    val name = spot.speciesCode?.let(species::get)?.commonNameIt
                    // Privato o nascosto dal gestore: lo vede solo il proprietario ed è il suo diario (il backend manda solo i suoi post)
                    val diary = spot.visibility != SpotResponse.Visibility.PUBLIC || spot.hidden
                    item(key = "cover") {
                        SpotCover(spot, name ?: stringResource(Res.string.mushroom_species_unknown), Modifier.fillMaxWidth().aspectRatio(4f / 3f), big = true)
                    }
                    item(key = "info") {
                        Section {
                            Text(stringResource(Res.string.mushroom_found_on, formatDay(spot.foundOn)), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            spot.note?.let { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp)) }
                            SpotBadgeRow(spot, Modifier.padding(top = 12.dp))
                            state.message?.let {
                                Text(it.resolve(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
                            }
                        }
                    }
                    if (spot.mine) item(key = "owner") {
                        Section {
                            GroupCard {
                                val public = spot.visibility == SpotResponse.Visibility.PUBLIC
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .toggleable(value = public, enabled = !state.busy, role = Role.Switch, onValueChange = viewModel::setPublic)
                                        .padding(horizontal = 16.dp),
                                ) {
                                    Text(stringResource(Res.string.mushroom_create_public), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                    // Il tocco lo gestisce la riga intera, per l'accessibilità un solo elemento.
                                    Switch(checked = public, onCheckedChange = null, enabled = !state.busy)
                                }
                                GroupDivider(16.dp)
                                GroupRow(stringResource(Res.string.mushroom_delete_spot), onClick = { deletingSpot = true }, color = MaterialTheme.colorScheme.error, chevron = false, enabled = !state.busy)
                            }
                        }
                    }
                    item(key = "publish") {
                        Section {
                            GroupHeader(stringResource(Res.string.mushroom_publish_title))
                            GroupCard {
                                GroupRow(stringResource(Res.string.mushroom_add_photo), onClick = pickPhoto, icon = AppIcons.Plus, enabled = !state.uploading, chevron = false)
                                takePhoto?.let {
                                    GroupDivider(16.dp)
                                    GroupRow(stringResource(Res.string.mushroom_take_photo), onClick = it, icon = AppIcons.Camera, enabled = !state.uploading, chevron = false)
                                }
                            }
                            if (state.uploading) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(stringResource(Res.string.mushroom_uploading), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp))
                                }
                            }
                            Text(
                                stringResource(if (diary) Res.string.mushroom_diary_hint else Res.string.mushroom_feed_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                            )
                        }
                    }
                    item(key = "posts-title") {
                        Section {
                            Text(
                                stringResource(if (diary) Res.string.mushroom_diary_title else Res.string.mushroom_feed_title),
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                            )
                        }
                    }
                    when {
                        state.posts.isEmpty() && state.loading -> item(key = "posts-loading") { Progress() }
                        state.posts.isEmpty() && state.error != null -> item(key = "posts-error") { ErrorBlock(state.error!!.resolve(), viewModel::reload) }
                        state.posts.isEmpty() -> item(key = "posts-empty") {
                            Section { Text(stringResource(Res.string.mushroom_no_photos), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        else -> {
                            items(state.posts, key = { it.id }) { post ->
                                PostCard(post, diary = diary, deleting = state.deletingPostId == post.id, onDelete = { deletingPost = post.id })
                            }
                            when {
                                state.loadingMore -> item(key = "more") { Progress() }
                                state.error != null -> item(key = "more-error") { ErrorBlock(state.error!!.resolve(), onRetry = { viewModel.loadMore(retry = true) }) }
                            }
                        }
                    }
                }
            }
        }
    }

    deletingPost?.let { id ->
        ConfirmDialog(
            title = stringResource(Res.string.mushroom_delete_post_confirm_title),
            body = stringResource(Res.string.mushroom_delete_post_confirm_body),
            onConfirm = {
                deletingPost = null
                viewModel.deletePost(id)
            },
            onDismiss = { deletingPost = null },
        )
    }
    if (deletingSpot) {
        ConfirmDialog(
            title = stringResource(Res.string.mushroom_delete_confirm_title),
            body = stringResource(Res.string.mushroom_delete_confirm_body),
            onConfirm = {
                deletingSpot = false
                viewModel.deleteSpot()
            },
            onDismiss = { deletingSpot = false },
        )
    }
}

/**
 * Un post, come una card di un social: in alto l'autore (nel feed: avatar con l'anello colorato, nome, "Tu" per i propri,
 * e la data) o la sola data con il calendario (nel diario), con il menu "⋯" per cancellarlo; sotto la foto quadrata a
 * tutta larghezza. Le card sono staccate e con gli angoli arrotondati, così i post non sembrano un'unica striscia.
 */
@Composable
private fun PostCard(post: SpotPostResponse, diary: Boolean, deleting: Boolean, onDelete: () -> Unit) {
    val day = formatInstantDay(post.createdAt)
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainerLow,
        shadowElevation = 2.dp,
        modifier = Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 12.dp).padding(top = 20.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)) {
                if (diary) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(colors.secondaryContainer), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Calendar, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(20.dp))
                    }
                    Text(day, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 12.dp))
                } else {
                    AuthorAvatar(post.authorName, post.authorAvatarMediaId, post.authorAvatarUrl)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(
                            if (post.mine) stringResource(Res.string.mushroom_post_by_you) else post.authorName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(day, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                if (post.canDelete) {
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menu = true }, enabled = !deleting) {
                            if (deleting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Icon(AppIcons.More, contentDescription = stringResource(Res.string.mushroom_post_options))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.mushroom_delete_post), color = colors.error) },
                                onClick = {
                                    menu = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
            }
            SpotPhoto(post.id, post.imageUrl, Modifier.fillMaxWidth().aspectRatio(1f))
        }
    }
}

/**
 * Foto profilo dell'autore (o la sua iniziale, finché la foto non arriva o se non ne ha una) in un cerchio, dentro un
 * anello sfumato con i colori dell'app (come le storie di un social). La foto di una persona resta solo in memoria;
 * se l'URL firmato scade si vede l'iniziale fino al prossimo caricamento del feed.
 */
@Composable
private fun AuthorAvatar(name: String, avatarId: String?, avatarUrl: String?) {
    val colors = MaterialTheme.colorScheme
    // Colori caldi e saturi (ambra, arancio fungo, verde dell'app): sul tema scuro l'anello deve risaltare
    val ring = Brush.sweepGradient(listOf(Color(0xFFF5B83D), Color(0xFFE2683A), colors.primary, Color(0xFFF5B83D)))
    Box(Modifier.size(44.dp).clip(CircleShape).background(ring).padding(2.5.dp).clip(CircleShape).background(colors.surfaceContainerLow).padding(2.dp)) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(colors.primaryContainer), contentAlignment = Alignment.Center) {
            Text(name.trim().firstOrNull()?.uppercase() ?: "?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.onPrimaryContainer)
            if (avatarId != null && avatarUrl != null) {
                val context = LocalPlatformContext.current
                val request = remember(avatarId, avatarUrl) {
                    ImageRequest.Builder(context).data(avatarUrl).memoryCacheKey(avatarId).diskCachePolicy(CachePolicy.DISABLED).build()
                }
                AsyncImage(request, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
            }
        }
    }
}

/** Data del post nel fuso del telefono, nello stesso formato della data del ritrovamento. */
private fun formatInstantDay(instant: Instant): String = formatDay(instant.toLocalDateTime(TimeZone.currentSystemDefault()).date)

/** Blocco con i margini e la larghezza massima delle pagine. */
@Composable
private fun Section(content: @Composable () -> Unit) {
    Column(Modifier.widthIn(max = PageMaxWidth).fillMaxWidth().padding(horizontal = 20.dp).padding(top = 16.dp)) { content() }
}

@Composable
private fun ConfirmDialog(title: String, body: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(Res.string.mushroom_delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.auth_cancel)) } },
    )
}

@Composable
private fun ErrorBlock(text: String, onRetry: () -> Unit, top: Boolean = false) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(top = if (top) 120.dp else 16.dp, start = 20.dp, end = 20.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Spacer(Modifier.height(12.dp))
        PrimaryPillButton(stringResource(Res.string.trail_retry), onClick = onRetry, fill = false)
    }
}

@Composable
private fun Progress(top: Boolean = false) {
    Box(Modifier.fillMaxWidth().padding(vertical = if (top) 160.dp else 24.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(32.dp), strokeWidth = 3.dp)
    }
}
