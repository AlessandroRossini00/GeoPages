package it.unipi.a.rossini6.geopages.di

import it.unipi.a.rossini6.geopages.core.network.NetworkMonitor
import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository
import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CompleteUserProfileUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetOrCreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetUserProfileByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetUserProfileByUsernameUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.HasRemoteSessionUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.IsRemoteAuthAvailableUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignInUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignInWithGoogleIdTokenUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignInWithGoogleUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignOutUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignUpUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.ValidateUserProfileUseCase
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
import it.unipi.a.rossini6.geopages.domain.usecase.sync.ObserveSyncStatusUseCase

/**
 * Compone i casi d'uso del dominio a partire dalle interfacce repository.
 *
 * Il provider mantiene le regole applicative fuori da Activity, Fragment e ViewModel.
 * Alcuni use case dipendono da altri use case per riusare regole già definite, per
 * esempio la validazione prima del completamento profilo o i controlli prima della
 * creazione di una pagina.
 *
 * @param networkMonitor sorgente dello stato rete usata dai casi d'uso di sincronizzazione
 * @param authRepository repository per autenticazione locale/remota
 * @param profileRepository repository dei profili utente
 * @param diaryRepository repository dei diari
 * @param diaryPageRepository repository delle pagine diario
 * @param commentRepository repository dei commenti
 * @param favoriteRepository repository dei preferiti
 * @sideEffects crea i casi d'uso solo al primo accesso; non esegue operazioni di dominio
 * durante la costruzione del provider
 * @threadSafety usa `lazy` sincronizzato; i casi d'uso sono stateless e condivisibili
 */
class UseCaseProvider(
    private val networkMonitor: NetworkMonitor,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val diaryRepository: DiaryRepository,
    private val diaryPageRepository: DiaryPageRepository,
    private val commentRepository: CommentRepository,
    private val favoriteRepository: FavoriteRepository,
) {
    // I use case vengono costruiti una sola volta per mantenere esplicito il grafo
    // delle regole e ridurre oggetti duplicati nei ViewModel.
    val getCurrentUserUseCase: GetCurrentUserUseCase by lazy {
        GetCurrentUserUseCase(profileRepository)
    }

    val getUserProfileByUsernameUseCase: GetUserProfileByUsernameUseCase by lazy {
        GetUserProfileByUsernameUseCase(profileRepository)
    }

    val getUserProfileByIdUseCase: GetUserProfileByIdUseCase by lazy {
        GetUserProfileByIdUseCase(profileRepository)
    }

    val validateUserProfileUseCase: ValidateUserProfileUseCase by lazy {
        ValidateUserProfileUseCase()
    }

    val completeUserProfileUseCase: CompleteUserProfileUseCase by lazy {
        CompleteUserProfileUseCase(
            profileRepository = profileRepository,
            validateUserProfile = validateUserProfileUseCase,
        )
    }

    val createLocalUserUseCase: CreateLocalUserUseCase by lazy {
        CreateLocalUserUseCase(profileRepository)
    }

    val getOrCreateLocalUserUseCase: GetOrCreateLocalUserUseCase by lazy {
        GetOrCreateLocalUserUseCase(
            getCurrentUser = getCurrentUserUseCase,
            createLocalUser = createLocalUserUseCase,
        )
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

    val signInWithGoogleIdTokenUseCase: SignInWithGoogleIdTokenUseCase by lazy {
        SignInWithGoogleIdTokenUseCase(authRepository)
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
        GetDiaryPagesUseCase(diaryPageRepository)
    }

    val refreshDiaryPagesUseCase: RefreshDiaryPagesUseCase by lazy {
        RefreshDiaryPagesUseCase(diaryPageRepository)
    }

    val getDiaryPageByIdUseCase: GetDiaryPageByIdUseCase by lazy {
        GetDiaryPageByIdUseCase(diaryPageRepository)
    }

    val addDiaryPageUseCase: AddDiaryPageUseCase by lazy {
        AddDiaryPageUseCase(
            diaryPageRepository = diaryPageRepository,
            canWritePageHereUseCase = canWritePageHereUseCase,
            hasUserWrittenTodayUseCase = hasUserWrittenTodayUseCase,
        )
    }

    val canWritePageHereUseCase: CanWritePageHereUseCase by lazy {
        CanWritePageHereUseCase(diaryRepository)
    }

    val hasUserWrittenTodayUseCase: HasUserWrittenTodayUseCase by lazy {
        HasUserWrittenTodayUseCase(diaryPageRepository)
    }

    val getPageCommentsUseCase: GetPageCommentsUseCase by lazy {
        GetPageCommentsUseCase(commentRepository)
    }

    val refreshPageCommentsUseCase: RefreshPageCommentsUseCase by lazy {
        RefreshPageCommentsUseCase(commentRepository)
    }

    val addCommentUseCase: AddCommentUseCase by lazy {
        AddCommentUseCase(commentRepository)
    }

    val getFavoritePagesUseCase: GetFavoritePagesUseCase by lazy {
        GetFavoritePagesUseCase(favoriteRepository)
    }

    val refreshFavoritePagesUseCase: RefreshFavoritePagesUseCase by lazy {
        RefreshFavoritePagesUseCase(favoriteRepository)
    }

    val toggleFavoriteUseCase: ToggleFavoriteUseCase by lazy {
        ToggleFavoriteUseCase(favoriteRepository)
    }

    val observeSyncStatusUseCase: ObserveSyncStatusUseCase by lazy {
        ObserveSyncStatusUseCase(
            diaryRepository = diaryRepository,
            networkMonitor = networkMonitor,
        )
    }
}
