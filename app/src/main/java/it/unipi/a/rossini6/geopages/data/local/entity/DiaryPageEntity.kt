package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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
/**
 * Entity Room per diary page: descrive colonne, chiavi e indici locali.
 */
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
