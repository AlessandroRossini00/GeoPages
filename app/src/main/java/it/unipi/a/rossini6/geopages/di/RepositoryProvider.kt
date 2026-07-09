package it.unipi.a.rossini6.geopages.di

import android.content.Context
import it.unipi.a.rossini6.geopages.core.network.NetworkMonitor
import it.unipi.a.rossini6.geopages.data.local.AppDatabase
import it.unipi.a.rossini6.geopages.data.local.cache.CurrentUserStore
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseAuthService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseClientProvider
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseCommentService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseDiaryService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseFavoriteService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabasePageService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseStorageService
import it.unipi.a.rossini6.geopages.data.repository.LocalAuthRepository
import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository
import it.unipi.a.rossini6.geopages.data.repository.LocalProfileRepository
import it.unipi.a.rossini6.geopages.data.repository.OfflineFirstDiaryRepository
import it.unipi.a.rossini6.geopages.data.repository.RemoteAuthRepository
import it.unipi.a.rossini6.geopages.data.repository.RemoteDiaryRepository
import it.unipi.a.rossini6.geopages.data.repository.RemoteProfileRepository
import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository
import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository

/**
 * Costruisce i repository concreti e decide il confine locale/remoto dell'app.
 *
 * Il provider mantiene il fallback offline-first in un punto solo: se Supabase non è
 * configurato espone repository locali, altrimenti collega repository remoti e wrapper
 * offline-first. In questo modo use case e ViewModel dipendono sempre dalle interfacce
 * di dominio e non devono conoscere la configurazione dell'ambiente.
 *
 * @param context contesto usato per componenti locali che richiedono accesso applicativo
 * @param database istanza Room condivisa dal layer data
 * @param supabaseClientProvider provider remoto opzionale; `null` mantiene il flusso solo locale
 * @param networkMonitor osservatore di rete usato dai repository remoti/offline-first
 * @param requestSync callback con cui i repository chiedono un retry di sincronizzazione
 * @sideEffects crea repository e servizi remoti al primo accesso; può inizializzare storage locale
 * e client Supabase quando configurato
 * @threadSafety usa `lazy` sincronizzato; i repository esposti sono pensati come singleton applicativi
 */
class RepositoryProvider(
    context: Context,
    private val database: AppDatabase,
    private val supabaseClientProvider: SupabaseClientProvider?,
    private val networkMonitor: NetworkMonitor,
    private val requestSync: () -> Unit,
) {
    private val applicationContext = context.applicationContext

    // La parte auth locale resta disponibile anche quando Supabase non è configurato,
    // così il progetto continua a funzionare come app offline-first.
    private val localAuthRepository: LocalAuthRepository by lazy {
        LocalAuthRepository()
    }

    private val currentUserStore: CurrentUserStore by lazy {
        CurrentUserStore(applicationContext)
    }

    private val localProfileRepository: LocalProfileRepository by lazy {
        LocalProfileRepository(
            userProfileDao = database.userProfileDao(),
            currentUserStore = currentUserStore,
        )
    }

    private val supabaseStorageService: SupabaseStorageService? by lazy {
        val supabaseClient = supabaseClientProvider?.client ?: return@lazy null
        SupabaseStorageService(
            context = applicationContext,
            client = supabaseClient,
        )
    }

    // IMPORTANTE:
    // Il fallback locale/remoto deve restare concentrato qui. Spostarlo nei ViewModel
    // introdurrebbe dipendenze dal layer data dentro la UI e renderebbe fragile la sync.
    val profileRepository: ProfileRepository by lazy {
        val supabaseClient = supabaseClientProvider?.client
        if (supabaseClient == null) {
            localProfileRepository
        } else {
            RemoteProfileRepository(
                authService = SupabaseAuthService(supabaseClient),
                storageService = requireNotNull(supabaseStorageService),
                localProfileRepository = localProfileRepository,
                networkMonitor = networkMonitor,
            )
        }
    }

    val authRepository: AuthRepository by lazy {
        val supabaseClient = supabaseClientProvider?.client
        if (supabaseClient == null) {
            localAuthRepository
        } else {
            RemoteAuthRepository(
                authService = SupabaseAuthService(supabaseClient),
                profileRepository = profileRepository,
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

    val remoteDiaryRepository: RemoteDiaryRepository? by lazy {
        val supabaseClient = supabaseClientProvider?.client ?: return@lazy null
        RemoteDiaryRepository(
            diaryService = SupabaseDiaryService(supabaseClient),
            pageService = SupabasePageService(supabaseClient),
            commentService = SupabaseCommentService(supabaseClient),
            favoriteService = SupabaseFavoriteService(supabaseClient),
            storageService = requireNotNull(supabaseStorageService),
        )
    }

    // Il wrapper offline-first è opzionale: quando manca Supabase, le stesse interfacce
    // di dominio continuano a puntare al repository Room.
    private val offlineFirstDiaryRepository: OfflineFirstDiaryRepository? by lazy {
        val remoteRepository = remoteDiaryRepository
        if (remoteRepository == null) {
            null
        } else {
            OfflineFirstDiaryRepository(
                localRepository = localDiaryRepository,
                remoteRepository = remoteRepository,
                requestSync = requestSync,
            )
        }
    }

    val diaryRepository: DiaryRepository by lazy {
        offlineFirstDiaryRepository ?: localDiaryRepository
    }

    val diaryPageRepository: DiaryPageRepository by lazy {
        offlineFirstDiaryRepository ?: localDiaryRepository
    }

    val commentRepository: CommentRepository by lazy {
        offlineFirstDiaryRepository ?: localDiaryRepository
    }

    val favoriteRepository: FavoriteRepository by lazy {
        offlineFirstDiaryRepository ?: localDiaryRepository
    }
}
