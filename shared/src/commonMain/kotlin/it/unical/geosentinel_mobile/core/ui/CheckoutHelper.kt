// Dichiarazione comune dell'apertura della pagina di pagamento nel browser di sistema. I dati della carta restano
// nel browser: l'app non li vede mai.
package it.unical.geosentinel_mobile.core.ui

import androidx.compose.runtime.Composable

/**
 * Restituisce una funzione che apre la pagina di pagamento dentro l'app ma nel browser di sistema (Custom Tab su
 * Android, `ASWebAuthenticationSession` su iOS). Gli indirizzi non HTTPS non si aprono. La pagina torna a
 * `geosentinel://payments/return`, che non conferma niente: conta solo lo stato letto dal server.
 *
 * @param onReturn chiamata quando l'utente torna nell'app, sia dopo aver pagato sia chiudendo la pagina.
 */
@Composable
expect fun rememberCheckoutLauncher(onReturn: () -> Unit): (url: String) -> Unit
