package it.unipi.a.rossini6.geopages.workers

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import it.unipi.a.rossini6.geopages.di.AppModule

class SyncWorker(
    context: Context,
    workerParameters: WorkerParameters,
) : CoroutineWorker(context, workerParameters) {

    override suspend fun doWork(): Result {
        val appModule = AppModule(applicationContext)
        val pendingSyncManager = appModule.pendingSyncManager ?: return Result.success()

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
