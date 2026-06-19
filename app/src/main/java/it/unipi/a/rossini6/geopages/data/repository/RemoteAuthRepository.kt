package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseAuthService
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository
/**
 * Repository che coordina sorgenti locali/remoto e implementa il contratto del dominio.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
class RemoteAuthRepository(
    private val authService: SupabaseAuthService,
    private val profileRepository: ProfileRepository,
) : AuthRepository {
    override val isRemoteAuthAvailable: Boolean = true

    override suspend fun hasRemoteSession(): Boolean =
        authService.validatedCurrentUser() != null

    override suspend fun signIn(email: String, password: String) {
        val remoteUser = authService.signIn(email = email, password = password)
            ?: throw IllegalStateException("Credenziali non valide.")
        profileRepository.getCurrentUser()
            ?: profileRepository.saveProfile(remoteUser.toUserProfile())
    }

    override suspend fun signUp(email: String, password: String, username: String) {
        val remoteUser = authService.signUp(email = email, password = password)
            ?: throw IllegalStateException("Registrazione avviata. Controlla la tua email se la conferma e attiva.")
        remoteUser.toUserProfile(usernameOverride = username).also { profile ->
            profileRepository.saveProfile(profile)
        }
    }

    override suspend fun signInWithGoogle() {
        authService.signInWithGoogle()
    }

    override suspend fun signInWithGoogleIdToken(idToken: String) {
        val remoteUser = authService.signInWithGoogleIdToken(idToken = idToken)
            ?: throw IllegalStateException("Accesso Google non completato.")
        profileRepository.getCurrentUser()
            ?: profileRepository.saveProfile(remoteUser.toUserProfile())
    }

    override suspend fun signOut() {
        authService.signOut()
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
            fullName = null,
            birthDate = null,
            avatarUri = null,
            createdAt = System.currentTimeMillis(),
        )
}
