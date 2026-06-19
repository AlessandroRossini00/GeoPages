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
 * Componente DI manuale che costruisce e collega manualmente le dipendenze dell applicazione.
 * Centralizza la creazione delle dipendenze senza introdurre framework esterni.
 */
class SyncProvider(
    context: Context,
    private val supabaseClientProvider: SupabaseClientProvider?,
    private val localDiaryRepository: LocalDiaryRepository,
    private val remoteDiaryRepository: RemoteDiaryRepository?,
) {
    private val applicationContext = context.applicationContext

    val pendingSyncManager: PendingSyncManager? by lazy {
        val remoteRepository = remoteDiaryRepository ?: return@lazy null
        PendingSyncManager(
            localRepository = localDiaryRepository,
            remoteRepository = remoteRepository,
            ensureAuthenticatedSession = ::ensureAuthenticatedSession,
        )
    }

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

    private fun syncConstraints(): Constraints =
        Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

    private suspend fun ensureAuthenticatedSession(): Boolean {
        val auth = supabaseClientProvider?.client?.auth ?: return false
        auth.awaitInitialization()
        if (auth.currentSessionOrNull() != null) return true

        return auth.loadFromStorage()
    }

    private companion object {
        const val SYNC_WORK_NAME = "geopages_pending_sync"
        const val SYNC_ONE_TIME_WORK_NAME = "geopages_pending_sync_once"
        const val SYNC_REPEAT_INTERVAL_MINUTES = 15L
        const val SYNC_BACKOFF_DELAY_MINUTES = 1L
    }
}
