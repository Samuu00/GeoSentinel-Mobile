// Il materiale "vetro" dei comandi che galleggiano sopra il contenuto (barra in basso, Indietro, controlli della mappa).
// Il contenuto della pagina viene registrato in un livello grafico (`glassSource`); ogni superficie di vetro ridisegna la
// parte che le sta dietro, sfocata e con i bordi che piegano la luce. Card, righe, form e fogli modali restano pieni.
// Dove l'effetto non è disponibile (Android prima della 12, "Riduci trasparenza" su iOS) la superficie è piena.
package it.unical.geosentinel_mobile.core.ui

import org.maplibre.compose.map.MapUiOptions
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize

/** Vero se il telefono può mostrare il vetro e l'utente non ha chiesto superfici piene. */
@Composable
internal expect fun rememberGlassAvailable(): Boolean

/**
 * L'effetto applicato allo sfondo di una superficie grande [size] pixel con angoli di raggio [radius]: sfocatura di
 * raggio [blur] e, dove la piattaforma lo permette, una lente che piega l'immagine negli ultimi [depth] pixel dal bordo.
 */
internal expect fun glassEffect(size: Size, radius: Float, blur: Float, depth: Float): RenderEffect

/**
 * Vero su iOS, dove la mappa è una vista nativa sotto la superficie di Compose e quindi non si può registrare: sopra la
 * mappa lo sfondo del vetro lo dà [NativeGlass].
 */
internal expect val mapNeedsNativeGlass: Boolean

/** Il materiale di sistema (Liquid Glass da iOS 26, sfocatura prima) come sfondo sopra la mappa; vuoto su Android. */
@Composable
internal expect fun NativeGlass(radius: Dp, dark: Boolean, modifier: Modifier)

/**
 * Come disegnare le mappe che stanno sotto comandi di vetro: su Android 12 o successivo in una TextureView, che si può
 * registrare e sfocare; altrove con le opzioni predefinite, più veloci.
 */
internal expect val glassMapOptions: MapUiOptions

/** Forma delle card di vetro sopra la mappa (luogo toccato, percorso, "Vicino a te"). */
internal val MapCardShape = RoundedCornerShape(28.dp)

/** Il contenuto registrato di una pagina, da cui le superfici di vetro prendono il proprio sfondo. */
@Stable
internal class GlassBackdrop(val layer: GraphicsLayer) {
    /** Posizione del contenuto nella finestra, per allineare lo sfondo alle superfici. */
    var origin by mutableStateOf(Offset.Zero)
}

/** Lo sfondo disponibile per le superfici di vetro; null dove il contenuto non è registrato (superficie piena). */
internal val LocalGlassBackdrop = compositionLocalOf<GlassBackdrop?> { null }

/** Vero dentro la schermata della mappa principale, dove il vetro sta sopra la mappa e non sopra il contenuto di Compose. */
internal val LocalGlassOverMap = compositionLocalOf { false }

@Composable
internal fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/** Registra il contenuto in [backdrop] mentre lo disegna. Le superfici di vetro non devono stare dentro questo elemento. */
@Composable
internal fun Modifier.glassSource(backdrop: GlassBackdrop): Modifier {
    if (!rememberGlassAvailable()) return this
    return onGloballyPositioned { backdrop.origin = it.positionInRoot() }
        // Un livello proprio: ridisegnare una superficie di vetro non fa registrare di nuovo il contenuto.
        .graphicsLayer()
        .drawWithContent {
            backdrop.layer.record { this@drawWithContent.drawContent() }
            drawLayer(backdrop.layer)
        }
}

/**
 * Pagina con comandi di vetro: [content] è ciò che scorre, [overlay] i comandi che ci galleggiano sopra e che ne
 * mostrano la versione sfocata.
 */
