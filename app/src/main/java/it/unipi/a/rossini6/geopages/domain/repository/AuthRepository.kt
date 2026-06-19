package it.unipi.a.rossini6.geopages.domain.repository
/**
 * Repository che definisce il contratto che il dominio usa senza conoscere l implementazione concreta.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
interface AuthRepository {
    val isRemoteAuthAvailable: Boolean

    suspend fun hasRemoteSession(): Boolean

    suspend fun signIn(email: String, password: String)

    suspend fun signUp(email: String, password: String, username: String)

    suspend fun signInWithGoogle()

    suspend fun signInWithGoogleIdToken(idToken: String)

    suspend fun signOut()
}
