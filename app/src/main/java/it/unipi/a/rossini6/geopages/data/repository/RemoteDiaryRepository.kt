package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toDto
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseCommentService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseDiaryService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseFavoriteService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabasePageService
import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.Favorite

class RemoteDiaryRepository(
    private val diaryService: SupabaseDiaryService,
    private val pageService: SupabasePageService,
    private val commentService: SupabaseCommentService,
    private val favoriteService: SupabaseFavoriteService,
) {
    suspend fun getDiaries(): List<Diary> =
        diaryService.getDiaries().map { diary -> diary.toDomain() }

    suspend fun getDiaryById(id: String): Diary? =
        diaryService.getDiaryById(id)?.toDomain()

    suspend fun upsertDiary(diary: Diary) {
        diaryService.upsertDiary(diary.toDto())
    }

    suspend fun getDiaryPages(diaryId: String): List<DiaryPage> =
        pageService.getPagesByDiaryId(diaryId).map { page -> page.toDomain() }

    suspend fun getPageById(id: String): DiaryPage? =
        pageService.getPageById(id)?.toDomain()

    suspend fun upsertPage(page: DiaryPage) {
        pageService.upsertPage(page.toDto())
    }

    suspend fun getPageComments(pageId: String): List<Comment> =
        commentService.getCommentsByPageId(pageId).map { comment -> comment.toDomain() }

    suspend fun upsertComment(comment: Comment) {
        commentService.upsertComment(comment.toDto())
    }

    suspend fun getFavorites(userId: String): List<Favorite> =
        favoriteService.getFavoritesByUserId(userId).map { favorite -> favorite.toDomain() }

    suspend fun upsertFavorite(favorite: Favorite) {
        favoriteService.upsertFavorite(favorite.toDto())
    }

    suspend fun deleteFavorite(userId: String, pageId: String) {
        favoriteService.deleteFavorite(userId = userId, pageId = pageId)
    }
}
