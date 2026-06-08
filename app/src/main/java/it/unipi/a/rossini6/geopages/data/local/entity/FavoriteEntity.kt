package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "favorites",
    indices = [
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
