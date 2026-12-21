// Foto dei posti dei funghi: copertine e post. Le foto le vede chi vede il posto (regola del server); gli URL
// firmati arrivano con le liste e, scaduti, si rinnovano con SignedUrl.
package it.unical.geosentinel_mobile.mushroom.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.hazard_photo_failed
import it.unical.geosentinel_mobile.api.model.SpotResponse
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.core.ui.theme.MarkerMushroom
import it.unical.geosentinel_mobile.media.data.MediaRepository
import it.unical.geosentinel_mobile.media.ui.SignedUrl
import it.unical.geosentinel_mobile.media.ui.photoRequest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * Una foto ritagliata che riempie lo spazio. [initialUrl] è l'URL firmato arrivato con la lista (copertina o post):
 * si usa subito, senza un'altra richiesta; quando scade se ne chiede uno nuovo per [mediaId]. Durante il caricamento
 * c'è un indicatore; se la foto non è disponibile, un testo e un nuovo tentativo al tocco.
 */
@Composable
internal fun SpotPhoto(mediaId: String, initialUrl: String?, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val media = koinInject<MediaRepository>()
    val signed = remember(mediaId, initialUrl) { SignedUrl(media, mediaId).also { it.url = initialUrl } }
    LaunchedEffect(signed) { if (signed.url == null && !signed.failed) signed.load() }
    val scope = rememberCoroutineScope()
    val url = signed.url
    Box(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(
                when {
                    signed.failed -> Modifier.clickable(role = Role.Button) { scope.launch { signed.retry() } }
                    onClick != null -> Modifier.clickable(role = Role.Button, onClick = onClick)
                    else -> Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            signed.failed -> Text(
                stringResource(Res.string.hazard_photo_failed),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(6.dp),
            )
            url != null -> AsyncImage(
                model = photoRequest(url, mediaId),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = { scope.launch { signed.onDownloadFailed() } },
                modifier = Modifier.fillMaxSize(),
            )
            else -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
    }
}

/**
 * Copertina di un posto: la prima foto con il nome in basso; senza foto il segnaposto e il nome sul
 * fondo marrone dei posti. [big] per la testata della pagina del posto.
 */
@Composable
internal fun SpotCover(spot: SpotResponse, name: String, modifier: Modifier = Modifier, big: Boolean = false) {
    Box(modifier.background(MarkerMushroom.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
        val cover = spot.coverMediaId
        if (cover != null) {
            SpotPhoto(cover, spot.coverUrl, Modifier.fillMaxSize())
            // La foto resta libera: il nome sta in basso, su una sfumatura scura che lo rende leggibile.
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f))))
            Text(
                name,
                style = if (big) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(if (big) 20.dp else 8.dp),
            )
        } else {
            SpotLabel(name, big)
        }
    }
}

/** Segnaposto e nome del posto, in bianco sopra la copertina. */
@Composable
internal fun SpotLabel(name: String?, big: Boolean = false) {
    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(AppIcons.Mushroom, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (big) 40.dp else 28.dp))
        name?.let {
            Text(
                it,
                style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.labelLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
