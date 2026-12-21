// Implementazione iOS del vetro. Sopra il contenuto di Compose usa la sfocatura di Compose; sopra la mappa, che è una
// vista nativa, usa il materiale di sistema: Liquid Glass da iOS 26, la sfocatura di UIKit sulle versioni precedenti.
@file:OptIn(ExperimentalForeignApi::class, ExperimentalComposeUiApi::class, BetaInteropApi::class)

package it.unical.geosentinel_mobile.core.ui

import org.maplibre.compose.map.MapUiOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRect
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSClassFromString
import platform.Foundation.NSSelectorFromString
import platform.UIKit.UIAccessibilityIsReduceTransparencyEnabled
import platform.UIKit.UIBlurEffect
import platform.UIKit.UIBlurEffectStyle
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIView
import platform.UIKit.UIVisualEffect
import platform.UIKit.UIVisualEffectView
import platform.darwin.NSObject
import kotlin.math.min

/** Falso se in iOS è attivo "Riduci trasparenza": le superfici restano piene. */
@Composable
internal actual fun rememberGlassAvailable(): Boolean = remember { !UIAccessibilityIsReduceTransparencyEnabled() }

internal actual fun glassEffect(size: Size, radius: Float, blur: Float, depth: Float): RenderEffect = BlurEffect(blur, blur, TileMode.Clamp)

internal actual val mapNeedsNativeGlass: Boolean = true

internal actual val glassMapOptions: MapUiOptions = MapUiOptions.Standard

/** La vista di vetro sta sopra la mappa e sotto Compose, che ci disegna i comandi; non riceve i tocchi. */
@Composable
internal actual fun NativeGlass(radius: Dp, dark: Boolean, modifier: Modifier) {
    UIKitView(
        factory = { GlassView() },
        modifier = modifier,
        update = { view ->
            view.radius = radius.value.toDouble()
            view.overrideUserInterfaceStyle =
                if (dark) UIUserInterfaceStyle.UIUserInterfaceStyleDark else UIUserInterfaceStyle.UIUserInterfaceStyleLight
            view.setNeedsLayout()
        },
        properties = UIKitInteropProperties(isInteractive = false, isNativeAccessibilityEnabled = false),
    )
}

/** Contenitore che tiene il materiale grande quanto sé e ne arrotonda gli angoli, al massimo fino a farne una capsula. */
private class GlassView : UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)) {
    var radius: Double = 0.0
    private val material = UIVisualEffectView(effect = systemMaterial)

    init {
        userInteractionEnabled = false
        clipsToBounds = true
        addSubview(material)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        val area: CValue<CGRect> = bounds
        material.setFrame(area)
        val corner = area.useContents { min(radius, min(size.width, size.height) / 2) }
        layer.cornerRadius = corner
        material.layer.cornerRadius = corner
    }
}

/**
 * Il materiale di sistema. UIGlassEffect si cerca per nome: l'app parte da iOS 18.2 e un riferimento diretto a una classe
 * che esiste solo da iOS 26 impedirebbe l'avvio sui telefoni non aggiornati. Uno solo per tutte le viste: l'oggetto
 * creato con "new" da performSelector non verrebbe mai liberato.
 */
private val systemMaterial: UIVisualEffect by lazy {
    val glass = (NSClassFromString("UIGlassEffect") as? NSObject)?.performSelector(NSSelectorFromString("new")) as? UIVisualEffect
    glass ?: UIBlurEffect.effectWithStyle(UIBlurEffectStyle.UIBlurEffectStyleSystemThinMaterial)
}
