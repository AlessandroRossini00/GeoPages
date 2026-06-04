package it.unipi.a.rossini6.geopages.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import it.unipi.a.rossini6.geopages.data.local.entity.CommentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CommentDao {
    @Query("SELECT * FROM comments WHERE pageId = :pageId ORDER BY createdAt ASC")
    fun observeByPageId(pageId: String): Flow<List<CommentEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(comment: CommentEntity)

    @Upsert
    suspend fun upsertAll(comments: List<CommentEntity>)
}
