package it.unipi.a.rossini6.geopages.domain.usecase.comment

import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository
import kotlinx.coroutines.flow.Flow

/**
 * Espone i commenti osservabili di una pagina.
 *
 * Il use case restituisce direttamente il `Flow` del repository perché la UI deve
 * reagire sia ai commenti locali sia agli aggiornamenti arrivati da refresh remoto.
 *
 * @param commentRepository repository che fornisce la sorgente osservabile dei commenti
 * @sideEffects nessuno finché il Flow restituito non viene raccolto
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class GetPageCommentsUseCase(
    private val commentRepository: CommentRepository,
) {
    /**
     * Osserva la lista dei commenti associati alla pagina indicata.
     *
     * @param pageId identificativo della pagina di cui osservare i commenti
     * @return stream dei commenti della pagina
     * @sideEffects nessuno finché il Flow non viene raccolto
     * @threadSafety sicuro per più collector se il repository sottostante lo supporta
     */
    operator fun invoke(pageId: String): Flow<List<Comment>> =
        commentRepository.getPageComments(pageId)
}
