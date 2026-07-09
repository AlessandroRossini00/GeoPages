package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Rappresentazione Room di un diario geolocalizzato.
 *
 * Il diario è il contenitore pubblico associato a un luogo reale. La cache locale conserva
 * anche `syncStatus`, perché il repository deve sapere se il record è già confermato da
 * Supabase o deve essere caricato quando torna la rete.
 *
 * @property id identificativo stabile generato dall'app prima della sincronizzazione
 * @property createdBy utente che ha creato il diario
 * @property coverImageUri URI o URL della copertina gestito dal layer media/storage
 * @property latitude latitudine del luogo associato al diario
 * @property longitude longitudine del luogo associato al diario
 * @property address indirizzo opzionale usato come descrizione, non come fonte delle regole geografiche
 * @property createdAt timestamp di creazione usato per ordinamenti e riconciliazione
 * @property syncStatus stato operativo usato dal repository per la sincronizzazione offline-first
 * @sideEffects nessuno
 * @threadSafety immutabile; sicura da condividere tra coroutine dopo la creazione
 */
@Entity(
    tableName = "diaries",
    indices = [
        Index(value = ["createdBy"]),
    ],
)
data class DiaryEntity(
    @PrimaryKey val id: String,
    val createdBy: String,
    val coverImageUri: String,
    val latitude: Double,
    val longitude: Double,
    val address: String?,
    val createdAt: Long,
    val syncStatus: String,
)
