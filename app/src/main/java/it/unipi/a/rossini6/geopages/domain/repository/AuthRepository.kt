package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.UserProfile

interface AuthRepository {
    suspend fun getCurrentUser(): UserProfile?

    suspend fun createLocalUser(userProfile: UserProfile)
}
