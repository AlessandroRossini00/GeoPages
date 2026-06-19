package it.unipi.a.rossini6.geopages.di

import android.content.Context
import android.content.Intent
import it.unipi.a.rossini6.geopages.BuildConfig
import it.unipi.a.rossini6.geopages.core.auth.GoogleCredentialService
import it.unipi.a.rossini6.geopages.core.location.LocationService
import it.unipi.a.rossini6.geopages.core.media.AudioPlayer
import it.unipi.a.rossini6.geopages.core.media.AudioRecorder
import it.unipi.a.rossini6.geopages.core.network.NetworkMonitor
import it.unipi.a.rossini6.geopages.data.local.AppDatabase
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseClientProvider
import io.github.jan.supabase.auth.handleDeeplinks
/**
 * Componente DI manuale che costruisce e collega manualmente le dipendenze dell applicazione.
 * Centralizza la creazione delle dipendenze senza introdurre framework esterni.
 */
class ServiceProvider(
    context: Context,
) {
    private val applicationContext = context.applicationContext

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(applicationContext)
    }

    val supabaseClientProvider: SupabaseClientProvider? by lazy {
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

    val locationService: LocationService by lazy {
        LocationService(applicationContext)
    }

    val networkMonitor: NetworkMonitor by lazy {
        NetworkMonitor(applicationContext)
    }

    val googleCredentialService: GoogleCredentialService by lazy {
        GoogleCredentialService(BuildConfig.GOOGLE_WEB_CLIENT_ID)
    }

    val audioRecorder: AudioRecorder by lazy {
        AudioRecorder(applicationContext)
    }

    val audioPlayer: AudioPlayer by lazy {
        AudioPlayer(applicationContext)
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
}
