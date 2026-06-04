package it.unipi.a.rossini6.geopages.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import it.unipi.a.rossini6.geopages.data.local.entity.DiaryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DiaryDao {
    @Query("SELECT * FROM diaries ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DiaryEntity>>

    @Query("SELECT * FROM diaries WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DiaryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(diary: DiaryEntity)

    @Upsert
    suspend fun upsertAll(diaries: List<DiaryEntity>)
}
