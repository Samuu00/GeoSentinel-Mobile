// Animazioni comuni dell'interfaccia.
// Il movimento è usato poco e sempre per accompagnare un passaggio: tra schermate, tra contenuti, tra temi. Il tocco
// non ne ha uno proprio (niente pulsanti che si rimpiccioliscono), e nemmeno il contenuto di una pagina che entra: si
// ripeterebbe a ogni cambio di scheda. Con "Riduci movimento" (`rememberReduceMotion`) restano solo le dissolvenze.
package it.unical.geosentinel_mobile.core.ui

import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier

// Transizioni tra le schermate. Le usa il NavHost in App.

/** Curva di tutte le transizioni: parte decisa e rallenta a lungo, come le pagine di iOS e il movimento di Material 3. */
internal val Decelerate = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Durata in millisecondi dell'apertura di una pagina. */
internal const val PushMillis = 380

/** Durata in millisecondi del ritorno alla pagina precedente, un po' più rapido. */
internal const val PopMillis = 320

/** Durata in millisecondi del passaggio tra due schede. */
internal const val TabMillis = 220

/**
 * La scheda nuova compare in dissolvenza sopra quella vecchia, che resta ferma sotto ([tabHold]). Niente scorrimento
 * laterale, che farebbe pensare di poterle sfogliare con il dito.
 */
internal fun tabEnter(): EnterTransition = fadeIn(tween(TabMillis, easing = Decelerate))

/**
 * La scheda vecchia resta piena finché la nuova non l'ha coperta, così in mezzo non si vede mai il fondo. L'opacità
 * finale è 99% e non 100% perché un'animazione tra due valori uguali finirebbe subito, togliendo la pagina.
 */
internal fun tabHold(): ExitTransition = fadeOut(tween(TabMillis), targetAlpha = 0.99f)

/** Ritorno alla mappa, che nella pila sta sotto: è la scheda in uscita a dissolversi e a scoprirla. */
internal fun tabExit(): ExitTransition = fadeOut(tween(TabMillis, easing = Decelerate))

/** La pagina nuova entra da destra; con "Riduci movimento" compare in dissolvenza, come tutte le altre qui sotto. */
internal fun pushEnter(still: Boolean): EnterTransition =
    if (still) fadeIn(tween(TabMillis)) else slideInHorizontally(tween(PushMillis, easing = Decelerate)) { it }

/** Quella sotto si sposta di un quarto verso sinistra, più lenta, e dà la profondità. */
internal fun pushExit(still: Boolean): ExitTransition =
    if (still) tabHold() else slideOutHorizontally(tween(PushMillis, easing = Decelerate)) { -it / 4 }

/** Al ritorno la pagina sotto rientra da sinistra. */
internal fun popEnter(still: Boolean): EnterTransition =
    if (still) EnterTransition.None else slideInHorizontally(tween(PopMillis, easing = Decelerate)) { -it / 4 }

/** E quella chiusa esce a destra. */
internal fun popExit(still: Boolean): ExitTransition =
    if (still) tabExit() else slideOutHorizontally(tween(PopMillis, easing = Decelerate)) { it }

/**
 * Passaggio in dissolvenza tra due contenuti dello stesso spazio (caricamento, errore, dati; i passi di un form). Si anima
 * solo quando cambia [key]: gli altri cambiamenti di [target] aggiornano il contenuto al suo posto.
 */
@Composable
internal fun <T> Fading(target: T, modifier: Modifier = Modifier, key: (T) -> Any? = { it }, content: @Composable (T) -> Unit) {
    AnimatedContent(
        targetState = target,
        modifier = modifier,
        contentKey = key,
        contentAlignment = Alignment.TopCenter,
        transitionSpec = {
            fadeIn(tween(TabMillis, easing = Decelerate)) togetherWith fadeOut(tween(TabMillis / 2)) using
                SizeTransform(clip = false) { _, _ -> tween(TabMillis, easing = Decelerate) }
        },
    ) { value -> content(value) }
}

/**
 * LazyColumn in cui gli elementi nuovi compaiono in dissolvenza, quelli tolti svaniscono e gli altri scorrono al loro posto:
 * vale per il cambio di segmento, per i dati che arrivano al posto delle sagome e per una riga cancellata. Gli elementi
 * che entrano scorrendo non si animano. Si riconoscono dalla chiave, quindi ogni elemento deve averne una.
 */
@Composable
internal fun FadingColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: LazyListScope.() -> Unit,
) {
    val still = rememberReduceMotion()
    LazyColumn(modifier, state, contentPadding, verticalArrangement = verticalArrangement, horizontalAlignment = horizontalAlignment) { FadingScope(this, still, horizontalAlignment).content() }
}

/** Avvolge ogni elemento della lista con l'animazione di [FadingColumn]. */
private class FadingScope(private val list: LazyListScope, private val still: Boolean, private val alignment: Alignment.Horizontal) : LazyListScope by list {
    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) =
        list.item(key, contentType) { Animated(this@FadingScope.still, this@FadingScope.alignment) { content() } }

    override fun items(count: Int, key: ((index: Int) -> Any)?, contentType: (index: Int) -> Any?, itemContent: @Composable LazyItemScope.(index: Int) -> Unit) =
        list.items(count, key, contentType) { index -> Animated(this@FadingScope.still, this@FadingScope.alignment) { itemContent(index) } }
}

/** Un elemento di [FadingColumn], con le sue animazioni di entrata, spostamento e uscita. */
@Composable
private fun LazyItemScope.Animated(still: Boolean, alignment: Alignment.Horizontal, content: @Composable () -> Unit) {
    Column(
        Modifier.animateItem(
            fadeInSpec = tween(TabMillis, easing = Decelerate),
            placementSpec = if (still) null else tween(PopMillis, easing = Decelerate),
            fadeOutSpec = tween(TabMillis / 2),
        ),
        horizontalAlignment = alignment,
    ) { content() }
}
