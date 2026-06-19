package it.unipi.a.rossini6.geopages.core.auth

import android.app.Activity
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
/**
 * Google Credential Service incapsula il supporto a Google Sign-In nativo e ai risultati delle credenziali.
 */
class GoogleCredentialService(
    private val webClientId: String,
) {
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

    val isConfigured: Boolean
        get() = webClientId.isNotBlank() && webClientId != DEFAULT_GOOGLE_WEB_CLIENT_ID

    private companion object {
        const val TAG = "GoogleCredential"
        const val DEFAULT_GOOGLE_WEB_CLIENT_ID = "DEFAULT_GOOGLE_WEB_CLIENT_ID"
    }
}
