package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import kotlinx.coroutines.flow.Flow

interface FavoriteRepository {
    suspend fun toggleFavorite(userId: String, pageId: String): Boolean

    fun getFavoritePages(userId: String): Flow<List<DiaryPage>>

    suspend fun refreshFavoritePages(userId: String)
}
