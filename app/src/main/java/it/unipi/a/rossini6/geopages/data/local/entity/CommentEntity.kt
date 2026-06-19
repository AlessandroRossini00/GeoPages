package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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
/**
 * Entity Room per comment: descrive colonne, chiavi e indici locali.
 */
data class CommentEntity(
    @PrimaryKey val id: String,
    val pageId: String,
    val authorId: String,
    val text: String,
    val createdAt: Long,
    val syncStatus: String,
)
