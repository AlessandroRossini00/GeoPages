package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "comments",
    indices = [
        Index(value = ["pageId"]),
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
