package it.unipi.a.rossini6.geopages.di

import android.content.Context
import android.content.Intent
/**
 * Componente DI manuale che costruisce e collega manualmente le dipendenze dell applicazione.
 * Centralizza la creazione delle dipendenze senza introdurre framework esterni.
 */
class AppModule(
    context: Context,
) {
    private val applicationContext = context.applicationContext

    private val serviceProvider: ServiceProvider by lazy {
        ServiceProvider(applicationContext)
    }

    private val repositoryProvider: RepositoryProvider by lazy {
        RepositoryProvider(
            context = applicationContext,
            database = serviceProvider.database,
            supabaseClientProvider = serviceProvider.supabaseClientProvider,
            networkMonitor = serviceProvider.networkMonitor,
            requestSync = ::enqueueOneTimeSync,
        )
    }

    private val syncProvider: SyncProvider by lazy {
        SyncProvider(
            context = applicationContext,
            supabaseClientProvider = serviceProvider.supabaseClientProvider,
            localDiaryRepository = repositoryProvider.localDiaryRepository,
            remoteDiaryRepository = repositoryProvider.remoteDiaryRepository,
        )
    }

    private val useCaseProvider: UseCaseProvider by lazy {
        UseCaseProvider(
            networkMonitor = serviceProvider.networkMonitor,
            authRepository = repositoryProvider.authRepository,
            profileRepository = repositoryProvider.profileRepository,
            diaryRepository = repositoryProvider.diaryRepository,
            diaryPageRepository = repositoryProvider.diaryPageRepository,
            commentRepository = repositoryProvider.commentRepository,
            favoriteRepository = repositoryProvider.favoriteRepository,
        )
    }

    val database
        get() = serviceProvider.database

    val profileRepository
        get() = repositoryProvider.profileRepository

    val authRepository
        get() = repositoryProvider.authRepository

    val localDiaryRepository
        get() = repositoryProvider.localDiaryRepository

    val remoteDiaryRepository
        get() = repositoryProvider.remoteDiaryRepository

    val diaryRepository
        get() = repositoryProvider.diaryRepository

    val diaryPageRepository
        get() = repositoryProvider.diaryPageRepository

    val commentRepository
        get() = repositoryProvider.commentRepository

    val favoriteRepository
        get() = repositoryProvider.favoriteRepository

    val pendingSyncManager
        get() = syncProvider.pendingSyncManager

    val locationService
        get() = serviceProvider.locationService

    val networkMonitor
        get() = serviceProvider.networkMonitor

    val googleCredentialService
        get() = serviceProvider.googleCredentialService

    val audioRecorder
        get() = serviceProvider.audioRecorder

    val audioPlayer
        get() = serviceProvider.audioPlayer

    val getCurrentUserUseCase
        get() = useCaseProvider.getCurrentUserUseCase

    val getUserProfileByUsernameUseCase
        get() = useCaseProvider.getUserProfileByUsernameUseCase

    val getUserProfileByIdUseCase
        get() = useCaseProvider.getUserProfileByIdUseCase

    val validateUserProfileUseCase
        get() = useCaseProvider.validateUserProfileUseCase

    val completeUserProfileUseCase
        get() = useCaseProvider.completeUserProfileUseCase

    val createLocalUserUseCase
        get() = useCaseProvider.createLocalUserUseCase

    val getOrCreateLocalUserUseCase
        get() = useCaseProvider.getOrCreateLocalUserUseCase

    val isRemoteAuthAvailableUseCase
        get() = useCaseProvider.isRemoteAuthAvailableUseCase

    val hasRemoteSessionUseCase
        get() = useCaseProvider.hasRemoteSessionUseCase

    val signInUseCase
        get() = useCaseProvider.signInUseCase

    val signUpUseCase
        get() = useCaseProvider.signUpUseCase

    val signInWithGoogleUseCase
        get() = useCaseProvider.signInWithGoogleUseCase

    val signInWithGoogleIdTokenUseCase
        get() = useCaseProvider.signInWithGoogleIdTokenUseCase

    val signOutUseCase
        get() = useCaseProvider.signOutUseCase

    val getNearbyDiariesUseCase
        get() = useCaseProvider.getNearbyDiariesUseCase

    val refreshDiariesUseCase
        get() = useCaseProvider.refreshDiariesUseCase

    val getDiaryByIdUseCase
        get() = useCaseProvider.getDiaryByIdUseCase

    val createDiaryUseCase
        get() = useCaseProvider.createDiaryUseCase

    val canCreateDiaryHereUseCase
        get() = useCaseProvider.canCreateDiaryHereUseCase

    val getDiaryPagesUseCase
        get() = useCaseProvider.getDiaryPagesUseCase

    val refreshDiaryPagesUseCase
        get() = useCaseProvider.refreshDiaryPagesUseCase

    val getDiaryPageByIdUseCase
        get() = useCaseProvider.getDiaryPageByIdUseCase

    val addDiaryPageUseCase
        get() = useCaseProvider.addDiaryPageUseCase

    val canWritePageHereUseCase
        get() = useCaseProvider.canWritePageHereUseCase

    val hasUserWrittenTodayUseCase
        get() = useCaseProvider.hasUserWrittenTodayUseCase

    val getPageCommentsUseCase
        get() = useCaseProvider.getPageCommentsUseCase

    val refreshPageCommentsUseCase
        get() = useCaseProvider.refreshPageCommentsUseCase

    val addCommentUseCase
        get() = useCaseProvider.addCommentUseCase

    val getFavoritePagesUseCase
        get() = useCaseProvider.getFavoritePagesUseCase

    val refreshFavoritePagesUseCase
        get() = useCaseProvider.refreshFavoritePagesUseCase

    val toggleFavoriteUseCase
        get() = useCaseProvider.toggleFavoriteUseCase

    val observeSyncStatusUseCase
        get() = useCaseProvider.observeSyncStatusUseCase

    fun handleAuthDeeplink(
        intent: Intent,
        onSessionSuccess: () -> Unit,
        onError: (Throwable) -> Unit,
    ) {
        serviceProvider.handleAuthDeeplink(
            intent = intent,
            onSessionSuccess = onSessionSuccess,
            onError = onError,
        )
    }

    fun schedulePeriodicSync() {
        syncProvider.schedulePeriodicSync()
    }

    fun enqueueOneTimeSync() {
        syncProvider.enqueueOneTimeSync()
    }
}
