package it.unipi.a.rossini6.geopages.data.sync

import android.util.Log
import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository
import it.unipi.a.rossini6.geopages.data.repository.RemoteDiaryRepository

/**
 * Orchestratore della sincronizzazione differita dei record locali.
 *
 * Il manager non decide quando partire: viene invocato da worker o trigger di
 * rete. Il suo compito è svuotare le code `PENDING_UPLOAD`/`PENDING_DELETE`
 * preservando il più possibile il progresso anche quando un gruppo fallisce.
 *
 * @param localRepository repository Room da cui leggere i record pendenti e su cui confermare la sync
 * @param remoteRepository repository Supabase usato per replay remoto di upload e delete
 * @param ensureAuthenticatedSession controllo eseguito prima della sync per evitare chiamate
 * remote destinate a fallire per assenza di sessione Auth
 * @sideEffects legge record pendenti da Room, scrive su Supabase e aggiorna lo stato locale
 * dei record sincronizzati
 * @threadSafety non mantiene stato mutabile, ma invocazioni parallele possono duplicare lavoro
 * remoto; usare un Worker univoco a monte
 */
class PendingSyncManager(
    private val localRepository: LocalDiaryRepository,
    private val remoteRepository: RemoteDiaryRepository,
    private val ensureAuthenticatedSession: suspend () -> Boolean = { true },
) {
    /**
     * Sincronizza tutti i gruppi di dati pendenti.
     *
     * Contesto: prima di toccare Supabase verifichiamo che esista una sessione
     * autenticata, perché le policy RLS rifiuterebbero upload e upsert. Ogni
     * gruppo è isolato: il fallimento di una pagina non deve impedire, per
     * esempio, il replay dei preferiti.
     *
     * @throws IllegalStateException se la sessione remota non è disponibile o se
     * almeno un gruppo fallisce; il chiamante deve ritentare più tardi
     * @sideEffects modifica Room e Supabase; può caricare media tramite repository remoto
     * @threadSafety progettato per esecuzione seriale; chiamate concorrenti possono ripetere
     * la stessa operazione remota
     */
    suspend fun syncPendingData() {
        if (!ensureAuthenticatedSession()) {
            error("Sessione Supabase non disponibile: sincronizzazione rimandata.")
        }

        // IMPORTANTE:
        // Manteniamo i gruppi indipendenti per massimizzare il progresso. Una
        // singola pagina con media non leggibile non deve bloccare commenti o
        // preferiti che potrebbero sincronizzarsi correttamente.
        var hasFailure = false
        if (!syncDiaries()) hasFailure = true
        if (!syncPages()) hasFailure = true
        if (!syncComments()) hasFailure = true
        if (!syncFavoriteUploads()) hasFailure = true
        if (!syncFavoriteDeletes()) hasFailure = true

        if (hasFailure) {
            error("Sincronizzazione parziale: alcuni elementi verranno ritentati.")
        }
    }

    /**
     * Sincronizza i diari locali creati offline.
     *
     * Ogni diario viene gestito separatamente per permettere agli altri record di procedere
     * anche se una cover locale non è più leggibile o un singolo upload fallisce.
     *
     * @return `true` se tutti i diari pendenti sono stati sincronizzati, `false` se almeno uno fallisce
     * @sideEffects può caricare cover su Storage, fare upsert remoto e marcare diari come `SYNCED`
     * @threadSafety progettato per esecuzione seriale; retry concorrenti possono ripetere upload idempotenti
     */
    private suspend fun syncDiaries(): Boolean {
        var didSucceed = true
        localRepository.getPendingDiaries().forEach { diary ->
            runCatching {
                val syncedDiary = remoteRepository.upsertDiary(diary)
                // Il repository remoto restituisce URI locali normalizzati dopo
                // upload/download media; salvarli evita che la UI debba gestire URL.
                localRepository.markDiarySynced(syncedDiary)
            }.onFailure { error ->
                didSucceed = false
                Log.e(TAG, "Failed to sync diary ${diary.id}", error)
            }
        }
        return didSucceed
    }

    /**
     * Sincronizza le pagine locali create offline.
     *
     * Le pagine possono includere immagine o audio: il repository remoto normalizza quei
     * media prima dell'upsert della tabella `diary_pages`.
     *
     * @return `true` se tutte le pagine pendenti sono state sincronizzate, `false` se almeno una fallisce
     * @sideEffects può caricare media su Storage, fare upsert remoto e marcare pagine come `SYNCED`
     * @threadSafety progettato per esecuzione seriale; retry concorrenti possono ripetere upload idempotenti
     */
    private suspend fun syncPages(): Boolean {
        var didSucceed = true
        localRepository.getPendingPages().forEach { page ->
            runCatching {
                val syncedPage = remoteRepository.upsertPage(page)
                localRepository.markPageSynced(syncedPage)
            }.onFailure { error ->
                didSucceed = false
                Log.e(TAG, "Failed to sync page ${page.id}", error)
            }
        }
        return didSucceed
    }

    /**
     * Sincronizza i commenti locali creati offline.
     *
     * I commenti non richiedono Storage: il replay consiste nell'upsert remoto e nella
     * conferma dello stato locale.
     *
     * @return `true` se tutti i commenti pendenti sono stati sincronizzati, `false` se almeno uno fallisce
     * @sideEffects fa upsert remoto e marca commenti come `SYNCED`
     * @threadSafety progettato per esecuzione seriale; retry concorrenti possono ripetere upsert idempotenti
     */
    private suspend fun syncComments(): Boolean {
        var didSucceed = true
        localRepository.getPendingComments().forEach { comment ->
            runCatching {
                remoteRepository.upsertComment(comment)
                localRepository.markCommentSynced(comment.id)
            }.onFailure { error ->
                didSucceed = false
                Log.e(TAG, "Failed to sync comment ${comment.id}", error)
            }
        }
        return didSucceed
    }

    /**
     * Sincronizza i preferiti creati o riattivati offline.
     *
     * Usa upsert remoto perché la stessa relazione utente-pagina può essere ritentata più
     * volte senza creare duplicati logici.
     *
     * @return `true` se tutti gli upload preferiti sono stati sincronizzati, `false` se almeno uno fallisce
     * @sideEffects fa upsert remoto e marca preferiti come `SYNCED`
     * @threadSafety progettato per esecuzione seriale; retry concorrenti possono ripetere upsert idempotenti
     */
    private suspend fun syncFavoriteUploads(): Boolean {
        var didSucceed = true
        localRepository.getPendingFavoriteUploads().forEach { favorite ->
            runCatching {
                remoteRepository.upsertFavorite(favorite)
                localRepository.markFavoriteSynced(favorite.id)
            }.onFailure { error ->
                didSucceed = false
                Log.e(TAG, "Failed to sync favorite upload ${favorite.id}", error)
            }
        }
        return didSucceed
    }

    /**
     * Sincronizza le rimozioni di preferiti effettuate offline.
     *
     * La cancellazione locale definitiva avviene solo dopo la delete remota riuscita: prima
     * di quel momento il record resta in Room come promemoria dell'operazione pendente.
     *
     * @return `true` se tutte le delete preferiti sono state sincronizzate, `false` se almeno una fallisce
     * @sideEffects elimina preferiti da Supabase e poi li rimuove definitivamente da Room
     * @threadSafety progettato per esecuzione seriale; retry concorrenti possono ripetere delete idempotenti
     */
    private suspend fun syncFavoriteDeletes(): Boolean {
        var didSucceed = true
        localRepository.getPendingFavoriteDeletes().forEach { favorite ->
            runCatching {
                remoteRepository.deleteFavorite(
                    userId = favorite.userId,
                    pageId = favorite.pageId,
                )
                localRepository.hardDeleteFavorite(
                    userId = favorite.userId,
                    pageId = favorite.pageId,
                )
            }.onFailure { error ->
                didSucceed = false
                Log.e(TAG, "Failed to sync favorite delete ${favorite.id}", error)
            }
        }
        return didSucceed
    }

    private companion object {
        /**
         * Tag usato per aggregare nei log gli errori del ciclo di sync differita.
         *
         * Deve restare corto e stabile per rendere filtrabile la diagnostica dei worker.
         */
        const val TAG = "PendingSyncManager"
    }
}
