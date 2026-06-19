package it.unipi.a.rossini6.geopages.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import it.unipi.a.rossini6.geopages.data.local.entity.DiaryEntity
import kotlinx.coroutines.flow.Flow

@Dao
/**
 * DAO Room per diary: espone query sospendibili e Flow osservabili.
 */
interface DiaryDao {
    @Query("SELECT * FROM diaries ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DiaryEntity>>

    @Query("SELECT * FROM diaries WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DiaryEntity?

    @Query("SELECT * FROM diaries WHERE syncStatus = :syncStatus ORDER BY createdAt ASC")
    suspend fun getBySyncStatus(syncStatus: String): List<DiaryEntity>

    @Query("SELECT * FROM diaries ORDER BY createdAt DESC")
    suspend fun getAll(): List<DiaryEntity>

    @Query("SELECT COUNT(*) FROM diaries WHERE syncStatus != :syncedStatus")
    fun observePendingSyncCount(syncedStatus: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(diary: DiaryEntity)

    @Upsert
    suspend fun upsertAll(diaries: List<DiaryEntity>)

    @Query("UPDATE diaries SET syncStatus = :syncStatus WHERE id = :id")
    suspend fun updateSyncStatus(id: String, syncStatus: String)

}
