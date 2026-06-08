package it.unipi.a.rossini6.geopages

import android.app.Application
import it.unipi.a.rossini6.geopages.di.AppModule

class GeoPagesApplication : Application() {
    val appModule: AppModule by lazy {
        AppModule(applicationContext)
    }

    override fun onCreate() {
        super.onCreate()
        appModule.schedulePeriodicSync()
    }
}
