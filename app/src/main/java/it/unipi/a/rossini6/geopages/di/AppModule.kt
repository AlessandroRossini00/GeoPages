package it.unipi.a.rossini6.geopages.di

import android.content.Context
import android.content.Intent

/**
 * Punto di ingresso della dependency injection manuale dell'app.
 *
 * La classe mantiene un grafo di dipendenze esplicito e leggibile senza introdurre
 * un framework DI. I provider interni separano servizi, repository, use case e sync
 * per evitare che `AppModule` diventi responsabile della costruzione dettagliata di
 * ogni singolo oggetto.
 *
 * @param context contesto applicativo usato per creare servizi Android, database e worker
 * @sideEffects crea le dipendenze solo al primo accesso tramite `lazy`; alcune dipendenze
 * possono aprire database, leggere configurazione di build o registrare lavoro su WorkManager
 * @threadSafety usa il comportamento sincronizzato predefinito di `lazy`; le dipendenze
 * esposte sono pensate per essere condivise a livello applicativo
 */
class AppModule(
    context: Context,
) {
    private val applicationContext = context.applicationContext

    // Separiamo i provider per rendere visibile il confine tra infrastruttura,
    // repository, casi d'uso e sincronizzazione senza introdurre un container esterno.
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

    /**
     * Delega la gestione dei deep link di autenticazione al provider dei servizi.
     *
     * Questa funzione resta su `AppModule` perché `MainActivity` non deve conoscere i
     * dettagli del client Supabase né il provider concreto che lo inizializza.
     *
     * @param intent intent ricevuto dall'Activity, potenzialmente contenente il callback auth
     * @param onSessionSuccess callback invocata quando Supabase ripristina una sessione valida
     * @param onError callback invocata quando la gestione del deep link fallisce
     * @sideEffects può aggiornare la sessione auth persistita dal client Supabase
     * @threadSafety non mantiene stato proprio; la sicurezza dipende dal client Supabase sottostante
     */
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

    /**
     * Pianifica la sincronizzazione periodica dei dati locali pendenti.
     *
     * Esporre questo metodo dal modulo principale evita che l'entry point applicativo
     * conosca `WorkManager` o le policy usate dal layer di sincronizzazione.
     *
     * @sideEffects registra o mantiene un lavoro periodico univoco su WorkManager
     * @threadSafety sicuro da richiamare più volte; l'unicità è garantita da `SyncProvider`
     */
    fun schedulePeriodicSync() {
        syncProvider.schedulePeriodicSync()
    }

    /**
     * Richiede una sincronizzazione puntuale appena possibile.
     *
     * I repository offline-first usano questa funzione come callback per chiedere un retry
     * dopo una modifica locale, senza dipendere direttamente da WorkManager.
     *
     * @sideEffects accoda o sostituisce un lavoro one-shot di sincronizzazione
     * @threadSafety sicuro da richiamare più volte; la policy di accodamento gestisce la concorrenza
     */
    fun enqueueOneTimeSync() {
        syncProvider.enqueueOneTimeSync()
    }
}
