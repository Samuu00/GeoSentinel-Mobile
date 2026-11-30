// Implementazione Android della pagina di pagamento: una Custom Tab, cioè un normale ACTION_VIEW con un extra in più,
// quindi senza dipendenze. Un browser che non le conosce apre la pagina come una scheda qualsiasi.
package it.unical.geosentinel_mobile.core.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** Apre la Custom Tab e chiama [onReturn] quando l'app torna in primo piano. */
@Composable
actual fun rememberCheckoutLauncher(onReturn: () -> Unit): (url: String) -> Unit {
    val context = LocalContext.current
    val returned by rememberUpdatedState(onReturn)
    var opened by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (opened) {
            opened = false
            returned()
        }
    }
    return remember(context) {
        { url ->
            if (url.startsWith("https://")) {
                val extras = Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null as IBinder?) }
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).putExtras(extras))
                    opened = true
                } catch (_: ActivityNotFoundException) {
                    // Nessun browser installato: la prenotazione resta in attesa, con "Paga ora".
                }
            }
        }
    }
}
