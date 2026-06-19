package it.unipi.a.rossini6.geopages.data.repository

import android.util.Log
import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.Favorite
import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
/**
 * Repository che coordina sorgenti locali/remoto e implementa il contratto del dominio.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
class OfflineFirstDiaryRepository(
    private val localRepository: LocalDiaryRepository,
    private val remoteRepository: RemoteDiaryRepository,
    private val requestSync: () -> Unit = {},
) : DiaryRepository,
    DiaryPageRepository,
    CommentRepository,
    FavoriteRepository {
    override fun getDiaries(): Flow<List<Diary>> =
        localRepository.getDiaries()

    override fun observePendingSyncCount(): Flow<Int> =
        localRepository.observePendingSyncCount()

    override suspend fun refreshDiaries() {
        refreshBestEffort("diaries") {
            val diaries = remoteRepository.getDiaries()
            localRepository.upsertDiariesFromRemote(diaries)
        }
    }

    override suspend fun refreshNearbyDiaries(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
    ) {
        refreshBestEffort("nearby diaries") {
            val diaries = remoteRepository.getNearbyDiaries(
                latitude = latitude,
                longitude = longitude,
                radiusMeters = radiusMeters,
            )
            localRepository.upsertDiariesFromRemote(diaries)
        }
    }

    override suspend fun getDiaryById(id: String): Diary? {
        val localDiary = localRepository.getDiaryById(id)
        if (localDiary != null) return localDiary

        // Fallback remoto solo se il dato non e ancora in Room. La UI resta
        // local-first e non aspetta il network quando il dato locale esiste.
        return runCatching {
            remoteRepository.getDiaryById(id)
        }.getOrNull()?.also { remoteDiary ->
            localRepository.upsertDiariesFromRemote(listOf(remoteDiary))
        }
    }

    override suspend fun createDiary(diary: Diary) {
        // Prima salva in Room: l utente vede subito il dato anche offline.
        localRepository.createDiary(diary)
        runCatching {
            remoteRepository.upsertDiary(diary)
        }.onSuccess { syncedDiary ->
            // Dopo upload/sync aggiorniamo anche eventuali URI media normalizzati.
            localRepository.markDiarySynced(syncedDiary)
        }.onFailure {
            // Non falliamo l azione utente: scheduliamo un retry con WorkManager.
            requestSync()
        }
    }

    override fun getDiaryPages(diaryId: String): Flow<List<DiaryPage>> =
        localRepository.getDiaryPages(diaryId)

    override suspend fun refreshDiaryPages(diaryId: String) {
        refreshBestEffort("pages for diary $diaryId") {
            val pages = remoteRepository.getDiaryPages(diaryId)
            localRepository.upsertDiaryPagesFromRemote(pages)
        }
    }

    override suspend fun getPageById(id: String): DiaryPage? {
        val localPage = localRepository.getPageById(id)
        if (localPage != null) return localPage

        return runCatching {
            remoteRepository.getPageById(id)
        }.getOrNull()?.also { remotePage ->
            localRepository.upsertDiaryPagesFromRemote(listOf(remotePage))
        }
    }

    override suspend fun addPage(page: DiaryPage) {
        // Stesso schema del diario: commit locale immediato, sync remota best-effort.
        localRepository.addPage(page)
        runCatching {
            remoteRepository.upsertPage(page)
        }.onSuccess { syncedPage ->
            localRepository.markPageSynced(syncedPage)
        }.onFailure {
            requestSync()
        }
    }

    override suspend fun hasUserWrittenOnDate(
        diaryId: String,
        authorId: String,
        pageDate: String,
    ): Boolean =
        localRepository.hasUserWrittenOnDate(
            diaryId = diaryId,
            authorId = authorId,
            pageDate = pageDate,
        )

    override fun getPageComments(pageId: String): Flow<List<Comment>> =
        localRepository.getPageComments(pageId)

    override suspend fun refreshPageComments(pageId: String) {
        refreshBestEffort("comments for page $pageId") {
            val comments = remoteRepository.getPageComments(pageId)
            localRepository.upsertCommentsFromRemote(comments)
        }
    }

    override suspend fun addComment(comment: Comment) {
        localRepository.addComment(comment)
        runCatching {
            remoteRepository.upsertComment(comment)
        }.onSuccess {
            localRepository.markCommentSynced(comment.id)
        }.onFailure {
            requestSync()
        }
    }

    override suspend fun toggleFavorite(userId: String, pageId: String): Boolean {
        val wasFavoriteBefore = localRepository.getFavorites(userId)
            .first()
            .any { favorite -> favorite.pageId == pageId }
        val isFavoriteNow = localRepository.toggleFavorite(userId = userId, pageId = pageId)

        runCatching {
            if (isFavoriteNow) {
                val favorite = localRepository.getFavorites(userId)
                    .first()
                    .firstOrNull { favorite -> favorite.pageId == pageId }
                if (favorite != null) {
                    remoteRepository.upsertFavorite(favorite)
                    localRepository.markFavoriteSynced(favorite.id)
                }
            } else if (wasFavoriteBefore) {
                remoteRepository.deleteFavorite(userId = userId, pageId = pageId)
                localRepository.hardDeleteFavorite(userId = userId, pageId = pageId)
            }
        }.onFailure {
            requestSync()
        }

        return isFavoriteNow
    }

    override fun getFavoritePages(userId: String): Flow<List<DiaryPage>> =
        localRepository.getFavoritePages(userId)

    override suspend fun refreshFavoritePages(userId: String) {
        refreshBestEffort("favorites for user $userId") {
            val favorites = remoteRepository.getFavorites(userId)
            // I preferiti remoti contengono gli id pagina: scarichiamo anche
            // pagine e diari necessari per poter renderizzare la lista offline.
            val pages = favorites
                .mapNotNull { favorite -> remoteRepository.getPageById(favorite.pageId) }
                .distinctBy { page -> page.id }
            val diaries = pages
                .mapNotNull { page -> remoteRepository.getDiaryById(page.diaryId) }
                .distinctBy { diary -> diary.id }

            localRepository.upsertDiariesFromRemote(diaries)
            localRepository.upsertDiaryPagesFromRemote(pages)
            localRepository.replaceSyncedFavoritesFromRemote(
                userId = userId,
                favorites = favorites,
            )
        }
    }

    private suspend fun refreshBestEffort(label: String, block: suspend () -> Unit) {
        runCatching {
            block()
        }.onFailure { error ->
            Log.w(TAG, "Background refresh failed: $label", error)
        }
    }

    private companion object {
        const val TAG = "OfflineFirstDiaryRepo"
    }
}
