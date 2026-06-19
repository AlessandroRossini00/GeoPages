package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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
/**
 * Entity Room per favorite: descrive colonne, chiavi e indici locali.
 */
data class FavoriteEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val pageId: String,
    val createdAt: Long,
    val isDeleted: Boolean,
    val syncStatus: String,
)
