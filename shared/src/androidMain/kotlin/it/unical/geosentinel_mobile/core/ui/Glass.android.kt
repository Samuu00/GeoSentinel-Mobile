// Implementazione Android del vetro: sfocatura con RenderEffect (Android 12) e rifrazione del bordo con uno shader AGSL
// (Android 13). Prima di Android 12 il vetro non è disponibile e le superfici restano piene.
package it.unical.geosentinel_mobile.core.ui

import org.maplibre.compose.map.renderMode
import org.maplibre.compose.map.AndroidRenderMode
import org.maplibre.compose.map.MapUiOptions
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.unit.Dp

/** La sfocatura esiste da Android 12; Android non ha un'impostazione "Riduci trasparenza". */
@Composable
internal actual fun rememberGlassAvailable(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

internal actual fun glassEffect(size: Size, radius: Float, blur: Float, depth: Float): RenderEffect =
    if (depth > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        lens(size, radius, blur, depth)
    } else {
        BlurEffect(blur, blur, TileMode.Clamp)
    }

/** Sfocatura seguita dalla lente sul bordo. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun lens(size: Size, radius: Float, blur: Float, depth: Float): RenderEffect {
    val shader = RuntimeShader(LensShader).apply {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("radius", radius)
        setFloatUniform("depth", depth)
    }
    val blurred = AndroidRenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)
    return AndroidRenderEffect.createChainEffect(AndroidRenderEffect.createRuntimeShaderEffect(shader, "content"), blurred).asComposeRenderEffect()
}

// Per ogni pixel calcola la distanza dal bordo del rettangolo arrotondato e, vicino al bordo, legge l'immagine un po' più
// all'interno: è ciò che fa sembrare il bordo spesso e curvo come una lente.
private const val LensShader = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float depth;

float edge(float2 p) {
    float2 q = abs(p - size * 0.5) - size * 0.5 + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

half4 main(float2 p) {
    float t = clamp(1.0 + edge(p) / depth, 0.0, 1.0);
    float2 slope = float2(edge(p + float2(1.0, 0.0)) - edge(p - float2(1.0, 0.0)), edge(p + float2(0.0, 1.0)) - edge(p - float2(0.0, 1.0)));
    float2 normal = slope / max(length(slope), 0.001);
    return content.eval(clamp(p - normal * t * t * depth * 1.6, float2(0.5), size - 0.5));
}
"""

/** Su Android la mappa si disegna in una TextureView, che si registra come il resto del contenuto. */
internal actual val mapNeedsNativeGlass: Boolean = false

internal actual val glassMapOptions: MapUiOptions =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MapUiOptions { renderMode = AndroidRenderMode.Texture } else MapUiOptions.Standard

@Composable
internal actual fun NativeGlass(radius: Dp, dark: Boolean, modifier: Modifier) = Unit
