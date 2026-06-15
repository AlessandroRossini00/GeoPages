package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.local.dao.UserProfileDao
import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toEntity
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository

class LocalProfileRepository(
    private val userProfileDao: UserProfileDao,
) : ProfileRepository {
    override suspend fun getCurrentUser(): UserProfile? =
        userProfileDao.getCurrentUser()?.toDomain()

    override suspend fun getById(id: String): UserProfile? =
        userProfileDao.getById(id)?.toDomain()

    override suspend fun getByUsername(username: String): UserProfile? =
        userProfileDao.getByUsername(username.trim())?.toDomain()

    override suspend fun saveProfile(userProfile: UserProfile) {
        userProfileDao.upsert(userProfile.toEntity())
    }
}