@Composable
internal fun GlassHost(modifier: Modifier = Modifier, overlay: @Composable BoxScope.() -> Unit, content: @Composable BoxScope.() -> Unit) {
    val backdrop = rememberGlassBackdrop()
    val background = MaterialTheme.colorScheme.background
    Box(modifier) {
        // Il fondo sta dentro la registrazione, così lo sfondo del vetro non ha mai parti vuote.
        Box(Modifier.matchParentSize().glassSource(backdrop).background(background), content = content)
        CompositionLocalProvider(LocalGlassBackdrop provides backdrop) { overlay() }
    }
}

/** Raggio della sfocatura: abbastanza da leggere il testo, abbastanza poco da riconoscere cosa passa sotto. */
private val GlassBlur = 8.dp

/** Larghezza della fascia lungo il bordo in cui il vetro piega l'immagine. */
private val GlassDepth = 14.dp

// Quanto è coprente il vetro. Con questi valori il testo principale resta almeno a 4,5:1 anche nel caso peggiore: nero
// dietro al vetro chiaro, bianco dietro al vetro scuro (GlassContrastTest).
internal const val FillLight = 0.52f
internal const val FillDark = 0.46f

/**
 * Nel tema scuro lo sfondo si scurisce prima di stenderci sopra il colore del vetro: a parità di contrasto ne basta molto
 * meno, e attraverso si vedono forme e colori invece di un velo grigio.
 */
internal const val DimDark = 0.6f

/** Sopra il materiale di sistema di iOS basta un velo, perché la sfocatura e il tono li dà già lui. */
private const val NativeFill = 0.25f

/** Colori più vivi attraverso il vetro, con la luminosità moltiplicata per [dim]. */
private fun vivid(dim: Float): ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply {
        setToSaturation(1.6f)
        for (row in 0..2) for (column in 0..2) this[row, column] *= dim
    },
)
private val VividLight = vivid(1f)
private val VividDark = vivid(DimDark)

/** Ridisegna in [panel], con [effect], la parte del contenuto registrato che sta dietro all'elemento in [position]. */
private fun DrawScope.drawBackdrop(backdrop: GlassBackdrop, panel: GraphicsLayer, position: Offset, effect: RenderEffect, filter: ColorFilter) {
    panel.renderEffect = effect
    panel.colorFilter = filter
    val shift = backdrop.origin - position
    panel.record(size = size.toIntSize()) { translate(shift.x, shift.y) { drawLayer(backdrop.layer) } }
    drawLayer(panel)
}

/**
 * Una superficie di vetro di forma [shape], con ombra morbida e un filo di luce sul bordo. Il contenuto usa il colore di
 * testo principale: il secondario, sul vetro, non avrebbe sempre abbastanza contrasto.
 *
 * @param tint colore del vetro; quello predefinito è il tono delle superfici che galleggiano.
 */
@Composable
internal fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(50),
    elevation: Dp = 12.dp,
    tint: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = isDark()
    val available = rememberGlassAvailable()
    val native = available && mapNeedsNativeGlass && LocalGlassOverMap.current
    val backdrop = LocalGlassBackdrop.current?.takeIf { available && !native }
    val panel = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    val effects = remember { EffectCache() }
    val fill = when {
        native -> tint.copy(alpha = NativeFill)
        backdrop != null -> tint.copy(alpha = if (dark) FillDark else FillLight)
        else -> tint
    }
    Box(modifier, contentAlignment = contentAlignment, propagateMinConstraints = true) {
        // L'ombra si disegna solo fuori dalla forma, altrimenti si vedrebbe attraverso il vetro.
        Spacer(Modifier.matchParentSize().outsideOf(shape).islandShadow(shape, elevation))
        if (native) NativeGlass(radius = shape.radiusHint(), dark = dark, modifier = Modifier.matchParentSize())
        Box(
            Modifier
                .onGloballyPositioned { position = it.positionInRoot() }
                .clip(shape)
                .drawWithContent {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    if (backdrop != null && size.minDimension >= 1f) {
                        val radius = (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
                        drawBackdrop(backdrop, panel, position, effects.get(size, radius, GlassBlur.toPx(), GlassDepth.toPx()), if (dark) VividDark else VividLight)
                    }
                    drawRect(fill)
                    drawContent()
                    if (backdrop != null || native) {
                        // Il filo di luce: più forte in alto a sinistra, appena accennato in basso a destra.
                        val rim = Path().apply { addOutline(outline) }
                        val light = if (dark) 0.34f else 0.95f
                        drawPath(
                            rim,
                            Brush.linearGradient(
                                0f to Color.White.copy(alpha = light),
                                0.45f to Color.White.copy(alpha = light * 0.18f),
                                1f to Color.White.copy(alpha = light * 0.5f),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height),
                            ),
                            style = Stroke(2.dp.toPx()),
                        )
                    }
                },
            contentAlignment = contentAlignment,
            propagateMinConstraints = true,
        ) {
            CompositionLocalProvider(LocalContentColor provides colors.onSurface) { content() }
        }
    }
}

