package it.unipi.a.rossini6.geopages.data.sync

import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository
import it.unipi.a.rossini6.geopages.data.repository.RemoteDiaryRepository

class PendingSyncManager(
    private val localRepository: LocalDiaryRepository,
    private val remoteRepository: RemoteDiaryRepository,
    private val ensureAuthenticatedSession: suspend () -> Boolean = { true },
) {
    suspend fun syncPendingData() {
        if (!ensureAuthenticatedSession()) return

        syncDiaries()
        syncPages()
        syncComments()
        syncFavoriteUploads()
        syncFavoriteDeletes()
    }

    private suspend fun syncDiaries() {
        localRepository.getPendingDiaries().forEach { diary ->
            remoteRepository.upsertDiary(diary)
            localRepository.markDiarySynced(diary.id)
        }
    }

    private suspend fun syncPages() {
        localRepository.getPendingPages().forEach { page ->
            remoteRepository.upsertPage(page)
            localRepository.markPageSynced(page.id)
        }
    }

    private suspend fun syncComments() {
        localRepository.getPendingComments().forEach { comment ->
            remoteRepository.upsertComment(comment)
            localRepository.markCommentSynced(comment.id)
        }
    }

    private suspend fun syncFavoriteUploads() {
        localRepository.getPendingFavoriteUploads().forEach { favorite ->
            remoteRepository.upsertFavorite(favorite)
            localRepository.markFavoriteSynced(favorite.id)
        }
    }

    private suspend fun syncFavoriteDeletes() {
        localRepository.getPendingFavoriteDeletes().forEach { favorite ->
            remoteRepository.deleteFavorite(
                userId = favorite.userId,
                pageId = favorite.pageId,
            )
            localRepository.hardDeleteFavorite(
                userId = favorite.userId,
                pageId = favorite.pageId,
            )
        }
    }
}
