package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.core.utils.IdGenerator
import it.unipi.a.rossini6.geopages.domain.model.UserProfile

/**
 * Recupera l'utente locale corrente o crea un profilo provvisorio.
 *
 * Questo use case mantiene fluido il primo avvio offline: l'app può creare contenuti
 * locali anche prima che l'utente completi onboarding o autenticazione remota.
 *
 * @param getCurrentUser use case usato per leggere il profilo corrente
 * @param createLocalUser use case usato per salvare il profilo locale appena creato
 * @sideEffects crea e salva un profilo locale solo quando non esiste già un utente corrente
 * @threadSafety stateless; chiamate concorrenti possono creare duplicati se il repository
 * non protegge l'invariante a livello di storage
 */
class GetOrCreateLocalUserUseCase(
    private val getCurrentUser: GetCurrentUserUseCase,
    private val createLocalUser: CreateLocalUserUseCase,
) {
    /**
     * Restituisce un profilo utente utilizzabile dal flusso locale.
     *
     * @return profilo corrente se presente, altrimenti un nuovo profilo locale provvisorio
     * @throws Throwable se lettura o salvataggio del profilo falliscono
     * @sideEffects può salvare un nuovo profilo locale
     * @threadSafety stateless; la deduplicazione dipende dal repository sottostante
     */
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
