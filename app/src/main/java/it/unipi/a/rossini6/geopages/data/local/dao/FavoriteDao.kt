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
/**
 * DAO Room per favorite: espone query sospendibili e Flow osservabili.
 */
interface FavoriteDao {
    @Query("SELECT * FROM favorites WHERE userId = :userId AND pageId = :pageId LIMIT 1")
    suspend fun getByUserAndPage(userId: String, pageId: String): FavoriteEntity?

    @Query("SELECT * FROM favorites WHERE userId = :userId AND isDeleted = 0 ORDER BY createdAt DESC")
    fun observeByUser(userId: String): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE syncStatus = :syncStatus ORDER BY createdAt ASC")
    suspend fun getBySyncStatus(syncStatus: String): List<FavoriteEntity>

    @Query("SELECT COUNT(*) FROM favorites WHERE syncStatus != :syncedStatus")
    fun observePendingSyncCount(syncedStatus: String): Flow<Int>

    @Transaction
    @Query(
        """
        SELECT diary_pages.* FROM diary_pages
        INNER JOIN favorites ON favorites.pageId = diary_pages.id
        WHERE favorites.userId = :userId AND favorites.isDeleted = 0
        ORDER BY favorites.createdAt DESC
        """,
    )
    fun observeFavoritePages(userId: String): Flow<List<DiaryPageEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(favorite: FavoriteEntity)

    @Upsert
    suspend fun upsertAll(favorites: List<FavoriteEntity>)

    @Transaction
    suspend fun replaceSyncedActiveFromRemote(
        userId: String,
        favorites: List<FavoriteEntity>,
        remotePageIds: List<String>,
        syncedStatus: String,
    ) {
        upsertAll(favorites)

        if (remotePageIds.isEmpty()) {
            deleteAllSyncedActiveByUser(
                userId = userId,
                syncedStatus = syncedStatus,
            )
        } else {
            deleteSyncedActiveMissingFromRemote(
                userId = userId,
                remotePageIds = remotePageIds,
                syncedStatus = syncedStatus,
            )
        }
    }

    @Query(
        """
        DELETE FROM favorites
        WHERE userId = :userId
        AND syncStatus = :syncedStatus
        AND isDeleted = 0
        AND pageId NOT IN (:remotePageIds)
        """,
    )
    suspend fun deleteSyncedActiveMissingFromRemote(
        userId: String,
        remotePageIds: List<String>,
        syncedStatus: String,
    )

    @Query(
        """
        DELETE FROM favorites
        WHERE userId = :userId
        AND syncStatus = :syncedStatus
        AND isDeleted = 0
        """,
    )
    suspend fun deleteAllSyncedActiveByUser(
        userId: String,
        syncedStatus: String,
    )

    @Query(
        """
        UPDATE favorites
        SET isDeleted = 1, syncStatus = :syncStatus
        WHERE userId = :userId AND pageId = :pageId
        """,
    )
    suspend fun markDeletedByUserAndPage(userId: String, pageId: String, syncStatus: String)

    @Query("DELETE FROM favorites WHERE userId = :userId AND pageId = :pageId")
    suspend fun hardDeleteByUserAndPage(userId: String, pageId: String)

    @Query("UPDATE favorites SET syncStatus = :syncStatus WHERE id = :id")
    suspend fun updateSyncStatus(id: String, syncStatus: String)
}
