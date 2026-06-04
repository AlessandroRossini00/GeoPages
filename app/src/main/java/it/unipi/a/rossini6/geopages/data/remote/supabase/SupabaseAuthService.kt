package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.OAuthProvider
import io.github.jan.supabase.auth.providers.invoke
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.UserProfileDto

class SupabaseAuthService(
    private val client: SupabaseClient,
) {
    fun currentUser(): UserInfo? =
        client.auth.currentUserOrNull()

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
        client.auth.signInWith(OAuthProvider("google"))
    }

    suspend fun signOut() {
        client.auth.signOut()
    }

    suspend fun upsertProfile(profile: UserProfileDto) {
        client.from(TABLE_PROFILES).upsert(profile)
    }

    private companion object {
        const val TABLE_PROFILES = "profiles"
    }
}
