package it.unipi.a.rossini6.geopages.workers

import android.content.Context
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.data.sync.PendingSyncManager

/**
 * Ponte DI tra WorkManager e il container applicativo.
 *
 * WorkManager crea i worker fuori dal normale flusso Fragment/ViewModel, quindi questo
 * oggetto recupera le dipendenze dal `GeoPagesApplication` senza introdurre una factory
 * custom o un framework DI solo per i job in background.
 *
 * @sideEffects nessuno diretto; espone dipendenze già create dall'applicazione
 * @threadSafety stateless; la sicurezza dipende dalle dipendenze restituite dal container
 */
object WorkerDependencyProvider {
    /**
     * Restituisce il manager responsabile della sincronizzazione pendente.
     *
     * Il valore può essere `null` quando il worker gira in un contesto non inizializzato come
     * `GeoPagesApplication`, ad esempio in scenari di test o bootstrap anomalo.
     *
     * @param context contesto Android fornito da WorkManager
     * @return `PendingSyncManager` dell'app oppure `null` se il container non è disponibile
     * @sideEffects nessuno
     * @threadSafety stateless
     */
    fun pendingSyncManager(context: Context): PendingSyncManager? {
        val application = context.applicationContext as? GeoPagesApplication ?: return null
        return application.appModule.pendingSyncManager
    }
}
