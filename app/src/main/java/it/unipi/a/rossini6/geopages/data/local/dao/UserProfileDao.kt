package it.unipi.a.rossini6.geopages.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import it.unipi.a.rossini6.geopages.data.local.entity.UserProfileEntity

@Dao
/**
 * DAO Room per user profile: espone query sospendibili e Flow osservabili.
 */
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles ORDER BY createdAt DESC LIMIT 1")
    suspend fun getCurrentUser(): UserProfileEntity?

    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): UserProfileEntity?

    @Query("SELECT * FROM user_profiles WHERE lower(username) = lower(:username) LIMIT 1")
    suspend fun getByUsername(username: String): UserProfileEntity?

    @Query("DELETE FROM user_profiles WHERE lower(username) = lower(:username) AND id != :currentUserId")
    suspend fun deleteByUsernameExcept(username: String, currentUserId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(userProfile: UserProfileEntity)
}
