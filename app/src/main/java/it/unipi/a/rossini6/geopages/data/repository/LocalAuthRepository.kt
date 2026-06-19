package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository
/**
 * Repository che coordina sorgenti locali/remoto e implementa il contratto del dominio.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
class LocalAuthRepository : AuthRepository {
    override val isRemoteAuthAvailable: Boolean = false

    override suspend fun hasRemoteSession(): Boolean = false

    override suspend fun signIn(email: String, password: String) = Unit

    override suspend fun signUp(email: String, password: String, username: String) = Unit

    override suspend fun signInWithGoogle() = Unit

    override suspend fun signInWithGoogleIdToken(idToken: String) = Unit

    override suspend fun signOut() = Unit
}
