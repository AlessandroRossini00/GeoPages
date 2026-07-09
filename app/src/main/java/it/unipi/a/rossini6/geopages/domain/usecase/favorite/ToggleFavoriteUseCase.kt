package it.unipi.a.rossini6.geopages.domain.usecase.favorite

import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository

/**
 * Inverte lo stato preferito di una pagina per un utente.
 *
 * Il use case rappresenta l'azione applicativa "salva/rimuovi dai preferiti" senza
 * esporre alla UI se il repository usa insert, riattivazione o cancellazione logica per
 * supportare il flusso offline-first.
 *
 * @param favoriteRepository repository responsabile della relazione utente-pagina
 * @sideEffects delega al repository la modifica della relazione preferito
 * @threadSafety stateless; la gestione di concorrenza e idempotenza dipende dal repository
 */
class ToggleFavoriteUseCase(
    private val favoriteRepository: FavoriteRepository,
) {
    /**
     * Esegue il toggle del preferito.
     *
     * @param userId identificativo dell'utente proprietario del preferito
     * @param pageId identificativo della pagina da salvare o rimuovere
     * @return `true` se dopo l'operazione la pagina è preferita, `false` se non lo è
     * @throws Throwable se il repository fallisce durante lettura, scrittura o sync immediata
     * @sideEffects può creare, riattivare o marcare per rimozione la relazione preferito
     * @threadSafety stateless; la risoluzione di toggle concorrenti dipende dal repository
     */
    suspend operator fun invoke(userId: String, pageId: String): Boolean =
        favoriteRepository.toggleFavorite(userId = userId, pageId = pageId)
}
