package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.local.dao.UserProfileDao
import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toEntity
import it.unipi.a.rossini6.geopages.domain.model.UserProfile

class LocalAuthRepository(
    private val userProfileDao: UserProfileDao,
) {
    suspend fun getCurrentUser(): UserProfile? =
        userProfileDao.getCurrentUser()?.toDomain()

    suspend fun createLocalUser(userProfile: UserProfile) {
        userProfileDao.upsert(userProfile.toEntity())
    }
}
