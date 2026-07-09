package it.unipi.a.rossini6.geopages.workers

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Worker WorkManager per la sincronizzazione offline-first.
 *
 * Esegue il flush dei dati locali pendenti quando WorkManager decide che le condizioni sono
 * adatte. Il worker non conosce repository specifici: delega a `PendingSyncManager`, così il
 * contratto di scheduling resta separato dalla logica di sincronizzazione.
 *
 * @param context contesto Android fornito da WorkManager
 * @param workerParameters parametri di esecuzione del worker
 * @sideEffects può inviare dati locali al remoto, aggiornare Room e scrivere log in caso
 * di errore
 * @threadSafety WorkManager gestisce istanze e concorrenza; la sync interna deve essere
 * idempotente
 */
class SyncWorker(
    context: Context,
    workerParameters: WorkerParameters,
) : CoroutineWorker(context, workerParameters) {

    /**
     * Esegue un tentativo di sincronizzazione dei dati pendenti.
     *
     * Se l'app non espone le dipendenze attese, il worker termina con successo: ritentare non
     * cambierebbe lo stato e produrrebbe lavoro inutile. Gli errori reali di sincronizzazione
     * invece chiedono retry, lasciando a WorkManager la politica di backoff.
     *
     * @return `Result.success` quando non resta lavoro immediato, `Result.retry` su errore
     * recuperabile
     * @sideEffects può sincronizzare dati, aggiornare stato locale e registrare errori su Logcat
     * @threadSafety eseguito da WorkManager fuori dal main thread
     */
    override suspend fun doWork(): Result {
        val pendingSyncManager = WorkerDependencyProvider.pendingSyncManager(applicationContext)
            ?: return Result.success()

        return try {
            pendingSyncManager.syncPendingData()
            Result.success()
        } catch (exception: Exception) {
            Log.e(TAG, "Pending sync failed", exception)
            Result.retry()
        }
    }

    private companion object {
        /**
         * Tag Logcat usato per diagnosticare errori della sincronizzazione in background.
         */
        const val TAG = "SyncWorker"
    }
}
