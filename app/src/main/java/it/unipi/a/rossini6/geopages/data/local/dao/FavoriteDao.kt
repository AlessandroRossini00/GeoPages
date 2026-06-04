package it.unipi.a.rossini6.geopages.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import it.unipi.a.rossini6.geopages.data.local.entity.DiaryPageEntity
import it.unipi.a.rossini6.geopages.data.local.entity.FavoriteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites WHERE userId = :userId AND pageId = :pageId LIMIT 1")
    suspend fun getByUserAndPage(userId: String, pageId: String): FavoriteEntity?

    @Query("SELECT * FROM favorites WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeByUser(userId: String): Flow<List<FavoriteEntity>>

    @Transaction
    @Query(
        """
        SELECT diary_pages.* FROM diary_pages
        INNER JOIN favorites ON favorites.pageId = diary_pages.id
        WHERE favorites.userId = :userId
        ORDER BY favorites.createdAt DESC
        """,
    )
    fun observeFavoritePages(userId: String): Flow<List<DiaryPageEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(favorite: FavoriteEntity)

    @Upsert
    suspend fun upsertAll(favorites: List<FavoriteEntity>)

    @Query("DELETE FROM favorites WHERE userId = :userId AND pageId = :pageId")
    suspend fun deleteByUserAndPage(userId: String, pageId: String)
}
