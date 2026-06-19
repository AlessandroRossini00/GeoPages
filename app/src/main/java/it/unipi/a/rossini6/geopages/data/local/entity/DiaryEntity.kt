package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "diaries",
    indices = [
        Index(value = ["createdBy"]),
    ],
)
/**
 * Entity Room per diary: descrive colonne, chiavi e indici locali.
 */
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