/**
 * Bordo di scorrimento: la fascia in cui il contenuto si sfoca e svanisce prima di arrivare sotto una barra, al posto di
 * un fondo pieno con una linea. Si applica a uno Spacer grande quanto la fascia.
 *
 * @param top vero in cima alla pagina (svanisce verso il basso), falso in fondo.
 * @param tint il colore verso cui il contenuto svanisce.
 * @param strength opacità della fascia, da 0 a 1; letta solo durante il disegno.
 */
@Composable
internal fun Modifier.scrollEdge(top: Boolean, tint: Color = MaterialTheme.colorScheme.background, strength: () -> Float = { 1f }): Modifier {
    val backdrop = LocalGlassBackdrop.current?.takeIf { rememberGlassAvailable() }
    val panel = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    val effects = remember { EffectCache() }
    return onGloballyPositioned { position = it.positionInRoot() }
        // Livello separato, perché la maschera finale deve ritagliare solo questa fascia.
        .graphicsLayer {
            alpha = strength()
            compositingStrategy = CompositingStrategy.Offscreen
        }
        .drawWithContent {
            if (strength() <= 0f || size.minDimension < 1f) return@drawWithContent
            if (backdrop != null) drawBackdrop(backdrop, panel, position, effects.get(size, 0f, 10.dp.toPx(), 0f), VividLight)
            drawRect(tint.copy(alpha = if (backdrop != null) 0.80f else 0.96f))
            val solid = if (top) 0.62f else 0.38f
            val mask = if (top) {
                Brush.verticalGradient(0f to Color.Black, solid to Color.Black, 1f to Color.Transparent)
            } else {
                Brush.verticalGradient(0f to Color.Transparent, solid to Color.Black, 1f to Color.Black)
            }
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
}

/** L'ultimo effetto creato: si ricrea solo se cambiano le misure, non a ogni fotogramma. */
private class EffectCache {
    private var key: List<Float>? = null
    private var effect: RenderEffect? = null
    fun get(size: Size, radius: Float, blur: Float, depth: Float): RenderEffect {
        val wanted = listOf(size.width, size.height, radius, blur, depth)
        effect?.let { if (key == wanted) return it }
        return glassEffect(size, radius, blur, depth).also {
            key = wanted
            effect = it
        }
    }
}

/** Lascia disegnare solo fuori da [shape]. */
private fun Modifier.outsideOf(shape: RoundedCornerShape): Modifier = drawWithContent {
    val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithContent)) }
    clipPath(path, ClipOp.Difference) { this@drawWithContent.drawContent() }
}

/**
 * Il raggio da dare alla vista nativa. Per le capsule, il cui raggio dipende dall'altezza, si passa un valore enorme e la
 * vista lo limita a metà del lato corto.
 */
private fun RoundedCornerShape.radiusHint(): Dp {
    val big = Size(10_000f, 10_000f)
    val density = androidx.compose.ui.unit.Density(1f)
    val px = topStart.toPx(big, density)
    return if (px >= 1_000f) 1_000.dp else px.dp
}

@Composable
private fun isDark(): Boolean = it.unical.geosentinel_mobile.core.ui.theme.isDarkTheme()
