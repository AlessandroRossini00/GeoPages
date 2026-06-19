package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.local.dao.UserProfileDao
import it.unipi.a.rossini6.geopages.data.local.cache.CurrentUserStore
import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toEntity
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository
/**
 * Repository che coordina sorgenti locali/remoto e implementa il contratto del dominio.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
class LocalProfileRepository(
    private val userProfileDao: UserProfileDao,
    private val currentUserStore: CurrentUserStore,
) : ProfileRepository {
    override suspend fun getCurrentUser(): UserProfile? =
        currentUserStore.getCurrentUserId()
            ?.let { userId -> userProfileDao.getById(userId) }
            ?.toDomain()
            ?: userProfileDao.getCurrentUser()?.toDomain()

    override suspend fun getById(id: String): UserProfile? =
        userProfileDao.getById(id)?.toDomain()

    override suspend fun getByUsername(username: String): UserProfile? =
        userProfileDao.getByUsername(username.trim())?.toDomain()

    override suspend fun saveProfile(userProfile: UserProfile) {
        if (userProfile.username.isNotBlank()) {
            userProfileDao.deleteByUsernameExcept(
                username = userProfile.username,
                currentUserId = userProfile.id,
            )
        }
        userProfileDao.upsert(userProfile.toEntity())
    }

    fun setCurrentUser(userId: String) {
        currentUserStore.setCurrentUserId(userId)
    }

    fun clearCurrentUser() {
        currentUserStore.clear()
    }
}
