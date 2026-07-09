package it.unipi.a.rossini6.geopages

import android.app.Application
import it.unipi.a.rossini6.geopages.di.AppModule

/**
 * Entry point applicativo di GeoPages.
 *
 * Espone il container DI manuale e inizializza la sincronizzazione periodica. Tenere questa
 * responsabilità nell'`Application` evita di legare job globali al lifecycle di una singola
 * Activity o schermata.
 *
 * @sideEffects crea il container applicativo e pianifica la sync periodica offline-first
 * @threadSafety creato dal framework Android sul main thread; `appModule` è lazy e condiviso
 */
class GeoPagesApplication : Application() {
    /**
     * Container manuale delle dipendenze condivise dall'app.
     *
     * Viene creato pigramente per non inizializzare database, servizi e repository prima che
     * qualcuno ne abbia davvero bisogno.
     */
    val appModule: AppModule by lazy {
        AppModule(applicationContext)
    }

    /**
     * Inizializza il lavoro applicativo globale.
     *
     * La sync periodica viene schedulata una sola volta all'avvio del processo e poi gestita da
     * WorkManager anche quando l'utente non sta usando una schermata specifica.
     *
     * @sideEffects può registrare un job periodico di sincronizzazione
     * @threadSafety chiamato dal framework Android sul main thread
     */
    override fun onCreate() {
        super.onCreate()
        appModule.schedulePeriodicSync()
    }
}
