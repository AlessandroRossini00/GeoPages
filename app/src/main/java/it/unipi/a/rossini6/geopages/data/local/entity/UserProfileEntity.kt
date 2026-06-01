package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: String,
    val username: String,
    val avatarUri: String?,
    val createdAt: Long,
)
