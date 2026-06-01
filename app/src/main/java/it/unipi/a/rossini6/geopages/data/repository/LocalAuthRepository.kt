package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.local.dao.UserProfileDao
import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toEntity
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

class LocalAuthRepository(
    private val userProfileDao: UserProfileDao,
) : AuthRepository {
    override suspend fun getCurrentUser(): UserProfile? =
        userProfileDao.getCurrentUser()?.toDomain()

    override suspend fun createLocalUser(userProfile: UserProfile) {
        userProfileDao.upsert(userProfile.toEntity())
    }
}
