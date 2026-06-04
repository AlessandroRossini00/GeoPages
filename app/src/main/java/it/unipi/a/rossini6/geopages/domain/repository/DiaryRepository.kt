package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import kotlinx.coroutines.flow.Flow

interface DiaryRepository {
    fun getDiaries(): Flow<List<Diary>>

    suspend fun refreshDiaries()

    suspend fun getDiaryById(id: String): Diary?

    suspend fun createDiary(diary: Diary)

    fun getDiaryPages(diaryId: String): Flow<List<DiaryPage>>

    suspend fun refreshDiaryPages(diaryId: String)

    suspend fun getPageById(id: String): DiaryPage?

    suspend fun addPage(page: DiaryPage)

    suspend fun hasUserWrittenOnDate(
        diaryId: String,
        authorId: String,
        pageDate: String,
    ): Boolean

    fun getPageComments(pageId: String): Flow<List<Comment>>

    suspend fun refreshPageComments(pageId: String)

    suspend fun addComment(comment: Comment)

    suspend fun toggleFavorite(userId: String, pageId: String): Boolean

    fun getFavoritePages(userId: String): Flow<List<DiaryPage>>

    suspend fun refreshFavoritePages(userId: String)
}
