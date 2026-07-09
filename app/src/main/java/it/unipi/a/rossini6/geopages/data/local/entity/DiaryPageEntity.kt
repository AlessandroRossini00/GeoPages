package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Rappresentazione Room di una pagina nella timeline di un diario.
 *
 * La foreign key verso `diaries` mantiene la cache locale coerente: se un diario viene
 * rimosso, le sue pagine non restano orfane. L'indice unico su diario, autore e data applica
 * anche a livello locale la regola "una pagina al giorno per utente e diario".
 *
 * @property id identificativo stabile generato dall'app prima della sincronizzazione
 * @property diaryId diario padre a cui appartiene la pagina
 * @property authorId utente autore del contributo
 * @property pageDate data normalizzata usata dalla regola "una pagina al giorno"
 * @property text contenuto testuale della pagina
 * @property imageUri riferimento opzionale all'immagine gestito dal layer media/storage
 * @property audioUri riferimento opzionale all'audio gestito dal layer media/storage
 * @property createdAt timestamp di creazione usato per ordinamenti e riconciliazione
 * @property syncStatus stato operativo usato dal repository per la sincronizzazione offline-first
 * @sideEffects nessuno
 * @threadSafety immutabile; sicura da condividere tra coroutine dopo la creazione
 */
@Entity(
    tableName = "diary_pages",
    foreignKeys = [
        ForeignKey(
            entity = DiaryEntity::class,
            parentColumns = ["id"],
            childColumns = ["diaryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["diaryId"]),
        Index(value = ["authorId"]),
        Index(value = ["diaryId", "authorId", "pageDate"], unique = true),
    ],
)
data class DiaryPageEntity(
    @PrimaryKey val id: String,
    val diaryId: String,
    val authorId: String,
    val pageDate: String,
    val text: String,
    val imageUri: String?,
    val audioUri: String?,
    val createdAt: Long,
    val syncStatus: String,
)
