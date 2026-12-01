// Cache Room degli impianti sciistici, come quella del catalogo dei sentieri: la UI legge da qui e la rete la aggiorna.
package it.unical.geosentinel_mobile.ski.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import it.unical.geosentinel_mobile.trail.data.local.CatalogEtagEntity
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * Impianto salvato. [json] è la risposta del server così com'è; [updatedAt] è l'ultima conferma del server, che dice
 * anche se lo stato "di oggi" è davvero di oggi.
 */
@Entity(tableName = "ski_resort")
data class SkiResortEntity(
    @PrimaryKey val id: String,
    val json: String,
    val lat: Double,
    val lon: Double,
    val updatedAt: Instant,
)

/** Accesso alla cache degli impianti e ai loro ETag (chiave "ski/<id>" nella tabella del catalogo). */
@Dao
abstract class SkiResortDao {
    /** Osserva gli impianti nel riquadro. */
    @Query("SELECT * FROM ski_resort WHERE lon BETWEEN :minLon AND :maxLon AND lat BETWEEN :minLat AND :maxLat")
    abstract fun observeInBox(minLon: Double, minLat: Double, maxLon: Double, maxLat: Double): Flow<List<SkiResortEntity>>

    /** Osserva l'impianto [id]; emette null se non è in cache. */
    @Query("SELECT * FROM ski_resort WHERE id = :id")
    abstract fun observe(id: String): Flow<SkiResortEntity?>

    /** Vero se l'impianto [id] è in cache. */
    @Query("SELECT EXISTS(SELECT 1 FROM ski_resort WHERE id = :id)")
    abstract suspend fun exists(id: String): Boolean

    /** Inserisce o sostituisce degli impianti. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsert(entities: List<SkiResortEntity>)

    /** Cancella l'impianto [id], che il server non ha più. */
    @Query("DELETE FROM ski_resort WHERE id = :id")
    abstract suspend fun delete(id: String)

    /** Dopo un 304: il server ha confermato la copia. */
    @Query("UPDATE ski_resort SET updatedAt = :updatedAt WHERE id = :id")
    abstract suspend fun touch(id: String, updatedAt: Instant)

    /** Cancella gli impianti del riquadro tranne quelli in [keep]. */
    @Query("DELETE FROM ski_resort WHERE lon BETWEEN :minLon AND :maxLon AND lat BETWEEN :minLat AND :maxLat AND id NOT IN (:keep)")
    protected abstract suspend fun deleteInBoxExcept(minLon: Double, minLat: Double, maxLon: Double, maxLat: Double, keep: List<String>)

    /**
     * Sostituisce gli impianti del riquadro con la risposta completa del server. Gli ETag dei singoli impianti si
     * tolgono: la riga non è più quella che aveva quell'ETag, e un 304 confermerebbe la copia sbagliata.
     */
    @Transaction
    open suspend fun replaceInBox(minLon: Double, minLat: Double, maxLon: Double, maxLat: Double, entities: List<SkiResortEntity>) {
        // Con una lista vuota "NOT IN ()" non sarebbe SQL valido: si passa un id che non esiste.
        deleteInBoxExcept(minLon, minLat, maxLon, maxLat, entities.map { it.id }.ifEmpty { listOf("") })
        upsert(entities)
        deleteEtags()
    }

    /** Salva un impianto con l'ETag della sua risposta, o senza se [etag] è null. */
    @Transaction
    open suspend fun save(entity: SkiResortEntity, etag: String?) {
        upsert(listOf(entity))
        if (etag == null) deleteEtag(etagKey(entity.id)) else saveEtag(CatalogEtagEntity(etagKey(entity.id), etag))
    }

    /** Cancella l'impianto [id] e il suo ETag. */
    @Transaction
    open suspend fun forget(id: String) {
        delete(id)
        deleteEtag(etagKey(id))
    }

    @Query("SELECT etag FROM catalog_etag WHERE `key` = :key")
    abstract suspend fun etagOf(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun saveEtag(entity: CatalogEtagEntity)

    @Query("DELETE FROM catalog_etag WHERE `key` = :key")
    protected abstract suspend fun deleteEtag(key: String)

    @Query("DELETE FROM catalog_etag WHERE `key` LIKE 'ski/%'")
    protected abstract suspend fun deleteEtags()

    companion object {
        /** Chiave dell'ETag dell'impianto [id]. */
        fun etagKey(id: String) = "ski/$id"
    }
}
