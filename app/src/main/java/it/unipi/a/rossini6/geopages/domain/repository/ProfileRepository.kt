package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
/**
 * Repository che definisce il contratto che il dominio usa senza conoscere l implementazione concreta.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
interface ProfileRepository {
    suspend fun getCurrentUser(): UserProfile?

    suspend fun getById(id: String): UserProfile?

    suspend fun getByUsername(username: String): UserProfile?

    suspend fun saveProfile(userProfile: UserProfile)
}
