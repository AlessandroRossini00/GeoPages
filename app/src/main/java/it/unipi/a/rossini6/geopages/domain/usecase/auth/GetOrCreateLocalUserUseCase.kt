package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.core.utils.IdGenerator
import it.unipi.a.rossini6.geopages.domain.model.UserProfile

class GetOrCreateLocalUserUseCase(
    private val getCurrentUser: GetCurrentUserUseCase,
    private val createLocalUser: CreateLocalUserUseCase,
) {
    suspend operator fun invoke(): UserProfile {
        val existingUser = getCurrentUser()
        if (existingUser != null) return existingUser

        val newUser = UserProfile(
            id = IdGenerator.generateId(),
            username = "Utente locale",
            fullName = null,
            birthDate = null,
            avatarUri = null,
            createdAt = System.currentTimeMillis(),
        )
        createLocalUser(newUser)
        return newUser
    }
}
