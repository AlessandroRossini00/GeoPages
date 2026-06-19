package it.unipi.a.rossini6.geopages.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import it.unipi.a.rossini6.geopages.data.local.entity.DiaryPageEntity
import kotlinx.coroutines.flow.Flow

@Dao
/**
 * DAO Room per diary page: espone query sospendibili e Flow osservabili.
 */
interface DiaryPageDao {
    @Query("SELECT * FROM diary_pages WHERE diaryId = :diaryId ORDER BY createdAt ASC")
    fun observeByDiaryId(diaryId: String): Flow<List<DiaryPageEntity>>

    @Query("SELECT * FROM diary_pages WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DiaryPageEntity?

    @Query("SELECT * FROM diary_pages WHERE syncStatus = :syncStatus ORDER BY createdAt ASC")
    suspend fun getBySyncStatus(syncStatus: String): List<DiaryPageEntity>

    @Query("SELECT COUNT(*) FROM diary_pages WHERE syncStatus != :syncedStatus")
    fun observePendingSyncCount(syncedStatus: String): Flow<Int>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM diary_pages
            WHERE diaryId = :diaryId AND authorId = :authorId AND pageDate = :pageDate
        )
        """,
    )
    suspend fun existsByDiaryAuthorAndDate(diaryId: String, authorId: String, pageDate: String): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(page: DiaryPageEntity)

    @Upsert
    suspend fun upsertAll(pages: List<DiaryPageEntity>)

    @Query("UPDATE diary_pages SET syncStatus = :syncStatus WHERE id = :id")
    suspend fun updateSyncStatus(id: String, syncStatus: String)
}
