package it.unipi.a.rossini6.geopages.workers

import android.content.Context
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.data.sync.PendingSyncManager
/**
 * Componente DI manuale che collega WorkManager alla sincronizzazione offline-first.
 * Centralizza la creazione delle dipendenze senza introdurre framework esterni.
 */
object WorkerDependencyProvider {
    fun pendingSyncManager(context: Context): PendingSyncManager? {
        val application = context.applicationContext as? GeoPagesApplication ?: return null
        return application.appModule.pendingSyncManager
    }
}
