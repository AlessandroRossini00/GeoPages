package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.mapper.toDto
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseAuthService
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

class RemoteAuthRepository(
    private val authService: SupabaseAuthService,
    private val localAuthRepository: LocalAuthRepository,
) : AuthRepository {
    override val isRemoteAuthAvailable: Boolean = true

    override suspend fun hasRemoteSession(): Boolean =
        authService.currentUser() != null

    override suspend fun getCurrentUser(): UserProfile? {
        val remoteUser = authService.currentUser() ?: return localAuthRepository.getCurrentUser()
        return remoteUser.toUserProfile().also { profile ->
            saveProfile(profile)
        }
    }

    override suspend fun createLocalUser(userProfile: UserProfile) {
        saveProfile(userProfile)
    }

    override suspend fun signIn(email: String, password: String): UserProfile? {
        val remoteUser = authService.signIn(email = email, password = password) ?: return null
        return remoteUser.toUserProfile().also { profile ->
            saveProfile(profile)
        }
    }

    override suspend fun signUp(email: String, password: String, username: String): UserProfile? {
        val remoteUser = authService.signUp(email = email, password = password) ?: return null
        return remoteUser.toUserProfile(usernameOverride = username).also { profile ->
            saveProfile(profile)
        }
    }

    override suspend fun signInWithGoogle() {
        authService.signInWithGoogle()
    }

    override suspend fun signOut() {
        authService.signOut()
    }

    private suspend fun saveProfile(profile: UserProfile) {
        localAuthRepository.createLocalUser(profile)
        authService.upsertProfile(profile.toDto())
    }

    private fun io.github.jan.supabase.auth.user.UserInfo.toUserProfile(
        usernameOverride: String? = null,
    ): UserProfile =
        UserProfile(
            id = id,
            username = usernameOverride
                ?.takeIf { it.isNotBlank() }
                ?: email
                ?: "Utente",
            avatarUri = null,
            createdAt = System.currentTimeMillis(),
        )
}
