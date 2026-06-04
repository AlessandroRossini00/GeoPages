package it.unipi.a.rossini6.geopages.di

import android.content.Context
import android.content.Intent
import it.unipi.a.rossini6.geopages.BuildConfig
import it.unipi.a.rossini6.geopages.core.location.LocationService
import it.unipi.a.rossini6.geopages.core.media.AudioPlayer
import it.unipi.a.rossini6.geopages.core.media.AudioRecorder
import it.unipi.a.rossini6.geopages.data.local.AppDatabase
import it.unipi.a.rossini6.geopages.data.repository.LocalAuthRepository
import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository
import it.unipi.a.rossini6.geopages.data.repository.OfflineFirstDiaryRepository
import it.unipi.a.rossini6.geopages.data.repository.RemoteDiaryRepository
import it.unipi.a.rossini6.geopages.data.repository.RemoteAuthRepository
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseAuthService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseClientProvider
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseCommentService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseDiaryService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseFavoriteService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabasePageService
import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.HasRemoteSessionUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.IsRemoteAuthAvailableUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignInUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignInWithGoogleUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignOutUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignUpUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.AddCommentUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.GetPageCommentsUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.RefreshPageCommentsUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.CanCreateDiaryHereUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.CreateDiaryUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.GetDiaryByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.GetNearbyDiariesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.RefreshDiariesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.GetFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.RefreshFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.ToggleFavoriteUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.AddDiaryPageUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.CanWritePageHereUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.GetDiaryPageByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.GetDiaryPagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.HasUserWrittenTodayUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.RefreshDiaryPagesUseCase
import io.github.jan.supabase.auth.handleDeeplinks

class AppModule(
    context: Context,
) {
    private val applicationContext = context.applicationContext

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(applicationContext)
    }

    private val localAuthRepository: LocalAuthRepository by lazy {
        LocalAuthRepository(database.userProfileDao())
    }

    val authRepository: AuthRepository by lazy {
        val supabaseClient = supabaseClientProvider?.client
        if (supabaseClient == null) {
            localAuthRepository
        } else {
            RemoteAuthRepository(
                authService = SupabaseAuthService(supabaseClient),
                localAuthRepository = localAuthRepository,
            )
        }
    }

    val localDiaryRepository: LocalDiaryRepository by lazy {
        LocalDiaryRepository(
            diaryDao = database.diaryDao(),
            diaryPageDao = database.diaryPageDao(),
            commentDao = database.commentDao(),
            favoriteDao = database.favoriteDao(),
        )
    }

    private val supabaseClientProvider: SupabaseClientProvider? by lazy {
        if (
            SupabaseClientProvider.isConfigured(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            )
        ) {
            SupabaseClientProvider(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            )
        } else {
            null
        }
    }

    private val remoteDiaryRepository: RemoteDiaryRepository? by lazy {
        val supabaseClient = supabaseClientProvider?.client ?: return@lazy null
        RemoteDiaryRepository(
            diaryService = SupabaseDiaryService(supabaseClient),
            pageService = SupabasePageService(supabaseClient),
            commentService = SupabaseCommentService(supabaseClient),
            favoriteService = SupabaseFavoriteService(supabaseClient),
        )
    }

    val diaryRepository: DiaryRepository by lazy {
        val remoteRepository = remoteDiaryRepository
        if (remoteRepository == null) {
            localDiaryRepository
        } else {
            OfflineFirstDiaryRepository(
                localRepository = localDiaryRepository,
                remoteRepository = remoteRepository,
            )
        }
    }

    fun handleAuthDeeplink(
        intent: Intent,
        onSessionSuccess: () -> Unit,
        onError: (Throwable) -> Unit,
    ) {
        runCatching {
            supabaseClientProvider?.client?.handleDeeplinks(
                intent = intent,
                onSessionSuccess = { onSessionSuccess() },
            )
        }.onFailure(onError)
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

    val isRemoteAuthAvailableUseCase: IsRemoteAuthAvailableUseCase by lazy {
        IsRemoteAuthAvailableUseCase(authRepository)
    }

    val hasRemoteSessionUseCase: HasRemoteSessionUseCase by lazy {
        HasRemoteSessionUseCase(authRepository)
    }

    val signInUseCase: SignInUseCase by lazy {
        SignInUseCase(authRepository)
    }

    val signUpUseCase: SignUpUseCase by lazy {
        SignUpUseCase(authRepository)
    }

    val signInWithGoogleUseCase: SignInWithGoogleUseCase by lazy {
        SignInWithGoogleUseCase(authRepository)
    }

    val signOutUseCase: SignOutUseCase by lazy {
        SignOutUseCase(authRepository)
    }

    val getNearbyDiariesUseCase: GetNearbyDiariesUseCase by lazy {
        GetNearbyDiariesUseCase(diaryRepository)
    }

    val refreshDiariesUseCase: RefreshDiariesUseCase by lazy {
        RefreshDiariesUseCase(diaryRepository)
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

    val refreshDiaryPagesUseCase: RefreshDiaryPagesUseCase by lazy {
        RefreshDiaryPagesUseCase(diaryRepository)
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

    val refreshPageCommentsUseCase: RefreshPageCommentsUseCase by lazy {
        RefreshPageCommentsUseCase(diaryRepository)
    }

    val addCommentUseCase: AddCommentUseCase by lazy {
        AddCommentUseCase(diaryRepository)
    }

    val getFavoritePagesUseCase: GetFavoritePagesUseCase by lazy {
        GetFavoritePagesUseCase(diaryRepository)
    }

    val refreshFavoritePagesUseCase: RefreshFavoritePagesUseCase by lazy {
        RefreshFavoritePagesUseCase(diaryRepository)
    }

    val toggleFavoriteUseCase: ToggleFavoriteUseCase by lazy {
        ToggleFavoriteUseCase(diaryRepository)
    }
}
