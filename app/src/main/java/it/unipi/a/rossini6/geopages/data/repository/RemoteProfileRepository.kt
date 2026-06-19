package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.core.network.NetworkMonitor
import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toDto
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseAuthService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseStorageService
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository
import io.github.jan.supabase.exceptions.HttpRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.util.Locale
/**
 * Repository che coordina sorgenti locali/remoto e implementa il contratto del dominio.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
class RemoteProfileRepository(
    private val authService: SupabaseAuthService,
    private val storageService: SupabaseStorageService,
    private val localProfileRepository: LocalProfileRepository,
    private val networkMonitor: NetworkMonitor,
) : ProfileRepository {
    override suspend fun getCurrentUser(): UserProfile? {
        val remoteUser = authService.validatedCurrentUser()
        if (remoteUser == null) {
            val localUser = localProfileRepository.getCurrentUser()
            // L app e offline-first dopo il primo login: se non c e rete ma
            // esiste un profilo locale, AuthGate deve far entrare l utente.
            if (!networkMonitor.isCurrentlyOnline() && localUser != null) {
                return localUser
            }
            // Se invece siamo online e Supabase non valida la sessione,
            // il profilo locale non basta: l utente deve tornare al login.
            localProfileRepository.clearCurrentUser()
            return null
        }

        val remoteProfile = getRemoteProfileByIdOrNull(remoteUser.id)
        if (remoteProfile != null) {
            localProfileRepository.saveProfile(remoteProfile)
            localProfileRepository.setCurrentUser(remoteProfile.id)
            return remoteProfile
        }

        val localRemoteProfile = localProfileRepository.getById(remoteUser.id)
        if (localRemoteProfile != null) {
            localProfileRepository.setCurrentUser(localRemoteProfile.id)
            return localRemoteProfile
        }

        val draftProfile = UserProfile(
            id = remoteUser.id,
            username = remoteUser.email
                ?.substringBefore("@")
                ?.replace(Regex("[^A-Za-z0-9_]"), "_")
                ?.lowercase(Locale.US)
                .orEmpty(),
            fullName = null,
            birthDate = null,
            avatarUri = null,
            createdAt = System.currentTimeMillis(),
        )
        localProfileRepository.saveProfile(draftProfile)
        localProfileRepository.setCurrentUser(draftProfile.id)
        return draftProfile
    }

    override suspend fun getByUsername(username: String): UserProfile? =
        getRemoteProfileByUsernameOrNull(username.trim())

    override suspend fun getById(id: String): UserProfile? =
        localProfileRepository.getById(id)
            ?: getRemoteProfileByIdOrNull(id)
            ?.also { profile -> localProfileRepository.saveProfile(profile) }

    override suspend fun saveProfile(userProfile: UserProfile) {
        localProfileRepository.saveProfile(userProfile)
        localProfileRepository.setCurrentUser(userProfile.id)
        runCatching {
            val remoteProfile = userProfile.avatarUri
                ?.let { avatarUri ->
                    userProfile.copy(
                        avatarUri = storageService.uploadAvatar(
                            userId = userProfile.id,
                            avatarUri = avatarUri,
                        ),
                    )
                }
                ?: userProfile
            localProfileRepository.saveProfile(remoteProfile)
            localProfileRepository.setCurrentUser(remoteProfile.id)
            authService.upsertProfile(remoteProfile.toDto())
        }.onFailure { error ->
            // Il salvataggio locale e gia avvenuto. Se manca solo la rete,
            // non blocchiamo l utente: la parte remota verra riprovata quando possibile.
            if (!error.isNetworkUnavailable()) {
                throw error
            }
        }
    }

    private suspend fun getRemoteProfileByIdOrNull(id: String): UserProfile? =
        try {
            authService.getProfileById(id)?.toDomain()
        } catch (_: HttpRequestException) {
            null
        } catch (_: HttpRequestTimeoutException) {
            null
        }

    private suspend fun getRemoteProfileByUsernameOrNull(username: String): UserProfile? =
        try {
            authService.getProfileByUsername(username)?.toDomain()
        } catch (_: HttpRequestException) {
            null
        } catch (_: HttpRequestTimeoutException) {
            null
        }

    private fun Throwable.isNetworkUnavailable(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            val message = current.message.orEmpty()
            if (
                message.contains("Unable to resolve host", ignoreCase = true) ||
                message.contains("No address associated with hostname", ignoreCase = true) ||
                current is java.net.UnknownHostException ||
                current is HttpRequestTimeoutException
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }
}
