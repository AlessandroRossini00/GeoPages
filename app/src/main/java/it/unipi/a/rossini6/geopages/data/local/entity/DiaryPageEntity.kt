package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "diary_pages",
    indices = [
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
