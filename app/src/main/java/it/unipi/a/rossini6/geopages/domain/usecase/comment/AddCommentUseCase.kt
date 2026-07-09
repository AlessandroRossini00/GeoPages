package it.unipi.a.rossini6.geopages.domain.usecase.comment

import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository

/**
 * Coordina l'aggiunta di un commento a una pagina.
 *
 * Il use case mantiene nel dominio la validazione minima del testo: un commento vuoto
 * non viene nemmeno passato al repository, evitando scritture locali o sync remote prive
 * di valore applicativo.
 *
 * @param commentRepository repository responsabile della persistenza e della sync dei commenti
 * @sideEffects nessuno se il testo è vuoto; altrimenti delega al repository la scrittura del commento
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class AddCommentUseCase(
    private val commentRepository: CommentRepository,
) {
    /**
     * Aggiunge il commento se contiene testo significativo.
     *
     * @param comment commento di dominio già costruito dal chiamante
     * @return `true` se il commento è stato accettato e inviato al repository, `false` se il testo è vuoto
     * @throws Throwable se il repository fallisce durante salvataggio o sync immediata
     * @sideEffects può scrivere il commento localmente e richiedere una sincronizzazione remota
     * @threadSafety stateless; la gestione di concorrenza e duplicati dipende dal repository
     */
    suspend operator fun invoke(comment: Comment): Boolean {
        if (comment.text.isBlank()) return false

        commentRepository.addComment(comment)
        return true
    }
}
