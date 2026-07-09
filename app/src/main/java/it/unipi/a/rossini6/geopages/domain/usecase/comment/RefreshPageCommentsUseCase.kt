package it.unipi.a.rossini6.geopages.domain.usecase.comment

import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository

/**
 * Richiede l'aggiornamento dei commenti di una pagina dalla sorgente remota.
 *
 * Il use case tiene il refresh fuori dai ViewModel: la UI chiede un aggiornamento,
 * mentre il repository decide se esiste una sorgente remota e come preservare eventuali
 * commenti locali ancora in attesa di sync.
 *
 * @param commentRepository repository responsabile di refresh e cache locale dei commenti
 * @sideEffects nessuno direttamente; delega al repository l'aggiornamento della cache
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class RefreshPageCommentsUseCase(
    private val commentRepository: CommentRepository,
) {
    /**
     * Aggiorna i commenti della pagina indicata.
     *
     * @param pageId identificativo della pagina da aggiornare
     * @throws Throwable se il repository fallisce durante fetch remoto, mapping o aggiornamento cache
     * @sideEffects può aggiornare la cache locale dei commenti sincronizzati
     * @threadSafety stateless; la concorrenza del refresh dipende dal repository sottostante
     */
    suspend operator fun invoke(pageId: String) {
        commentRepository.refreshPageComments(pageId)
    }
}
