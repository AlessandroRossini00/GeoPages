package it.unipi.a.rossini6.geopages.domain.usecase.favorite

import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository

/**
 * Richiede l'aggiornamento dei preferiti dell'utente dalla sorgente remota.
 *
 * Il refresh resta dietro un use case perché la UI non deve conoscere se i preferiti
 * arrivano solo da Room o da una strategia offline-first con merge e pending locali.
 *
 * @param favoriteRepository repository responsabile di refresh e cache locale dei preferiti
 * @sideEffects nessuno direttamente; delega al repository l'aggiornamento della cache
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class RefreshFavoritePagesUseCase(
    private val favoriteRepository: FavoriteRepository,
) {
    /**
     * Aggiorna le pagine preferite dell'utente indicato.
     *
     * @param userId identificativo dell'utente proprietario dei preferiti
     * @throws Throwable se il repository fallisce durante fetch remoto, mapping o aggiornamento cache
     * @sideEffects può aggiornare la cache locale dei preferiti sincronizzati
     * @threadSafety stateless; la concorrenza del refresh dipende dal repository sottostante
     */
    suspend operator fun invoke(userId: String) {
        favoriteRepository.refreshFavoritePages(userId)
    }
}
