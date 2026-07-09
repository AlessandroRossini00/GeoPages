package it.unipi.a.rossini6.geopages.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Osserva la connettività validata del dispositivo.
 *
 * Nel flusso offline-first non basta sapere che esiste una rete: serve anche che
 * Android la consideri validata, altrimenti una captive portal o una rete senza
 * Internet farebbe partire sincronizzazioni destinate a fallire.
 */
class NetworkMonitor(
    context: Context,
) {
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    /**
     * Flusso dello stato online corrente.
     *
     * Emette subito il valore iniziale e poi aggiorna solo quando cambia davvero,
     * riducendo refresh e sync ridondanti.
     */
    val isOnline: Flow<Boolean> = callbackFlow {
        trySend(connectivityManager.isCurrentlyOnline())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(connectivityManager.isCurrentlyOnline())
            }

            override fun onLost(network: Network) {
                trySend(connectivityManager.isCurrentlyOnline())
            }

            // Le caratteristiche della rete cambiano
            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                trySend(connectivityManager.isCurrentlyOnline())
            }
        }

        connectivityManager.registerDefaultNetworkCallback(callback)
        awaitClose { connectivityManager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    /**
     * Restituisce lo stato online in modo sincrono.
     *
     * @return true solo se la rete attiva dichiara Internet ed è validata da Android.
     */
    fun isCurrentlyOnline(): Boolean =
        connectivityManager.isCurrentlyOnline()

    private fun ConnectivityManager.isCurrentlyOnline(): Boolean {
        val network = activeNetwork ?: return false
        val capabilities = getNetworkCapabilities(network) ?: return false
        // NET_CAPABILITY_VALIDATED evita falsi positivi quando la rete è collegata
        // ma non ha accesso reale a Internet.
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
