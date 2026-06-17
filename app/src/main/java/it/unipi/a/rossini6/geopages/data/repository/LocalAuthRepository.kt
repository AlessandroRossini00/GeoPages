package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

class LocalAuthRepository : AuthRepository {
    override val isRemoteAuthAvailable: Boolean = false

    override suspend fun hasRemoteSession(): Boolean = false

    override suspend fun signIn(email: String, password: String) = Unit

    override suspend fun signUp(email: String, password: String, username: String) = Unit

    override suspend fun signInWithGoogle() = Unit

    override suspend fun signInWithGoogleIdToken(idToken: String) = Unit

    override suspend fun signOut() = Unit
}
