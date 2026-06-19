package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toDto
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseCommentService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseDiaryService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseFavoriteService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabasePageService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseStorageService
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.Favorite
import kotlin.math.cos
/**
 * Repository che coordina sorgenti locali/remoto e implementa il contratto del dominio.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
class RemoteDiaryRepository(
    private val diaryService: SupabaseDiaryService,
    private val pageService: SupabasePageService,
    private val commentService: SupabaseCommentService,
    private val favoriteService: SupabaseFavoriteService,
    private val storageService: SupabaseStorageService,
) {
    suspend fun getDiaries(): List<Diary> =
        diaryService.getDiaries().map { diary -> diary.toDomain().withLocalDiaryCover() }

    suspend fun getNearbyDiaries(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
    ): List<Diary> {
        val latitudeDelta = radiusMeters / METERS_PER_LATITUDE_DEGREE
        val longitudeDelta = radiusMeters / longitudeMetersPerDegree(latitude)

        return diaryService.getDiariesInBounds(
            minLatitude = latitude - latitudeDelta,
            maxLatitude = latitude + latitudeDelta,
            minLongitude = longitude - longitudeDelta,
            maxLongitude = longitude + longitudeDelta,
        )
            .map { diary -> diary.toDomain() }
            .filter { diary ->
                DistanceCalculator.distanceMeters(
                    startLatitude = latitude,
                    startLongitude = longitude,
                    endLatitude = diary.latitude,
                    endLongitude = diary.longitude,
                ) <= radiusMeters
            }
            .map { diary -> diary.withLocalDiaryCover() }
    }

    suspend fun getDiaryById(id: String): Diary? =
        diaryService.getDiaryById(id)?.toDomain()?.withLocalDiaryCover()

    suspend fun upsertDiary(diary: Diary): Diary {
        val remoteCoverImageUrl = storageService.uploadDiaryCover(
            userId = diary.createdBy,
            diaryId = diary.id,
            coverImageUri = diary.coverImageUri,
        )
        // Sul remoto salviamo URL pubblici, mentre la UI Android preferisce URI locali.
        val remoteDiary = diary.copy(coverImageUri = remoteCoverImageUrl)
        diaryService.upsertDiary(
            remoteDiary.toDto(),
        )
        // Dopo upload riscarichiamo/normalizziamo in cache locale, cosi ImageView
        // continua a usare setImageURI senza dover gestire direttamente URL web.
        val localCoverImageUri = runCatching {
            storageService.downloadDiaryCover(
                diaryId = diary.id,
                coverImageUrl = remoteCoverImageUrl,
            )
        }.getOrDefault(diary.coverImageUri)
        return remoteDiary.copy(coverImageUri = localCoverImageUri)
    }

    suspend fun getDiaryPages(diaryId: String): List<DiaryPage> =
        pageService.getPagesByDiaryId(diaryId).map { page -> page.toDomain().withLocalPageImage() }

    suspend fun getPageById(id: String): DiaryPage? =
        pageService.getPageById(id)?.toDomain()?.withLocalPageImage()

    suspend fun upsertPage(page: DiaryPage): DiaryPage {
        val remoteImageUrl = page.imageUri?.let { imageUri ->
            storageService.uploadPageImage(
                userId = page.authorId,
                pageId = page.id,
                imageUri = imageUri,
            )
        }
        val remotePage = page.copy(imageUri = remoteImageUrl)
        pageService.upsertPage(
            remotePage.toDto(),
        )
        // Anche per le pagine manteniamo un URI locale quando possibile,
        // ma il DTO inviato a Supabase contiene l URL remoto.
        val localImageUri = remoteImageUrl?.let { imageUrl ->
            runCatching {
                storageService.downloadPageImage(
                    pageId = page.id,
                    imageUrl = imageUrl,
                )
            }.getOrDefault(page.imageUri ?: imageUrl)
        }
        return remotePage.copy(imageUri = localImageUri)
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

    private suspend fun Diary.withLocalDiaryCover(): Diary {
        val localCoverImageUri = runCatching {
            storageService.downloadDiaryCover(
                diaryId = id,
                coverImageUrl = coverImageUri,
            )
        }.getOrDefault(coverImageUri)
        return copy(coverImageUri = localCoverImageUri)
    }

    private suspend fun DiaryPage.withLocalPageImage(): DiaryPage {
        val remoteImageUri = imageUri ?: return this
        val localImageUri = runCatching {
            storageService.downloadPageImage(
                pageId = id,
                imageUrl = remoteImageUri,
            )
        }.getOrDefault(remoteImageUri)
        return copy(imageUri = localImageUri)
    }

    private fun longitudeMetersPerDegree(latitude: Double): Double {
        val meters = METERS_PER_LATITUDE_DEGREE * cos(Math.toRadians(latitude))
        return meters.coerceAtLeast(MIN_LONGITUDE_METERS_PER_DEGREE)
    }

    private companion object {
        const val METERS_PER_LATITUDE_DEGREE = 111_320.0
        const val MIN_LONGITUDE_METERS_PER_DEGREE = 1.0
    }
}
