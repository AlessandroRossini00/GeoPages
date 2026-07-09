package it.unipi.a.rossini6.geopages.domain.usecase.favorite

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository
import kotlinx.coroutines.flow.Flow

/**
 * Espone le pagine salvate tra i preferiti da un utente.
 *
 * Il use case restituisce pagine di dominio, non record tecnici di preferito, perché la
 * schermata preferiti deve mostrare contenuti navigabili. La relazione utente-pagina resta
 * incapsulata nel repository.
 *
 * @param favoriteRepository repository che risolve la relazione preferiti e le pagine associate
 * @sideEffects nessuno finché il Flow restituito non viene raccolto
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class GetFavoritePagesUseCase(
    private val favoriteRepository: FavoriteRepository,
) {
    /**
     * Osserva le pagine preferite dell'utente indicato.
     *
     * @param userId identificativo dell'utente proprietario dei preferiti
     * @return stream delle pagine salvate tra i preferiti
     * @sideEffects nessuno finché il Flow non viene raccolto
     * @threadSafety sicuro per più collector se il repository sottostante lo supporta
     */
    operator fun invoke(userId: String): Flow<List<DiaryPage>> =
        favoriteRepository.getFavoritePages(userId)
}
