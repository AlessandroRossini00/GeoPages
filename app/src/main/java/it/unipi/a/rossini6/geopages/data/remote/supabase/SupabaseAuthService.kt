package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.OAuthProvider
import io.github.jan.supabase.auth.providers.invoke
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.UserProfileDto
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.util.Locale
/**
 * Supabase Auth Service isola le chiamate Supabase dietro un servizio dedicato.
 */
class SupabaseAuthService(
    private val client: SupabaseClient,
) {
    fun currentUser(): UserInfo? =
        client.auth.currentUserOrNull()

    suspend fun validatedCurrentUser(): UserInfo? {
        prepareAuthSession()
        val localUser = currentUser() ?: return null
        return try {
            client.auth.retrieveUserForCurrentSession(updateSession = true)
        } catch (error: HttpRequestException) {
            // Offline non significa logout: se la sessione locale esiste,
            // la manteniamo e lasciamo l app funzionare con i dati Room.
            if (error.isNetworkUnavailable()) {
                return localUser
            }
            // Errori remoti reali invalidano la sessione per evitare accessi fantasma.
            client.auth.clearSession()
            null
        } catch (_: HttpRequestTimeoutException) {
            localUser
        } catch (_: Exception) {
            client.auth.clearSession()
            null
        }
    }

    suspend fun signIn(email: String, password: String): UserInfo? {
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
        return currentUser()
    }

    suspend fun signUp(email: String, password: String): UserInfo? {
        client.auth.signUpWith(Email) {
            this.email = email
            this.password = password
        }
        return currentUser()
    }

    suspend fun signInWithGoogle() {
        prepareAuthSession()
        client.auth.signInWith(
            provider = OAuthProvider("google"),
            redirectUrl = SupabaseClientProvider.AUTH_DEEPLINK_URL,
        ) {
            queryParams["prompt"] = "select_account"
        }
    }

    suspend fun signInWithGoogleIdToken(idToken: String): UserInfo? {
        prepareAuthSession()
        client.auth.signInWith(IDToken) {
            this.idToken = idToken
            provider = Google
        }
        return currentUser()
    }

    suspend fun signOut() {
        client.auth.signOut()
    }

    suspend fun upsertProfile(profile: UserProfileDto) {
        client.from(TABLE_PROFILES).upsert(profile)
    }

    suspend fun getProfileByUsername(username: String): UserProfileDto? =
        client.from(TABLE_PROFILES)
            .select {
                filter {
                    eq("username", username.trim().lowercase(Locale.US))
                }
            }
            .decodeSingleOrNull<UserProfileDto>()

    suspend fun getProfileById(id: String): UserProfileDto? =
        client.from(TABLE_PROFILES)
            .select {
                filter {
                    eq("id", id)
                }
            }
            .decodeSingleOrNull()

    private suspend fun prepareAuthSession() {
        client.auth.awaitInitialization()
        if (client.auth.currentSessionOrNull() == null) {
            // Supabase conserva la sessione su storage: al riavvio va ricaricata
            // prima di decidere se mandare l utente al login.
            runCatching { client.auth.loadFromStorage() }
        }
    }

    private fun Throwable.isNetworkUnavailable(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            val message = current.message.orEmpty()
            if (
                message.contains("Unable to resolve host", ignoreCase = true) ||
                message.contains("No address associated with hostname", ignoreCase = true) ||
                current is java.net.UnknownHostException
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private companion object {
        const val TABLE_PROFILES = "profiles"
    }
}
