package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.local.dao.CommentDao
import it.unipi.a.rossini6.geopages.data.local.dao.DiaryDao
import it.unipi.a.rossini6.geopages.data.local.dao.DiaryPageDao
import it.unipi.a.rossini6.geopages.data.local.dao.FavoriteDao
import it.unipi.a.rossini6.geopages.data.local.SyncStatus
import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toEntity
import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.Favorite
import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
/**
 * Repository che coordina sorgenti locali/remoto e implementa il contratto del dominio.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
class LocalDiaryRepository(
    private val diaryDao: DiaryDao,
    private val diaryPageDao: DiaryPageDao,
    private val commentDao: CommentDao,
    private val favoriteDao: FavoriteDao,
) : DiaryRepository,
    DiaryPageRepository,
    CommentRepository,
    FavoriteRepository {
    override fun getDiaries(): Flow<List<Diary>> =
        diaryDao.observeAll().map { diaries -> diaries.map { it.toDomain() } }

    override fun observePendingSyncCount(): Flow<Int> =
        combine(
            diaryDao.observePendingSyncCount(SyncStatus.SYNCED.name),
            diaryPageDao.observePendingSyncCount(SyncStatus.SYNCED.name),
            commentDao.observePendingSyncCount(SyncStatus.SYNCED.name),
            favoriteDao.observePendingSyncCount(SyncStatus.SYNCED.name),
        ) { diaryCount, pageCount, commentCount, favoriteCount ->
            diaryCount + pageCount + commentCount + favoriteCount
        }

    override suspend fun refreshDiaries() = Unit

    override suspend fun refreshNearbyDiaries(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
    ) = Unit

    suspend fun upsertDiariesFromRemote(diaries: List<Diary>) {
        diaryDao.upsertAll(diaries.map { it.toEntity(SyncStatus.SYNCED) })
    }

    override suspend fun getDiaryById(id: String): Diary? =
        diaryDao.getById(id)?.toDomain()

    override suspend fun createDiary(diary: Diary) {
        diaryDao.insert(diary.toEntity(SyncStatus.PENDING_UPLOAD))
    }

    suspend fun markDiarySynced(id: String) {
        diaryDao.updateSyncStatus(id = id, syncStatus = SyncStatus.SYNCED.name)
    }

    suspend fun markDiarySynced(diary: Diary) {
        diaryDao.upsertAll(listOf(diary.toEntity(SyncStatus.SYNCED)))
    }

    suspend fun getPendingDiaries(): List<Diary> =
        diaryDao.getBySyncStatus(SyncStatus.PENDING_UPLOAD.name).map { it.toDomain() }

    suspend fun getLocalDiaries(): List<Diary> =
        diaryDao.getAll().map { it.toDomain() }

    override fun getDiaryPages(diaryId: String): Flow<List<DiaryPage>> =
        diaryPageDao.observeByDiaryId(diaryId).map { pages -> pages.map { it.toDomain() } }

    override suspend fun refreshDiaryPages(diaryId: String) = Unit

    suspend fun upsertDiaryPagesFromRemote(pages: List<DiaryPage>) {
        diaryPageDao.upsertAll(pages.map { it.toEntity(SyncStatus.SYNCED) })
    }

    override suspend fun getPageById(id: String): DiaryPage? =
        diaryPageDao.getById(id)?.toDomain()

    override suspend fun addPage(page: DiaryPage) {
        diaryPageDao.insert(page.toEntity(SyncStatus.PENDING_UPLOAD))
    }

    suspend fun markPageSynced(id: String) {
        diaryPageDao.updateSyncStatus(id = id, syncStatus = SyncStatus.SYNCED.name)
    }

    suspend fun markPageSynced(page: DiaryPage) {
        diaryPageDao.upsertAll(listOf(page.toEntity(SyncStatus.SYNCED)))
    }

    suspend fun getPendingPages(): List<DiaryPage> =
        diaryPageDao.getBySyncStatus(SyncStatus.PENDING_UPLOAD.name).map { it.toDomain() }

    override suspend fun hasUserWrittenOnDate(
        diaryId: String,
        authorId: String,
        pageDate: String,
    ): Boolean =
        diaryPageDao.existsByDiaryAuthorAndDate(
            diaryId = diaryId,
            authorId = authorId,
            pageDate = pageDate,
        )

    override fun getPageComments(pageId: String): Flow<List<Comment>> =
        commentDao.observeByPageId(pageId).map { comments -> comments.map { it.toDomain() } }

    override suspend fun refreshPageComments(pageId: String) = Unit

    suspend fun upsertCommentsFromRemote(comments: List<Comment>) {
        commentDao.upsertAll(comments.map { it.toEntity(SyncStatus.SYNCED) })
    }

    override suspend fun addComment(comment: Comment) {
        commentDao.insert(comment.toEntity(SyncStatus.PENDING_UPLOAD))
    }

    suspend fun markCommentSynced(id: String) {
        commentDao.updateSyncStatus(id = id, syncStatus = SyncStatus.SYNCED.name)
    }

    suspend fun getPendingComments(): List<Comment> =
        commentDao.getBySyncStatus(SyncStatus.PENDING_UPLOAD.name).map { it.toDomain() }

    override suspend fun toggleFavorite(userId: String, pageId: String): Boolean {
        val existingFavorite = favoriteDao.getByUserAndPage(userId = userId, pageId = pageId)
        return if (existingFavorite == null || existingFavorite.isDeleted) {
            val favorite = Favorite(
                id = existingFavorite?.id ?: UUID.randomUUID().toString(),
                userId = userId,
                pageId = pageId,
                createdAt = existingFavorite?.createdAt ?: System.currentTimeMillis(),
            )
            favoriteDao.upsertAll(
                listOf(
                    favorite.toEntity(
                        syncStatus = SyncStatus.PENDING_UPLOAD,
                        isDeleted = false,
                    ),
                ),
            )
            true
        } else {
            favoriteDao.markDeletedByUserAndPage(
                userId = userId,
                pageId = pageId,
                syncStatus = SyncStatus.PENDING_DELETE.name,
            )
            false
        }
    }

    override fun getFavoritePages(userId: String): Flow<List<DiaryPage>> =
        favoriteDao.observeFavoritePages(userId).map { pages -> pages.map { it.toDomain() } }

    override suspend fun refreshFavoritePages(userId: String) = Unit

    fun getFavorites(userId: String): Flow<List<Favorite>> =
        favoriteDao.observeByUser(userId).map { favorites -> favorites.map { it.toDomain() } }

    suspend fun upsertFavoritesFromRemote(favorites: List<Favorite>) {
        favoriteDao.upsertAll(favorites.map { it.toEntity(SyncStatus.SYNCED) })
    }

    suspend fun replaceSyncedFavoritesFromRemote(userId: String, favorites: List<Favorite>) {
        favoriteDao.replaceSyncedActiveFromRemote(
            userId = userId,
            favorites = favorites.map { it.toEntity(SyncStatus.SYNCED) },
            remotePageIds = favorites.map { favorite -> favorite.pageId },
            syncedStatus = SyncStatus.SYNCED.name,
        )
    }

    suspend fun markFavoriteSynced(id: String) {
        favoriteDao.updateSyncStatus(id = id, syncStatus = SyncStatus.SYNCED.name)
    }

    suspend fun hardDeleteFavorite(userId: String, pageId: String) {
        favoriteDao.hardDeleteByUserAndPage(userId = userId, pageId = pageId)
    }

    suspend fun getPendingFavoriteUploads(): List<Favorite> =
        favoriteDao.getBySyncStatus(SyncStatus.PENDING_UPLOAD.name).map { it.toDomain() }

    suspend fun getPendingFavoriteDeletes(): List<Favorite> =
        favoriteDao.getBySyncStatus(SyncStatus.PENDING_DELETE.name).map { it.toDomain() }
}
