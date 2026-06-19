package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "user_profiles",
    indices = [
        Index(value = ["username"], unique = true),
    ],
)
/**
 * Entity Room per user profile: descrive colonne, chiavi e indici locali.
 */
data class UserProfileEntity(
    @PrimaryKey val id: String,
    val username: String,
    val fullName: String?,
    val birthDate: String?,
    val avatarUri: String?,
    val createdAt: Long,
)
