package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.FavoriteDto

class SupabaseFavoriteService(
    private val client: SupabaseClient,
) {
    suspend fun getFavorites(): List<FavoriteDto> =
        client.from(TABLE_FAVORITES)
            .select()
            .decodeList<FavoriteDto>()

    suspend fun getFavoritesByUserId(userId: String): List<FavoriteDto> =
        getFavorites().filter { favorite -> favorite.userId == userId }

    suspend fun upsertFavorite(favorite: FavoriteDto) {
        client.from(TABLE_FAVORITES).upsert(favorite)
    }

    suspend fun deleteFavorite(userId: String, pageId: String) {
        val existingFavorite = getFavorites()
            .firstOrNull { favorite -> favorite.userId == userId && favorite.pageId == pageId }
            ?: return
        client.from(TABLE_FAVORITES).delete {
            filter {
                eq("id", existingFavorite.id)
            }
        }
    }

    private companion object {
        const val TABLE_FAVORITES = "favorites"
    }
}
