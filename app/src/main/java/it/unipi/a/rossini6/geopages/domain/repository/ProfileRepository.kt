package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.UserProfile

interface ProfileRepository {
    suspend fun getCurrentUser(): UserProfile?

    suspend fun getById(id: String): UserProfile?

    suspend fun getByUsername(username: String): UserProfile?

    suspend fun saveProfile(userProfile: UserProfile)
}
