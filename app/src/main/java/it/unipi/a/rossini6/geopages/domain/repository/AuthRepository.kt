package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.UserProfile

interface AuthRepository {
    val isRemoteAuthAvailable: Boolean

    suspend fun hasRemoteSession(): Boolean

    suspend fun getCurrentUser(): UserProfile?

    suspend fun createLocalUser(userProfile: UserProfile)

    suspend fun signIn(email: String, password: String): UserProfile?

    suspend fun signUp(email: String, password: String, username: String): UserProfile?

    suspend fun signInWithGoogle()

    suspend fun signOut()
}
