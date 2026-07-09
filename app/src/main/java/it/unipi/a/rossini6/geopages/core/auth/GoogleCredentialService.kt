package it.unipi.a.rossini6.geopages.core.auth

import android.app.Activity
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/**
 * Incapsula il recupero di credenziali Google tramite Credential Manager.
 *
 * Il servizio restituisce solo l'id token: la validazione e la creazione della
 * sessione restano nel repository remoto, mantenendo questo componente limitato
 * all'integrazione Android/Google.
 */
class GoogleCredentialService(
    private val webClientId: String,
) {
    /**
     * Avvia il flusso nativo Google e restituisce l'id token ottenuto.
     *
     * Richiede un Web Client ID reale: usare il placeholder porterebbe a errori
     * poco leggibili dal provider, quindi viene controllato in anticipo.
     *
     * @param activity Activity necessaria per avviare flussi Android legati al ciclo di vita.
     * @return Token Google da inviare al backend/Supabase.
     * @throws IllegalStateException se il client id non è configurato o se la credenziale non è riconosciuta.
     */
    suspend fun getGoogleIdToken(activity: Activity): GoogleCredentialResult {
        check(isConfigured) {
            "Configura GOOGLE_WEB_CLIENT_ID in local.properties prima di usare Google nativo."
        }

        Log.d(TAG, "Requesting native Google credential")
        val googleOption = GetSignInWithGoogleOption.Builder(webClientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        val result = CredentialManager.create(activity).getCredential(
            context = activity,
            request = request,
        )
        val credential = result.credential
        if (
            credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
            Log.d(TAG, "Google credential received")
            return GoogleCredentialResult(
                idToken = googleCredential.idToken,
            )
        }

        Log.e(TAG, "Unexpected credential type: ${credential::class.java.name}")
        error("Credenziale Google non riconosciuta.")
    }

    /**
     * Indica se il servizio ha un Web Client ID utilizzabile.
     *
     * @return true quando il valore non è vuoto e non coincide con il placeholder di progetto.
     */
    val isConfigured: Boolean
        get() = webClientId.isNotBlank() && webClientId != DEFAULT_GOOGLE_WEB_CLIENT_ID

    private companion object {
        const val TAG = "GoogleCredential"
        const val DEFAULT_GOOGLE_WEB_CLIENT_ID = "DEFAULT_GOOGLE_WEB_CLIENT_ID"
    }
}
