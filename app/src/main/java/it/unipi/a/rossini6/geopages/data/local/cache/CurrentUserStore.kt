package it.unipi.a.rossini6.geopages.data.local.cache

import android.content.Context
import androidx.core.content.edit

/**
 * Piccolo store locale per ricordare quale profilo è attivo sul dispositivo.
 *
 * Non rappresenta autenticazione remota: serve solo a riaprire l'app sullo stesso
 * utente quando Room contiene più profili o quando il dispositivo è offline.
 *
 * @param context contesto Android usato tramite `applicationContext` per non trattenere
 * riferimenti a Activity o Fragment
 * @sideEffects apre un file SharedPreferences privato dell'app
 * @threadSafety sicura per l'uso nel singolo processo dell'app; SharedPreferences serializza
 * internamente le scritture applicate con `edit`
 */
class CurrentUserStore(
    context: Context,
) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    /**
     * Legge l'id del profilo considerato corrente.
     *
     * @return id utente salvato nelle preferenze, oppure `null` se non è stato scelto
     * @sideEffects nessuno
     * @threadSafety sicura per letture concorrenti nel singolo processo dell'app
     */
    fun getCurrentUserId(): String? =
        preferences.getString(KEY_CURRENT_USER_ID, null)

    /**
     * Salva l'id del profilo corrente.
     *
     * @param userId identificativo del profilo attivo
     * @sideEffects aggiorna le SharedPreferences dell'app
     * @threadSafety sicura nel singolo processo dell'app; in caso di scritture concorrenti
     * resta valido l'ultimo valore applicato
     */
    fun setCurrentUserId(userId: String) {
        preferences.edit() {
            putString(KEY_CURRENT_USER_ID, userId)
        }
    }

    /**
     * Rimuove il riferimento al profilo corrente.
     *
     * @sideEffects aggiorna le SharedPreferences dell'app
     * @threadSafety sicura nel singolo processo dell'app; in caso di scritture concorrenti
     * resta valida l'ultima operazione applicata
     */
    fun clear() {
        preferences.edit() {
            remove(KEY_CURRENT_USER_ID)
        }
    }

    private companion object {
        /**
         * Nome del file SharedPreferences che contiene solo lo stato del profilo corrente.
         *
         * Tenerlo separato da altre preferenze evita collisioni di chiavi e rende più semplice
         * cancellare o migrare questo stato senza toccare impostazioni non correlate.
         */
        const val PREFERENCES_NAME = "geopages_current_user"

        /**
         * Chiave che conserva l'id del profilo attivo sul dispositivo.
         *
         * Deve restare stabile tra versioni dell'app: cambiarla senza migration farebbe
         * perdere il riferimento all'utente locale corrente.
         */
        const val KEY_CURRENT_USER_ID = "current_user_id"
    }
}
