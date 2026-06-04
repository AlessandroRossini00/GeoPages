package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.local.dao.UserProfileDao
import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toEntity
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

class LocalAuthRepository(
    private val userProfileDao: UserProfileDao,
) : AuthRepository {
    override val isRemoteAuthAvailable: Boolean = false

    override suspend fun hasRemoteSession(): Boolean = false

    override suspend fun getCurrentUser(): UserProfile? =
        userProfileDao.getCurrentUser()?.toDomain()

    override suspend fun createLocalUser(userProfile: UserProfile) {
        userProfileDao.upsert(userProfile.toEntity())
    }

    override suspend fun signIn(email: String, password: String): UserProfile? =
        getCurrentUser()

    override suspend fun signUp(email: String, password: String, username: String): UserProfile? =
        getCurrentUser()

    override suspend fun signInWithGoogle() = Unit

    override suspend fun signOut() = Unit
}
