package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.local.dao.CommentDao
import it.unipi.a.rossini6.geopages.data.local.dao.DiaryDao
import it.unipi.a.rossini6.geopages.data.local.dao.DiaryPageDao
import it.unipi.a.rossini6.geopages.data.local.dao.FavoriteDao
import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toEntity
import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.Favorite
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LocalDiaryRepository(
    private val diaryDao: DiaryDao,
    private val diaryPageDao: DiaryPageDao,
    private val commentDao: CommentDao,
    private val favoriteDao: FavoriteDao,
) : DiaryRepository {
    override fun getDiaries(): Flow<List<Diary>> =
        diaryDao.observeAll().map { diaries -> diaries.map { it.toDomain() } }

    override suspend fun refreshDiaries() = Unit

    suspend fun upsertDiariesFromRemote(diaries: List<Diary>) {
        diaryDao.upsertAll(diaries.map { it.toEntity() })
    }

    override suspend fun getDiaryById(id: String): Diary? =
        diaryDao.getById(id)?.toDomain()

    override suspend fun createDiary(diary: Diary) {
        diaryDao.insert(diary.toEntity())
    }

    override fun getDiaryPages(diaryId: String): Flow<List<DiaryPage>> =
        diaryPageDao.observeByDiaryId(diaryId).map { pages -> pages.map { it.toDomain() } }

    override suspend fun refreshDiaryPages(diaryId: String) = Unit

    suspend fun upsertDiaryPagesFromRemote(pages: List<DiaryPage>) {
        diaryPageDao.upsertAll(pages.map { it.toEntity() })
    }

    override suspend fun getPageById(id: String): DiaryPage? =
        diaryPageDao.getById(id)?.toDomain()

    override suspend fun addPage(page: DiaryPage) {
        diaryPageDao.insert(page.toEntity())
    }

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
        commentDao.upsertAll(comments.map { it.toEntity() })
    }

    override suspend fun addComment(comment: Comment) {
        commentDao.insert(comment.toEntity())
    }

    override suspend fun toggleFavorite(userId: String, pageId: String): Boolean {
        val existingFavorite = favoriteDao.getByUserAndPage(userId = userId, pageId = pageId)
        return if (existingFavorite == null) {
            favoriteDao.insert(
                Favorite(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    pageId = pageId,
                    createdAt = System.currentTimeMillis(),
                ).toEntity(),
            )
            true
        } else {
            favoriteDao.deleteByUserAndPage(userId = userId, pageId = pageId)
            false
        }
    }

    override fun getFavoritePages(userId: String): Flow<List<DiaryPage>> =
        favoriteDao.observeFavoritePages(userId).map { pages -> pages.map { it.toDomain() } }

    override suspend fun refreshFavoritePages(userId: String) = Unit

    fun getFavorites(userId: String): Flow<List<Favorite>> =
        favoriteDao.observeByUser(userId).map { favorites -> favorites.map { it.toDomain() } }

    suspend fun upsertFavoritesFromRemote(favorites: List<Favorite>) {
        favoriteDao.upsertAll(favorites.map { it.toEntity() })
    }
}
