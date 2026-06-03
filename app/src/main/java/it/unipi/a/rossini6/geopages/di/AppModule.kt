package it.unipi.a.rossini6.geopages.di

import android.content.Context
import it.unipi.a.rossini6.geopages.core.location.LocationService
import it.unipi.a.rossini6.geopages.core.media.AudioPlayer
import it.unipi.a.rossini6.geopages.core.media.AudioRecorder
import it.unipi.a.rossini6.geopages.data.local.AppDatabase
import it.unipi.a.rossini6.geopages.data.repository.LocalAuthRepository
import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.AddCommentUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.GetPageCommentsUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.CanCreateDiaryHereUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.CreateDiaryUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.GetDiaryByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.GetNearbyDiariesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.GetFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.ToggleFavoriteUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.AddDiaryPageUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.CanWritePageHereUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.GetDiaryPageByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.GetDiaryPagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.HasUserWrittenTodayUseCase

class AppModule(
    context: Context,
) {
    private val applicationContext = context.applicationContext

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(applicationContext)
    }

    val authRepository: LocalAuthRepository by lazy {
        LocalAuthRepository(database.userProfileDao())
    }

    val diaryRepository: LocalDiaryRepository by lazy {
        LocalDiaryRepository(
            diaryDao = database.diaryDao(),
            diaryPageDao = database.diaryPageDao(),
            commentDao = database.commentDao(),
            favoriteDao = database.favoriteDao(),
        )
    }

    val locationService: LocationService by lazy {
        LocationService(applicationContext)
    }

    val audioRecorder: AudioRecorder by lazy {
        AudioRecorder(applicationContext)
    }

    val audioPlayer: AudioPlayer by lazy {
        AudioPlayer(applicationContext)
    }

    val getCurrentUserUseCase: GetCurrentUserUseCase by lazy {
        GetCurrentUserUseCase(authRepository)
    }

    val createLocalUserUseCase: CreateLocalUserUseCase by lazy {
        CreateLocalUserUseCase(authRepository)
    }

    val getNearbyDiariesUseCase: GetNearbyDiariesUseCase by lazy {
        GetNearbyDiariesUseCase(diaryRepository)
    }

    val getDiaryByIdUseCase: GetDiaryByIdUseCase by lazy {
        GetDiaryByIdUseCase(diaryRepository)
    }

    val createDiaryUseCase: CreateDiaryUseCase by lazy {
        CreateDiaryUseCase(
            diaryRepository = diaryRepository,
            canCreateDiaryHereUseCase = canCreateDiaryHereUseCase,
        )
    }

    val canCreateDiaryHereUseCase: CanCreateDiaryHereUseCase by lazy {
        CanCreateDiaryHereUseCase(diaryRepository)
    }

    val getDiaryPagesUseCase: GetDiaryPagesUseCase by lazy {
        GetDiaryPagesUseCase(diaryRepository)
    }

    val getDiaryPageByIdUseCase: GetDiaryPageByIdUseCase by lazy {
        GetDiaryPageByIdUseCase(diaryRepository)
    }

    val addDiaryPageUseCase: AddDiaryPageUseCase by lazy {
        AddDiaryPageUseCase(
            diaryRepository = diaryRepository,
            canWritePageHereUseCase = canWritePageHereUseCase,
            hasUserWrittenTodayUseCase = hasUserWrittenTodayUseCase,
        )
    }

    val canWritePageHereUseCase: CanWritePageHereUseCase by lazy {
        CanWritePageHereUseCase(diaryRepository)
    }

    val hasUserWrittenTodayUseCase: HasUserWrittenTodayUseCase by lazy {
        HasUserWrittenTodayUseCase(diaryRepository)
    }

    val getPageCommentsUseCase: GetPageCommentsUseCase by lazy {
        GetPageCommentsUseCase(diaryRepository)
    }

    val addCommentUseCase: AddCommentUseCase by lazy {
        AddCommentUseCase(diaryRepository)
    }

    val getFavoritePagesUseCase: GetFavoritePagesUseCase by lazy {
        GetFavoritePagesUseCase(diaryRepository)
    }

    val toggleFavoriteUseCase: ToggleFavoriteUseCase by lazy {
        ToggleFavoriteUseCase(diaryRepository)
    }
}
