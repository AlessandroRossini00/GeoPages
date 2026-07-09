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
 * Costruisce i servizi infrastrutturali condivisi dall'app.
 *
 * Questo provider contiene oggetti legati al sistema Android o alla configurazione di
 * build: database Room, rete, posizione, media, credenziali Google e client Supabase.
 * Tenerli separati dai repository evita che il layer data debba conoscere come vengono
 * inizializzati i servizi di piattaforma.
 *
 * @param context contesto applicativo usato per inizializzare servizi Android e database
 * @sideEffects può aprire il database Room, leggere `BuildConfig` e creare client SDK
 * solo quando le relative proprietà vengono richieste
 * @threadSafety usa `lazy` sincronizzato; le istanze sono condivise a livello applicativo
 */
class ServiceProvider(
    context: Context,
) {
    private val applicationContext = context.applicationContext

    /**
     * Database Room condiviso da tutti i repository locali.
     *
     * Una singola istanza evita connessioni duplicate e mantiene coerenti cache,
     * invalidazioni Flow e transazioni.
     */
    val database: AppDatabase by lazy {
        AppDatabase.getInstance(applicationContext)
    }

    /**
     * Provider Supabase opzionale.
     *
     * Restituisce `null` quando le chiavi non sono configurate, così il resto del grafo
     * può continuare a funzionare in modalità locale senza branch sparsi nell'app.
     */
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

    /**
     * Gestisce un eventuale deep link di autenticazione ricevuto dall'Activity.
     *
     * La funzione è no-op quando Supabase non è configurato: questa scelta mantiene
     * l'avvio dell'app valido anche nella build solo locale.
     *
     * @param intent intent dell'Activity, potenzialmente contenente il callback auth remoto
     * @param onSessionSuccess callback invocata quando il client Supabase ripristina la sessione
     * @param onError callback invocata con l'errore prodotto dall'SDK o dalla gestione del deep link
     * @sideEffects può aggiornare lo storage locale della sessione Supabase
     * @threadSafety non sincronizza le callback; chiamarla dal normale flusso lifecycle dell'Activity
     */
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
