// Ritorno dalla pagina di pagamento (geosentinel://payments/return). Riporta in primo piano MainActivity e chiude la
// Custom Tab che le sta sopra; senza, il sistema ne creerebbe una seconda istanza.
package it.unical.geosentinel_mobile

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Activity senza interfaccia. Qualsiasi app o pagina web può aprirla, quindi ignora del tutto i dati dell'intent: lo
 * stato del pagamento si legge dal server.
 */
class PaymentReturnActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
    }
}
