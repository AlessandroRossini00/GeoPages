package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Rappresentazione Room della relazione "pagina salvata nei preferiti".
 *
 * Il vincolo unico su `userId` e `pageId` impedisce duplicati locali della stessa relazione.
 * `isDeleted` consente la cancellazione differita: quando l'utente rimuove un preferito
 * offline, Room conserva il record come promemoria finché Supabase non conferma la delete.
 *
 * @property id identificativo stabile della relazione preferito
 * @property userId utente proprietario del preferito
 * @property pageId pagina salvata tra i preferiti
 * @property createdAt timestamp di creazione usato per ordinamenti e riconciliazione
 * @property isDeleted indica una rimozione locale ancora da sincronizzare con Supabase
 * @property syncStatus stato operativo usato dal repository per la sincronizzazione offline-first
 * @sideEffects nessuno
 * @threadSafety immutabile; sicura da condividere tra coroutine dopo la creazione
 */
@Entity(
    tableName = "favorites",
    foreignKeys = [
        ForeignKey(
            entity = DiaryPageEntity::class,
            parentColumns = ["id"],
            childColumns = ["pageId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["userId"]),
        Index(value = ["pageId"]),
        Index(value = ["userId", "pageId"], unique = true),
    ],
)
data class FavoriteEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val pageId: String,
    val createdAt: Long,
    val isDeleted: Boolean,
    val syncStatus: String,
)
