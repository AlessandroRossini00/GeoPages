package it.unipi.a.rossini6.geopages.workers

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
/**
 * Sync Worker collega WorkManager alla sincronizzazione offline-first.
 */
class SyncWorker(
    context: Context,
    workerParameters: WorkerParameters,
) : CoroutineWorker(context, workerParameters) {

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
        const val TAG = "SyncWorker"
    }
}
