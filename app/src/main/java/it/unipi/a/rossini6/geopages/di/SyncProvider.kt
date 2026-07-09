package it.unipi.a.rossini6.geopages.di

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import io.github.jan.supabase.auth.auth
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseClientProvider
import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository
import it.unipi.a.rossini6.geopages.data.repository.RemoteDiaryRepository
import it.unipi.a.rossini6.geopages.data.sync.PendingSyncManager
import it.unipi.a.rossini6.geopages.workers.SyncWorker
import java.util.concurrent.TimeUnit

/**
 * Configura la sincronizzazione differita dei dati offline-first.
 *
 * Il provider isola WorkManager e la verifica sessione Supabase dal resto dell'app.
 * I repository possono chiedere una sync tramite callback, mentre Activity e ViewModel
 * non devono conoscere nomi dei worker, vincoli di rete o policy di retry.
 *
 * @param context contesto applicativo usato per ottenere l'istanza di WorkManager
 * @param supabaseClientProvider provider remoto opzionale; `null` disabilita la sync remota
 * @param localDiaryRepository sorgente dei record pendenti salvati in Room
 * @param remoteDiaryRepository destinazione remota usata dal manager di sincronizzazione
 * @sideEffects registra lavori WorkManager quando vengono chiamati i metodi pubblici
 * @threadSafety stateless; WorkManager gestisce unicità e concorrenza dei lavori accodati
 */
class SyncProvider(
    context: Context,
    private val supabaseClientProvider: SupabaseClientProvider?,
    private val localDiaryRepository: LocalDiaryRepository,
    private val remoteDiaryRepository: RemoteDiaryRepository?,
) {
    private val applicationContext = context.applicationContext

    /**
     * Manager di sincronizzazione disponibile solo quando il repository remoto è configurato.
     *
     * Restituire `null` in modalità locale evita worker inutili e rende esplicito che la
     * versione offline non ha bisogno di sessione Supabase.
     */
    val pendingSyncManager: PendingSyncManager? by lazy {
        val remoteRepository = remoteDiaryRepository ?: return@lazy null
        PendingSyncManager(
            localRepository = localDiaryRepository,
            remoteRepository = remoteRepository,
            ensureAuthenticatedSession = ::ensureAuthenticatedSession,
        )
    }

    /**
     * Registra il lavoro periodico che ritenta la sincronizzazione dei record pendenti.
     *
     * La policy `KEEP` evita di ricreare il worker a ogni avvio dell'app: se un lavoro
     * periodico esiste già, viene mantenuto quello corrente.
     *
     * @sideEffects accoda un `PeriodicWorkRequest` univoco su WorkManager quando Supabase è configurato
     * @threadSafety idempotente rispetto al nome del lavoro; WorkManager conserva un solo worker periodico
     */
    fun schedulePeriodicSync() {
        if (supabaseClientProvider == null) return

        val constraints = syncConstraints()
        val syncRequest = PeriodicWorkRequestBuilder<SyncWorker>(
            SYNC_REPEAT_INTERVAL_MINUTES,
            TimeUnit.MINUTES,
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
            SYNC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            syncRequest,
        )
    }

    /**
     * Accoda una sincronizzazione immediata per reagire a una modifica locale.
     *
     * La policy `REPLACE` mantiene fresco il tentativo: più richieste ravvicinate vengono
     * compattate in un solo worker con lo stato più recente disponibile in Room.
     *
     * @sideEffects accoda un `OneTimeWorkRequest` vincolato alla rete e con backoff esponenziale
     * @threadSafety idempotente rispetto al nome del lavoro; richieste concorrenti sostituiscono il worker one-shot
     */
    fun enqueueOneTimeSync() {
        if (supabaseClientProvider == null) return

        val syncRequest = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(syncConstraints())
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                SYNC_BACKOFF_DELAY_MINUTES,
                TimeUnit.MINUTES,
            )
            .build()

        WorkManager.getInstance(applicationContext).enqueueUniqueWork(
            SYNC_ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            syncRequest,
        )
    }

    /**
     * Definisce il requisito minimo per tentare la sincronizzazione remota.
     *
     * @return vincoli WorkManager che richiedono una rete disponibile
     * @sideEffects nessuno
     * @threadSafety stateless
     */
    private fun syncConstraints(): Constraints =
        Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

    /**
     * Verifica che il client Supabase abbia una sessione utilizzabile prima della sync.
     *
     * Il worker non deve avviare upload se l'SDK non ha ancora completato il ripristino
     * della sessione: in quel caso le policy remote respingerebbero operazioni valide.
     *
     * @return `true` se esiste una sessione corrente o recuperabile dallo storage locale
     * @sideEffects può leggere lo storage persistente dell'SDK Supabase
     * @threadSafety demandata al client auth Supabase
     */
    private suspend fun ensureAuthenticatedSession(): Boolean {
        val auth = supabaseClientProvider?.client?.auth ?: return false
        auth.awaitInitialization()
        if (auth.currentSessionOrNull() != null) return true

        return auth.loadFromStorage()
    }

    private companion object {
        /**
         * Nome stabile del worker periodico.
         *
         * WorkManager usa questo identificativo per evitare pianificazioni duplicate tra
         * avvii successivi dell'app.
         */
        const val SYNC_WORK_NAME = "geopages_pending_sync"

        /**
         * Nome stabile del worker one-shot richiesto dopo modifiche locali.
         *
         * Deve restare distinto dal worker periodico perché usa una policy di sostituzione
         * diversa e serve a reagire rapidamente alle scritture offline.
         */
        const val SYNC_ONE_TIME_WORK_NAME = "geopages_pending_sync_once"

        /**
         * Intervallo minimo scelto per il retry periodico compatibile con WorkManager.
         *
         * Mantiene un controllo regolare dei pending senza trasformare la sync in polling
         * aggressivo.
         */
        const val SYNC_REPEAT_INTERVAL_MINUTES = 15L

        /**
         * Ritardo iniziale del backoff per i tentativi one-shot falliti.
         *
         * Il backoff esponenziale lascia spazio a errori temporanei di rete o sessione
         * senza martellare il backend.
         */
        const val SYNC_BACKOFF_DELAY_MINUTES = 1L
    }
}
