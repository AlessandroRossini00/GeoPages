package it.unipi.a.rossini6.geopages.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import it.unipi.a.rossini6.geopages.data.local.entity.CommentEntity
import kotlinx.coroutines.flow.Flow

@Dao
/**
 * DAO Room per comment: espone query sospendibili e Flow osservabili.
 */
interface CommentDao {
    @Query("SELECT * FROM comments WHERE pageId = :pageId ORDER BY createdAt ASC")
    fun observeByPageId(pageId: String): Flow<List<CommentEntity>>

    @Query("SELECT * FROM comments WHERE syncStatus = :syncStatus ORDER BY createdAt ASC")
    suspend fun getBySyncStatus(syncStatus: String): List<CommentEntity>

    @Query("SELECT COUNT(*) FROM comments WHERE syncStatus != :syncedStatus")
    fun observePendingSyncCount(syncedStatus: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(comment: CommentEntity)

    @Upsert
    suspend fun upsertAll(comments: List<CommentEntity>)

    @Query("UPDATE comments SET syncStatus = :syncStatus WHERE id = :id")
    suspend fun updateSyncStatus(id: String, syncStatus: String)
}
