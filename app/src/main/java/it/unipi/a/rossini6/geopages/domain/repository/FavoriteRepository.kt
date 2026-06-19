package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import kotlinx.coroutines.flow.Flow
/**
 * Repository che definisce il contratto che il dominio usa senza conoscere l implementazione concreta.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
interface FavoriteRepository {
    suspend fun toggleFavorite(userId: String, pageId: String): Boolean

    fun getFavoritePages(userId: String): Flow<List<DiaryPage>>

    suspend fun refreshFavoritePages(userId: String)
}
