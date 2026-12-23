// Contrasto del testo sul vetro e sulle superfici del tema scuro (WCAG AA).
package it.unical.geosentinel_mobile.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import it.unical.geosentinel_mobile.core.ui.theme.CardDark
import it.unical.geosentinel_mobile.core.ui.theme.CardLight
import it.unical.geosentinel_mobile.core.ui.theme.FernDark
import it.unical.geosentinel_mobile.core.ui.theme.FernSoftDark
import it.unical.geosentinel_mobile.core.ui.theme.Ink2Dark
import it.unical.geosentinel_mobile.core.ui.theme.InkDark
import it.unical.geosentinel_mobile.core.ui.theme.InkLight
import it.unical.geosentinel_mobile.core.ui.theme.MenuDark
import it.unical.geosentinel_mobile.core.ui.theme.RaisedDark
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

class GlassContrastTest {
    private fun contrast(a: Color, b: Color): Float = (max(a.luminance(), b.luminance()) + 0.05f) / (min(a.luminance(), b.luminance()) + 0.05f)

    private fun assertAa(name: String, text: Color, background: Color) {
        val ratio = contrast(text, background)
        assertTrue(ratio >= 4.5f, "$name: $ratio")
    }

    @Test
    fun `il testo sul vetro resta leggibile anche nel caso peggiore`() {
        assertAa("vetro chiaro sul nero", InkLight, CardLight.copy(alpha = FillLight).compositeOver(Color.Black))
        assertAa("vetro scuro sul bianco", InkDark, MenuDark.copy(alpha = FillDark).compositeOver(Color(DimDark, DimDark, DimDark)))
    }

    @Test
    fun `il testo secondario e la felce si leggono sulle superfici scure`() {
        assertAa("secondario su card", Ink2Dark, CardDark)
        assertAa("secondario su rilievo", Ink2Dark, RaisedDark)
        assertAa("secondario su menu", Ink2Dark, MenuDark)
        assertAa("felce su felce tenue", FernDark, FernSoftDark)
    }
}
