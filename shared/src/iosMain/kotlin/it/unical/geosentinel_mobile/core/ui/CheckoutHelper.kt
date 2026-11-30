// Implementazione iOS della pagina di pagamento con ASWebAuthenticationSession, che si chiude da sola quando la pagina
// torna allo schema dell'app.
package it.unical.geosentinel_mobile.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import platform.AuthenticationServices.ASPresentationAnchor
import platform.AuthenticationServices.ASWebAuthenticationPresentationContextProvidingProtocol
import platform.AuthenticationServices.ASWebAuthenticationSession
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIWindow
import platform.darwin.NSObject

/** Apre la sessione di sistema; [onReturn] arriva dal suo completamento, anche se l'utente la chiude. */
@Composable
actual fun rememberCheckoutLauncher(onReturn: () -> Unit): (url: String) -> Unit {
    val returned by rememberUpdatedState(onReturn)
    val presenter = remember { CheckoutPresenter() }
    return remember(presenter) { { url -> presenter.open(url) { returned() } } }
}

/** Tiene viva la sessione finché è aperta e dice su quale finestra mostrarla. */
private class CheckoutPresenter : NSObject(), ASWebAuthenticationPresentationContextProvidingProtocol {
    private var session: ASWebAuthenticationSession? = null

    fun open(url: String, onReturn: () -> Unit) {
        if (!url.startsWith("https://")) return
        val target = NSURL.URLWithString(url) ?: return
        session = ASWebAuthenticationSession(uRL = target, callbackURLScheme = "geosentinel") { _, _ ->
            session = null
            onReturn()
        }.apply {
            presentationContextProvider = this@CheckoutPresenter
            start()
        }
    }

    override fun presentationAnchorForWebAuthenticationSession(session: ASWebAuthenticationSession): ASPresentationAnchor =
        UIApplication.sharedApplication.keyWindow ?: UIWindow()
}
