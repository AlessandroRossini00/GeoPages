package it.unipi.a.rossini6.geopages.data.sync

import android.util.Log
import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository
import it.unipi.a.rossini6.geopages.data.repository.RemoteDiaryRepository

class PendingSyncManager(
    private val localRepository: LocalDiaryRepository,
    private val remoteRepository: RemoteDiaryRepository,
    private val ensureAuthenticatedSession: suspend () -> Boolean = { true },
) {
    suspend fun syncPendingData() {
        if (!ensureAuthenticatedSession()) {
            error("Sessione Supabase non disponibile: sincronizzazione rimandata.")
        }

        var hasFailure = false
        if (!syncDiaries()) hasFailure = true
        if (!syncPages()) hasFailure = true
        if (!syncComments()) hasFailure = true
        if (!syncFavoriteUploads()) hasFailure = true
        if (!syncFavoriteDeletes()) hasFailure = true

        if (hasFailure) {
            error("Sincronizzazione parziale: alcuni elementi verranno ritentati.")
        }
    }

    private suspend fun syncDiaries(): Boolean {
        var didSucceed = true
        localRepository.getPendingDiaries().forEach { diary ->
            runCatching {
                val syncedDiary = remoteRepository.upsertDiary(diary)
                localRepository.markDiarySynced(syncedDiary)
            }.onFailure { error ->
                didSucceed = false
                Log.e(TAG, "Failed to sync diary ${diary.id}", error)
            }
        }
        return didSucceed
    }

    private suspend fun syncPages(): Boolean {
        var didSucceed = true
        localRepository.getPendingPages().forEach { page ->
            runCatching {
                val syncedPage = remoteRepository.upsertPage(page)
                localRepository.markPageSynced(syncedPage)
            }.onFailure { error ->
                didSucceed = false
                Log.e(TAG, "Failed to sync page ${page.id}", error)
            }
        }
        return didSucceed
    }

    private suspend fun syncComments(): Boolean {
        var didSucceed = true
        localRepository.getPendingComments().forEach { comment ->
            runCatching {
                remoteRepository.upsertComment(comment)
                localRepository.markCommentSynced(comment.id)
            }.onFailure { error ->
                didSucceed = false
                Log.e(TAG, "Failed to sync comment ${comment.id}", error)
            }
        }
        return didSucceed
    }

    private suspend fun syncFavoriteUploads(): Boolean {
        var didSucceed = true
        localRepository.getPendingFavoriteUploads().forEach { favorite ->
            runCatching {
                remoteRepository.upsertFavorite(favorite)
                localRepository.markFavoriteSynced(favorite.id)
            }.onFailure { error ->
                didSucceed = false
                Log.e(TAG, "Failed to sync favorite upload ${favorite.id}", error)
            }
        }
        return didSucceed
    }

    private suspend fun syncFavoriteDeletes(): Boolean {
        var didSucceed = true
        localRepository.getPendingFavoriteDeletes().forEach { favorite ->
            runCatching {
                remoteRepository.deleteFavorite(
                    userId = favorite.userId,
                    pageId = favorite.pageId,
                )
                localRepository.hardDeleteFavorite(
                    userId = favorite.userId,
                    pageId = favorite.pageId,
                )
            }.onFailure { error ->
                didSucceed = false
                Log.e(TAG, "Failed to sync favorite delete ${favorite.id}", error)
            }
        }
        return didSucceed
    }

    private companion object {
        const val TAG = "PendingSyncManager"
    }
}
