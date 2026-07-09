package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Rappresentazione Room di un commento associato a una pagina.
 *
 * La foreign key verso `diary_pages` impedisce commenti orfani nella cache locale. Il
 * `syncStatus` resta qui, non nel dominio, perché descrive il lavoro ancora da fare verso
 * Supabase e non il contenuto del commento.
 *
 * @property id identificativo stabile generato dall'app prima della sincronizzazione
 * @property pageId pagina a cui appartiene il commento
 * @property authorId utente autore del commento
 * @property text contenuto testuale pubblicato dall'utente
 * @property createdAt timestamp di creazione usato per ordinamenti e riconciliazione
 * @property syncStatus stato operativo usato dal repository per la sincronizzazione offline-first
 * @sideEffects nessuno
 * @threadSafety immutabile; sicura da condividere tra coroutine dopo la creazione
 */
@Entity(
    tableName = "comments",
    foreignKeys = [
        ForeignKey(
            entity = DiaryPageEntity::class,
            parentColumns = ["id"],
            childColumns = ["pageId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["pageId"]),
        Index(value = ["authorId"]),
    ],
)
data class CommentEntity(
    @PrimaryKey val id: String,
    val pageId: String,
    val authorId: String,
    val text: String,
    val createdAt: Long,
    val syncStatus: String,
)
