// Rilievo della mappa: tessere vettoriali con ombre e curve di livello, preparate da tools/map-styles/build_relief.py e
// incluse nell'app, così si vedono anche senza rete.
package it.unical.geosentinel_mobile.trail.data

import geosentinel_mobile.shared.generated.resources.Res
import okio.FileSystem
import okio.SYSTEM

/** Da cambiare quando si rigenera il file, altrimenti resta in uso la copia già fatta sul telefono. */
private const val ReliefVersion = 3

/** Indirizzo segnaposto delle tessere negli stili generati. */
internal const val RELIEF_PLACEHOLDER = "pmtiles://RELIEF"

/**
 * Indirizzo del rilievo per MapLibre, che legge solo file veri: la prima volta le tessere si copiano dalle risorse
 * dell'app alla cartella temporanea (se il sistema la svuota, si ricopiano). Da chiamare fuori dal main thread.
 */
internal suspend fun reliefUrl(fs: FileSystem = FileSystem.SYSTEM): String {
    val file = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "relief-$ReliefVersion.pmtiles"
    if (!fs.exists(file)) {
        val bytes = Res.readBytes("files/map/relief.pmtiles")
        // Prima un file a parte e poi lo scambio: un'interruzione non lascia mai una copia a metà.
        val part = file.parent!! / "${file.name}.part"
        fs.write(part) { write(bytes) }
        fs.atomicMove(part, file)
    }
    return "pmtiles://file://$file"
}
